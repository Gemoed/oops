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
import com.common.lore.core.model.browser.VisitedPageEvent
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.HttpsOnlyMode
import com.common.lore.core.model.data.SitePermissionSettings
import com.common.lore.core.model.data.TrackingProtectionLevel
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
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebExtension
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
        var zoomPort: WebExtension.Port? = null,
    )

    private var zoomExtension: WebExtension? = null
    private var zoomExtensionRequested = false
    private val pendingZoomAttachments = mutableListOf<(WebExtension) -> Unit>()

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

    private val _visitedPages = MutableSharedFlow<VisitedPageEvent>(extraBufferCapacity = 32)
    override val visitedPages: Flow<VisitedPageEvent> = _visitedPages.asSharedFlow()

    private val interactionQueue = InteractionQueue()
    override val interactionRequest: StateFlow<BrowserInteractionRequest?> = interactionQueue.current

    private val _externalUriEvents = MutableSharedFlow<BrowserExternalUriEvent>(extraBufferCapacity = 16)
    override val externalUriEvents: Flow<BrowserExternalUriEvent> = _externalUriEvents.asSharedFlow()

    private val _userMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val userMessages: Flow<String> = _userMessages.asSharedFlow()

    private val sessionPermissionStore = SessionPermissionStore()

    @Volatile
    private var attachedViewRef: WeakReference<LoreGeckoView>? = null

    @Volatile
    private var currentTrackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT

    @Volatile
    private var currentHttpsOnlyMode: HttpsOnlyMode = HttpsOnlyMode.ALL_TABS

    @Volatile
    private var currentSitePermissionSettings: SitePermissionSettings = SitePermissionSettings()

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

    override fun setDesktopMode(enabled: Boolean) {
        val (session, failingUrl) = synchronized(stateLock) {
            val targetId = stateStore.selectedTabId ?: return
            val previousErrorUrl = stateStore.getTab(targetId)?.sessionState?.error?.failingUrl
            stateStore.updateTab(targetId) { record ->
                record.copy(
                    sessionState = record.sessionState.copy(
                        isDesktopMode = enabled,
                        error = null,
                    ),
                )
            }
            val active = ensureSessionLocked(targetId)
            emitSnapshotsLocked()
            active to previousErrorUrl
        }
        runOnMainThread {
            applyDesktopModeSettings(session, enabled)
            if (!failingUrl.isNullOrBlank()) {
                session.loadUri(failingUrl)
            } else {
                session.reload()
            }
        }
    }

    override fun setZoomPercent(zoomPercent: Int) {
        val clamped = zoomPercent.coerceIn(30, 300)
        val port = synchronized(stateLock) {
            val targetId = stateStore.selectedTabId ?: return
            stateStore.updateTab(targetId) { record ->
                record.copy(
                    sessionState = record.sessionState.copy(zoomPercent = clamped),
                )
            }
            emitSnapshotsLocked()
            sessionHolders[targetId]?.zoomPort
        }
        if (port != null) {
            runOnMainThread {
                port.postMessage(
                    JSONObject()
                        .put("type", "zoom")
                        .put("value", clamped / 100.0),
                )
            }
        }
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

    override fun openNewTab(
        url: String?,
        parentTabId: String?,
        select: Boolean,
        isPrivate: Boolean,
    ): String {
        val previousSelectedId = synchronized(stateLock) { stateStore.selectedTabId }
        if (select && previousSelectedId != null) {
            captureThumbnailForTab(previousSelectedId)
        }

        val (created, sessionToLoad) = synchronized(stateLock) {
            val record = stateStore.openNewTab(
                url = url,
                parentTabId = parentTabId,
                select = select,
                isPrivate = isPrivate,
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

    override fun openUrlInActiveOrNewTab(url: String) {
        if (url.isBlank()) return
        val hasSelected = synchronized(stateLock) { stateStore.selectedTabId != null }
        if (hasSelected) {
            loadUrl(url)
        } else {
            openNewTab(url = url, select = true, isPrivate = false)
        }
    }

    override fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
        val sessions = synchronized(stateLock) {
            currentTrackingProtectionLevel = level
            sessionHolders.values.mapNotNull { it.session }
        }
        runOnMainThread {
            val geckoRuntime = runtime.get()
            TrackingProtectionMapper.applyToRuntime(level, geckoRuntime.settings.contentBlocking)
            for (session in sessions) {
                TrackingProtectionMapper.applyToSession(level, session)
            }
        }
    }

    override fun setHttpsOnlyMode(mode: HttpsOnlyMode) {
        currentHttpsOnlyMode = mode
        runOnMainThread {
            RuntimeSettingsMapper.applyHttpsOnlyMode(mode, runtime.get().settings)
        }
    }

    override fun setDohSettings(level: DohProtectionLevel, providerUri: String) {
        runOnMainThread {
            RuntimeSettingsMapper.applyDohSettings(level, providerUri, runtime.get().settings)
        }
    }

    override fun setGlobalPrivacyControlEnabled(enabled: Boolean) {
        runOnMainThread {
            RuntimeSettingsMapper.applyGlobalPrivacyControl(enabled, runtime.get().settings)
        }
    }

    override fun setSitePermissionSettings(settings: SitePermissionSettings) {
        currentSitePermissionSettings = settings
        val sessions = synchronized(stateLock) {
            sessionHolders.values.mapNotNull { it.session }
        }
        runOnMainThread {
            for (session in sessions) {
                (session.permissionDelegate as? LorePermissionDelegate)?.sitePermissionSettings = settings
            }
        }
    }

    override fun allowHttpsOnlyBypassAndReload() {
        val targetId = synchronized(stateLock) { stateStore.selectedTabId } ?: return
        val failingUrl = synchronized(stateLock) { stateStore.getTab(targetId)?.sessionState?.error?.failingUrl }
            ?.takeIf { it.isNotBlank() } ?: return
        val httpUrl = if (failingUrl.startsWith("https://", ignoreCase = true)) {
            "http://" + failingUrl.removePrefix("https://")
        } else {
            failingUrl
        }
        val session = synchronized(stateLock) {
            stateStore.updateTab(targetId) { it.copy(sessionState = it.sessionState.copy(error = null)) }
            val active = ensureSessionLocked(targetId)
            emitSnapshotsLocked()
            active
        }
        runOnMainThread {
            RuntimeSettingsMapper.applyHttpsOnlyMode(HttpsOnlyMode.OFF, runtime.get().settings)
            session.loadUri(httpUrl)
        }
    }

    override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> = GeckoStorageCleaner.clear(
        storageController = runtime.get().storageController,
        categories = categories,
        runOnMain = ::runOnMainThread,
    )

    override fun startFindInPage() {
        val selectedId = synchronized(stateLock) { stateStore.selectedTabId } ?: return
        updateTabSessionState(selectedId) { state ->
            state.copy(findInPage = FindInPageMapper.openBar(state.findInPage))
        }
    }

    override fun findInPage(query: String) {
        val (selectedId, session) = synchronized(stateLock) {
            val id = stateStore.selectedTabId ?: return
            id to sessionHolders[id]?.session
        }
        if (query.isEmpty()) {
            updateTabSessionState(selectedId) { state ->
                state.copy(findInPage = FindInPageMapper.startSearch(""))
            }
            session?.let { s -> runOnMainThread { s.finder.clear() } }
            return
        }
        updateTabSessionState(selectedId) { state ->
            state.copy(findInPage = FindInPageMapper.startSearch(query))
        }
        val activeSession = session ?: return
        runOnMainThread {
            activeSession.finder.setDisplayFlags(GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL)
            activeSession.finder.find(query, 0).accept(
                { result ->
                    if (result != null) {
                        updateTabSessionState(selectedId) { state ->
                            if (state.findInPage.query == query) {
                                state.copy(
                                    findInPage = FindInPageMapper.applyResult(
                                        current = state.findInPage,
                                        query = query,
                                        currentOrdinal = result.current,
                                        totalMatches = result.total,
                                    ),
                                )
                            } else {
                                state
                            }
                        }
                    }
                },
                {},
            )
        }
    }

    override fun findNextInPage(forward: Boolean) {
        val (selectedId, session, currentQuery) = synchronized(stateLock) {
            val id = stateStore.selectedTabId ?: return
            val query = stateStore.getTab(id)?.sessionState?.findInPage?.query.orEmpty()
            Triple(id, sessionHolders[id]?.session, query)
        }
        if (currentQuery.isEmpty()) return
        val activeSession = session ?: return
        val flags = if (forward) {
            GeckoSession.FINDER_FIND_FORWARD
        } else {
            GeckoSession.FINDER_FIND_BACKWARDS
        }
        runOnMainThread {
            activeSession.finder.find(null, flags).accept(
                { result ->
                    if (result != null) {
                        updateTabSessionState(selectedId) { state ->
                            state.copy(
                                findInPage = FindInPageMapper.applyResult(
                                    current = state.findInPage,
                                    query = state.findInPage.query,
                                    currentOrdinal = result.current,
                                    totalMatches = result.total,
                                ),
                            )
                        }
                    }
                },
                {},
            )
        }
    }

    override fun clearFindInPage() {
        val (selectedId, session) = synchronized(stateLock) {
            val id = stateStore.selectedTabId ?: return
            id to sessionHolders[id]?.session
        }
        updateTabSessionState(selectedId) { state ->
            state.copy(findInPage = FindInPageMapper.cleared())
        }
        session?.let { s -> runOnMainThread { s.finder.clear() } }
    }

    override fun selectTab(tabId: String) {
        val previousSelectedId = synchronized(stateLock) { stateStore.selectedTabId }
        if (previousSelectedId != null && previousSelectedId != tabId) {
            captureThumbnailForTab(previousSelectedId)
            val previousSession = synchronized(stateLock) {
                stateStore.updateTab(previousSelectedId) { record ->
                    record.copy(
                        sessionState = record.sessionState.copy(
                            findInPage = FindInPageMapper.cleared(),
                        ),
                    )
                }
                sessionHolders[previousSelectedId]?.session
            }
            previousSession?.let { session ->
                runOnMainThread { session.finder.clear() }
            }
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
        runOnMainThread {
            captureThumbnailForTab(selectedId)
        }
    }

    override suspend fun captureActiveThumbnailBeforeTransition(timeoutMs: Long) {
        val selectedId = synchronized(stateLock) { stateStore.selectedTabId } ?: return
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                runOnMainThread {
                    captureThumbnailForTab(selectedId) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
            }
        }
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
            val parentIsPrivate = stateStore.getTab(parentTabId)?.isPrivate ?: false
            val record = stateStore.openNewTab(
                url = initialUrl,
                parentTabId = parentTabId,
                select = true,
                isPrivate = parentIsPrivate,
            )
            val holder = SessionHolder(
                isInitialLoad = initialUrl.isBlank(),
                awaitingExternalOpen = true,
            )
            val createdSession = createSessionWithDelegates(record.id, isPrivate = parentIsPrivate)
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

    internal fun currentTitleForTab(tabId: String): String = synchronized(stateLock) {
        stateStore.getTab(tabId)?.sessionState?.title.orEmpty()
    }

    internal fun emitVisitedPageIfNormal(tabId: String, url: String, title: String) {
        val record = synchronized(stateLock) { stateStore.getTab(tabId) } ?: return
        if (record.isPrivate) return
        val lower = url.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return
        _visitedPages.tryEmit(
            VisitedPageEvent(
                url = url,
                title = title,
                visitedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    internal fun captureThumbnailIfSelected(tabId: String) {
        val isSelected = synchronized(stateLock) { stateStore.selectedTabId == tabId }
        if (!isSelected) return
        runOnMainThread {
            captureThumbnailForTab(tabId)
        }
    }

    internal fun clearFinderForTab(tabId: String) {
        val session = synchronized(stateLock) { sessionHolders[tabId]?.session } ?: return
        runOnMainThread { session.finder.clear() }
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

        val record = stateStore.getTab(tabId)
        val created = createSessionWithDelegates(
            tabId = tabId,
            isPrivate = record?.isPrivate ?: false,
            isDesktopMode = record?.sessionState?.isDesktopMode ?: false,
        )
        created.open(runtime.get())
        holder.session = created
        holder.awaitingExternalOpen = false
        attachZoomExtension(tabId, created)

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

    private fun attachZoomExtension(tabId: String, session: GeckoSession) {
        runOnMainThread {
            val attach: (WebExtension) -> Unit = { ext ->
                session.webExtensionController.setMessageDelegate(
                    ext,
                    object : WebExtension.MessageDelegate {
                        override fun onConnect(port: WebExtension.Port) {
                            val zoomPercent = synchronized(stateLock) {
                                val holder = sessionHolders[tabId]
                                if (holder != null) {
                                    holder.zoomPort = port
                                }
                                stateStore.getTab(tabId)?.sessionState?.zoomPercent ?: 100
                            }
                            port.setDelegate(
                                object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) = Unit

                                    override fun onDisconnect(disconnectedPort: WebExtension.Port) {
                                        synchronized(stateLock) {
                                            val holder = sessionHolders[tabId]
                                            if (holder?.zoomPort === disconnectedPort) {
                                                holder.zoomPort = null
                                            }
                                        }
                                    }
                                },
                            )
                            if (zoomPercent != 100) {
                                port.postMessage(
                                    JSONObject()
                                        .put("type", "zoom")
                                        .put("value", zoomPercent / 100.0),
                                )
                            }
                        }
                    },
                    "loreZoom",
                )
            }
            val existing = zoomExtension
            if (existing != null) {
                attach(existing)
            } else {
                pendingZoomAttachments += attach
                if (!zoomExtensionRequested) {
                    zoomExtensionRequested = true
                    runtime.get().webExtensionController
                        .ensureBuiltIn("resource://android/assets/lore_zoom/", "lore-zoom@common.lore")
                        .accept { ext ->
                            if (ext != null) {
                                zoomExtension = ext
                                pendingZoomAttachments.forEach { it(ext) }
                                pendingZoomAttachments.clear()
                            }
                        }
                }
            }
        }
    }

    private fun createSessionWithDelegates(
        tabId: String,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): GeckoSession = GeckoSession(
        GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .userAgentMode(
                if (isDesktopMode) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                },
            )
            .viewportMode(
                if (isDesktopMode) {
                    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                },
            )
            .build(),
    ).apply {
        TrackingProtectionMapper.applyToSession(currentTrackingProtectionLevel, this)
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
        ).apply {
            sitePermissionSettings = currentSitePermissionSettings
        }
    }

    private fun applyDesktopModeSettings(session: GeckoSession, enabled: Boolean) {
        session.settings.userAgentMode = if (enabled) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        session.settings.viewportMode = if (enabled) {
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }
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

    private fun captureThumbnailForTab(
        tabId: String,
        onCapturedInMemory: (() -> Unit)? = null,
    ) {
        val view = attachedViewRef?.get() ?: run {
            onCapturedInMemory?.invoke()
            return
        }
        if (Looper.myLooper() != Looper.getMainLooper()) {
            onCapturedInMemory?.invoke()
            return
        }
        if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) {
            onCapturedInMemory?.invoke()
            return
        }
        val hasLiveSession = synchronized(stateLock) {
            sessionHolders[tabId]?.session != null && view.session === sessionHolders[tabId]?.session
        }
        if (!hasLiveSession) {
            onCapturedInMemory?.invoke()
            return
        }

        thumbnailStore.captureThumbnail(
            view = view,
            tabId = tabId,
            onCapturedInMemory = onCapturedInMemory,
        ) { path ->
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
