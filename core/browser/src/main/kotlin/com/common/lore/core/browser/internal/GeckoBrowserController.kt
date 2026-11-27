/*
 * Copyright 2026 Lore Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.common.lore.core.browser.internal

import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PersistedTab
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
internal class GeckoBrowserController @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val runtime: Lazy<GeckoRuntime>,
    @ApplicationScope private val appScope: CoroutineScope,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
    private val downloadHandoffHandler: DownloadHandoffHandler,
    private val thumbnailStore: TabThumbnailStore,
) : BrowserController {

    private class SessionHolder(
        var session: GeckoSession? = null,
        var isInitialLoad: Boolean = true,
        var pageLoadingUrl: String? = null,
        var awaitingExternalOpen: Boolean = false,
    )

    private val stateLock = Any()
    private val stateStore = MultiTabStateStore()
    private val sessionHolders = mutableMapOf<String, SessionHolder>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _sessionState = MutableStateFlow(BrowserSessionState())
    override val sessionState: StateFlow<BrowserSessionState> = _sessionState.asStateFlow()

    private val _tabsState = MutableStateFlow(BrowserTabsSnapshot())
    override val tabsState: StateFlow<BrowserTabsSnapshot> = _tabsState.asStateFlow()

    private val _persistedSnapshot = MutableSharedFlow<List<PersistedTab>>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val persistedSnapshot: Flow<List<PersistedTab>> = _persistedSnapshot.asSharedFlow()

    private val interactionQueue = InteractionQueue()
    override val interactionRequest: StateFlow<BrowserInteractionRequest?> = interactionQueue.current

    private val _externalUriEvents = MutableSharedFlow<BrowserExternalUriEvent>(extraBufferCapacity = 16)
    override val externalUriEvents: Flow<BrowserExternalUriEvent> = _externalUriEvents.asSharedFlow()

    private val _userMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val userMessages: Flow<String> = _userMessages.asSharedFlow()

    private val sessionPermissionStore = SessionPermissionStore()

    @Volatile
    private var attachedViewRef: WeakReference<LoreGeckoView>? = null

    internal fun attachView(view: LoreGeckoView, selectedTabId: String? = stateStore.selectedTabId) {
        attachedViewRef = WeakReference(view)
        if (selectedTabId == null) {
            if (view.session != null) {
                view.releaseSession()
            }
            return
        }
        val session = synchronized(stateLock) {
            if (stateStore.getTab(selectedTabId) == null) return@synchronized null
            ensureSessionLocked(selectedTabId)
        }
        if (session == null) {
            if (view.session != null) {
                view.releaseSession()
            }
            return
        }
        if (view.session !== session) {
            view.releaseSession()
            view.setSession(session)
        }
    }

    override fun loadUrl(url: String) {
        if (url.isBlank()) return
        val session = synchronized(stateLock) {
            val targetId = stateStore.selectedTabId
                ?: stateStore.openNewTab(url = url, select = true).id
            val holder = sessionHolders.getOrPut(targetId) { SessionHolder() }
            holder.isInitialLoad = false
            stateStore.updateTab(targetId) { record ->
                record.copy(
                    sessionState = record.sessionState.copy(error = null),
                )
            }
            val activeSession = ensureSessionLocked(targetId)
            emitSnapshotsLocked()
            activeSession
        }
        session.loadUri(url)
    }

    override fun reload() {
        val targetId = synchronized(stateLock) { stateStore.selectedTabId } ?: return
        val failingUrl = synchronized(stateLock) { stateStore.getTab(targetId)?.sessionState?.error?.failingUrl }
        if (!failingUrl.isNullOrBlank()) {
            loadUrl(failingUrl)
            return
        }
        val session = synchronized(stateLock) {
            stateStore.updateTab(targetId) { it.copy(sessionState = it.sessionState.copy(error = null)) }
            val active = ensureSessionLocked(targetId)
            emitSnapshotsLocked()
            active
        }
        session.reload()
    }

    override fun stopLoading() {
        activeLiveSession()?.stop()
    }

    override fun goBack() {
        activeLiveSession()?.goBack()
    }

    override fun goForward() {
        activeLiveSession()?.goForward()
    }

    override fun exitFullscreen() {
        activeLiveSession()?.exitFullScreen()
    }

    override suspend fun processBackPressed(): Boolean {
        val session = activeLiveSession() ?: return false
        return suspendCancellableCoroutine { continuation ->
            session.processBackPressed().accept(
                { handled ->
                    if (continuation.isActive) {
                        continuation.resume(handled == true)
                    }
                },
                {
                    if (continuation.isActive) {
                        continuation.resume(false)
                    }
                },
            )
        }
    }

    override fun openNewTab(url: String?, parentTabId: String?, select: Boolean): String {
        val previousSelectedId = synchronized(stateLock) { stateStore.selectedTabId }
        if (select && previousSelectedId != null) {
            captureThumbnailForTab(previousSelectedId)
        }

        val (created, sessionToLoad) = synchronized(stateLock) {
            val record = stateStore.openNewTab(
                url = url,
                parentTabId = parentTabId,
                select = select,
            )
            val holder = sessionHolders.getOrPut(record.id) { SessionHolder() }
            val session = if (!url.isNullOrBlank() || select) {
                holder.isInitialLoad = url.isNullOrBlank()
                ensureSessionLocked(record.id)
            } else {
                null
            }
            emitSnapshotsLocked()
            record to session
        }

        if (!url.isNullOrBlank() && sessionToLoad != null) {
            sessionToLoad.loadUri(url)
        }
        syncAttachedView()
        return created.id
    }

    override fun selectTab(tabId: String) {
        val previousSelectedId = synchronized(stateLock) { stateStore.selectedTabId }
        if (previousSelectedId != null && previousSelectedId != tabId) {
            captureThumbnailForTab(previousSelectedId)
        }

        synchronized(stateLock) {
            if (!stateStore.selectTab(tabId)) return
            ensureSessionLocked(tabId)
            emitSnapshotsLocked()
        }
        syncAttachedView()
    }

    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean {
        val (removed, sessionToClose) = synchronized(stateLock) {
            val closed = stateStore.closeTab(tabId, selectParentIfExists) ?: return false
            val holder = sessionHolders.remove(tabId)
            emitSnapshotsLocked()
            closed to holder?.session
        }
        sessionToClose?.let { session ->
            detachViewIfShowing(session)
            closeSessionSafely(session)
        }
        thumbnailStore.deleteThumbnails(listOf(removed.id))
        syncAttachedView()
        return true
    }

    override fun closeTabs(tabIds: Set<String>): Int {
        val (removed, sessionsToClose) = synchronized(stateLock) {
            val closedList = stateStore.closeTabs(tabIds)
            if (closedList.isEmpty()) return 0
            val sessions = closedList.mapNotNull { sessionHolders.remove(it.id)?.session }
            emitSnapshotsLocked()
            closedList to sessions
        }
        for (session in sessionsToClose) {
            detachViewIfShowing(session)
            closeSessionSafely(session)
        }
        thumbnailStore.deleteThumbnails(removed.map { it.id })
        syncAttachedView()
        return removed.size
    }

    override fun undoCloseTabs(): Boolean {
        val restored = synchronized(stateLock) {
            val items = stateStore.undoCloseTabs()
            if (items.isEmpty()) return false
            stateStore.selectedTabId?.let { ensureSessionLocked(it) }
            emitSnapshotsLocked()
            items
        }
        if (restored.isNotEmpty()) {
            syncAttachedView()
        }
        return restored.isNotEmpty()
    }

    override fun purgeExpiredTabs(tabIds: Set<String>) {
        val (removed, sessionsToClose) = synchronized(stateLock) {
            val purged = stateStore.purgeExpiredTabs(tabIds)
            if (purged.isEmpty()) return
            val sessions = purged.mapNotNull { sessionHolders.remove(it.id)?.session }
            emitSnapshotsLocked()
            purged to sessions
        }
        for (session in sessionsToClose) {
            detachViewIfShowing(session)
            closeSessionSafely(session)
        }
        thumbnailStore.deleteThumbnails(removed.map { it.id })
    }

    override fun trimMemory(level: Int) {
        if (level != ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL &&
            level != ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        ) {
            return
        }
        val sessionsToSuspend = synchronized(stateLock) {
            val targetIds = stateStore.selectTabIdsToSuspend(MultiTabStateStore.MIN_ACTIVE_TABS)
            if (targetIds.isEmpty()) return
            val sessions = mutableListOf<GeckoSession>()
            for (tabId in targetIds) {
                val holder = sessionHolders[tabId]
                val session = holder?.session
                if (session != null) {
                    session.flushSessionState()
                    sessions += session
                    holder.session = null
                    holder.awaitingExternalOpen = false
                }
                stateStore.updateTab(tabId) { it.copy(isEngineSessionLive = false) }
            }
            emitSnapshotsLocked()
            sessions
        }
        for (session in sessionsToSuspend) {
            closeSessionSafely(session)
        }
    }

    override fun flushActiveSessionState() {
        val session = activeLiveSession() ?: return
        runOnMainThread {
            if (session.isOpen) {
                session.flushSessionState()
            }
        }
    }

    override fun captureActiveThumbnail() {
        val selectedId = synchronized(stateLock) { stateStore.selectedTabId } ?: return
        captureThumbnailForTab(selectedId)
    }

    override fun restorePersistedSnapshot(tabs: List<PersistedTab>) {
        val oldSessions = synchronized(stateLock) {
            val existing = sessionHolders.values.mapNotNull { it.session }
            sessionHolders.clear()
            stateStore.restorePersistedSnapshot(tabs)
            emitSnapshotsLocked(notifyPersistence = false)
            existing
        }
        for (session in oldSessions) {
            detachViewIfShowing(session)
            closeSessionSafely(session)
        }
        syncAttachedView()
    }

    override fun currentPersistedSnapshot(): List<PersistedTab> = synchronized(stateLock) {
        stateStore.toPersistedSnapshot()
    }

    internal fun openChildTabFromNewSession(parentTabId: String, initialUrl: String): GeckoSession {
        captureThumbnailForTab(parentTabId)
        val childSession = synchronized(stateLock) {
            val record = stateStore.openNewTab(
                url = initialUrl,
                parentTabId = parentTabId,
                select = true,
            )
            val holder = SessionHolder(
                isInitialLoad = initialUrl.isBlank(),
                awaitingExternalOpen = true,
            )
            val createdSession = createSessionWithDelegates(record.id)
            holder.session = createdSession
            sessionHolders[record.id] = holder
            stateStore.updateTab(record.id) { it.copy(isEngineSessionLive = true) }
            emitSnapshotsLocked()
            createdSession
        }
        syncAttachedView()
        return childSession
    }

    internal fun isInitialLoad(tabId: String): Boolean = synchronized(stateLock) {
        sessionHolders[tabId]?.isInitialLoad ?: true
    }

    internal fun markNonInitialLoad(tabId: String) {
        synchronized(stateLock) {
            val holder = sessionHolders.getOrPut(tabId) { SessionHolder() }
            holder.isInitialLoad = false
            holder.awaitingExternalOpen = false
        }
    }

    internal fun setPageLoadingUrl(tabId: String, url: String) {
        synchronized(stateLock) {
            val holder = sessionHolders.getOrPut(tabId) { SessionHolder() }
            holder.pageLoadingUrl = url
            holder.awaitingExternalOpen = false
        }
    }

    internal fun pageLoadingUrl(tabId: String): String? = synchronized(stateLock) {
        sessionHolders[tabId]?.pageLoadingUrl
    }

    internal fun currentUrlForTab(tabId: String): String = synchronized(stateLock) {
        stateStore.getTab(tabId)?.sessionState?.currentUrl.orEmpty()
    }

    internal fun updateTabRecord(tabId: String, transform: (TabRecord) -> TabRecord) {
        synchronized(stateLock) {
            if (stateStore.updateTab(tabId, transform)) {
                emitSnapshotsLocked()
            }
        }
    }

    internal fun updateTabSessionState(
        tabId: String,
        transform: (BrowserSessionState) -> BrowserSessionState,
    ) {
        updateTabRecord(tabId) { record ->
            record.copy(sessionState = transform(record.sessionState))
        }
    }

    internal fun updateSerializedSessionState(tabId: String, serializedState: String) {
        updateTabRecord(tabId) { record ->
            record.copy(serializedSessionState = serializedState)
        }
    }

    private fun ensureSessionLocked(tabId: String): GeckoSession {
        val holder = sessionHolders.getOrPut(tabId) { SessionHolder() }
        val existing = holder.session
        if (existing != null) {
            if (!existing.isOpen && !holder.awaitingExternalOpen) {
                existing.open(runtime.get())
            }
            stateStore.updateTab(tabId) { it.copy(isEngineSessionLive = true) }
            return existing
        }

        val created = createSessionWithDelegates(tabId)
        created.open(runtime.get())
        holder.session = created
        holder.awaitingExternalOpen = false

        val record = stateStore.getTab(tabId)
        val restored = restoreSessionStateIfValid(created, record?.serializedSessionState)
        if (restored) {
            holder.isInitialLoad = false
        } else {
            val fallbackUrl = record?.sessionState?.currentUrl.orEmpty()
            if (fallbackUrl.isNotBlank()) {
                holder.isInitialLoad = false
                created.loadUri(fallbackUrl)
            }
        }

        stateStore.updateTab(tabId) { it.copy(isEngineSessionLive = true) }
        return created
    }

    private fun createSessionWithDelegates(tabId: String): GeckoSession = GeckoSession().apply {
        navigationDelegate = LoreNavigationDelegate(
            tabId = tabId,
            controller = this@GeckoBrowserController,
            externalUriEvents = _externalUriEvents,
        )
        progressDelegate = LoreProgressDelegate(
            tabId = tabId,
            controller = this@GeckoBrowserController,
        )
        contentDelegate = LoreContentDelegate(
            tabId = tabId,
            controller = this@GeckoBrowserController,
            appScope = appScope,
            interactionQueue = interactionQueue,
            downloadHandoffHandler = downloadHandoffHandler,
            userMessages = _userMessages,
            onReopenSession = { crashedTabId, crashedSession, lastUrl ->
                interactionQueue.clearAll()
                synchronized(stateLock) {
                    sessionHolders[crashedTabId]?.awaitingExternalOpen = false
                }
                crashedSession.open(runtime.get())
                if (lastUrl.isNotBlank()) {
                    crashedSession.loadUri(lastUrl)
                }
            },
        )
        promptDelegate = LorePromptDelegate(
            appContext = appContext,
            appScope = appScope,
            ioDispatcher = ioDispatcher,
            interactionQueue = interactionQueue,
        )
        permissionDelegate = LorePermissionDelegate(
            appContext = appContext,
            permissionStore = sessionPermissionStore,
            interactionQueue = interactionQueue,
        )
    }

    private fun restoreSessionStateIfValid(session: GeckoSession, serialized: String?): Boolean {
        if (serialized.isNullOrBlank()) return false
        val parsed = runCatching { GeckoSession.SessionState.fromString(serialized) }.getOrNull()
            ?: return false
        if (parsed.isEmpty()) return false
        session.restoreState(parsed)
        return true
    }

    private fun activeLiveSession(): GeckoSession? = synchronized(stateLock) {
        val selectedId = stateStore.selectedTabId ?: return null
        sessionHolders[selectedId]?.session
    }

    private fun captureThumbnailForTab(tabId: String) {
        val view = attachedViewRef?.get() ?: return
        if (Looper.myLooper() != Looper.getMainLooper()) return
        val hasLiveSession = synchronized(stateLock) {
            sessionHolders[tabId]?.session != null && view.session === sessionHolders[tabId]?.session
        }
        if (!hasLiveSession) return

        thumbnailStore.captureThumbnail(view, tabId) { path ->
            if (path != null) {
                updateTabRecord(tabId) { it.copy(thumbnailPath = path) }
            }
        }
    }

    private fun syncAttachedView() {
        val view = attachedViewRef?.get() ?: return
        runOnMainThread {
            attachView(view, stateStore.selectedTabId)
        }
    }

    private fun detachViewIfShowing(session: GeckoSession) {
        val view = attachedViewRef?.get() ?: return
        runOnMainThread {
            if (view.session === session) {
                view.releaseSession()
            }
        }
    }

    private fun closeSessionSafely(session: GeckoSession) {
        runOnMainThread {
            if (session.isOpen) {
                session.close()
            }
        }
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun emitSnapshotsLocked(notifyPersistence: Boolean = true) {
        _tabsState.value = stateStore.toTabsSnapshot()
        _sessionState.value = stateStore.toActiveSessionState()
        if (notifyPersistence) {
            _persistedSnapshot.tryEmit(stateStore.toPersistedSnapshot())
        }
    }

    override fun dismissScriptPrompt(requestId: String) {
        interactionQueue.takeIfMatches<PendingInteraction.ScriptAlert>(requestId) { it.dismiss() }
    }

    override fun confirmScriptDialog(requestId: String, accepted: Boolean) {
        interactionQueue.takeIfMatches<PendingInteraction.ScriptConfirm>(requestId) {
            it.resolve(accepted)
        }
    }

    override fun submitScriptPrompt(requestId: String, value: String?) {
        interactionQueue.takeIfMatches<PendingInteraction.ScriptPrompt>(requestId) {
            it.resolve(value)
        }
    }

    override fun resolveFileUpload(requestId: String, uriStrings: List<String>) {
        interactionQueue.takeIfMatches<PendingInteraction.FileUpload>(requestId) {
            it.resolve(uriStrings)
        }
    }

    override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) {
        interactionQueue.takeIfMatches<PendingInteraction.OsPermission>(requestId) {
            it.resolve(grants)
        }
    }

    override fun resolveSitePermission(requestId: String, allow: Boolean) {
        interactionQueue.takeIfMatches<PendingInteraction.SitePermission>(requestId) {
            it.resolve(allow)
        }
    }

    override fun resolveDownload(requestId: String, confirmed: Boolean) {
        interactionQueue.takeIfMatches<PendingInteraction.DownloadConfirmation>(requestId) {
            it.resolve(confirmed)
        }
    }
}
