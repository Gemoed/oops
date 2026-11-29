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
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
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
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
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

    private val stateLock = Any()
    private val stateStore = MultiTabStateStore()
    private val sessionHolders = mutableMapOf<String, SessionHolder>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _tabsState = MutableStateFlow(BrowserTabsSnapshot())
    override val tabsState: StateFlow<BrowserTabsSnapshot> = _tabsState.asStateFlow()

    private val _activeProgressState = MutableStateFlow(ActiveTabProgressState())
    override val activeProgressState: StateFlow<ActiveTabProgressState> = _activeProgressState.asStateFlow()

    private val _activeNavigationState = MutableStateFlow(ActiveTabNavigationState())
    override val activeNavigationState: StateFlow<ActiveTabNavigationState> = _activeNavigationState.asStateFlow()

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
    private val sessionBridge = GeckoSessionBridge(
        appContext = appContext,
        runtime = runtime,
        appScope = appScope,
        ioDispatcher = ioDispatcher,
        interactionQueue = interactionQueue,
        downloadHandoffHandler = downloadHandoffHandler,
        sessionPermissionStore = sessionPermissionStore,
        externalUriEvents = _externalUriEvents,
        userMessages = _userMessages,
        runOnMainThread = ::runOnMainThread,
    )
    private val sessionCoordinator = GeckoTabSessionCoordinator(
        runtime = runtime,
        speculativeSessionHolder = SpeculativeSessionHolder(
            createSession = { isPrivate, isDesktopMode ->
                sessionBridge.createSession(isPrivate, isDesktopMode, currentTrackingProtectionLevel)
            },
            openSession = { session -> session.open(runtime.get()) },
            closeSession = { session -> runOnMainThread { if (session.isOpen) session.close() } },
        ),
        runOnMainThread = ::runOnMainThread,
        getSession = { tabId -> synchronized(stateLock) { sessionHolders[tabId]?.session } },
        onInteractionClear = { interactionQueue.clearAll() },
        onTopStatusBarInsetChanged = ::updateTopStatusBarInsetPx,
    )

    override val surfaceHost: BrowserSurfaceHost = sessionCoordinator
    private val historyEmitter = GeckoHistoryEmitter(_visitedPages)
    private val zoomExtensionBridge = GeckoZoomExtensionBridge(sessionBridge)

    @Volatile
    private var currentTopStatusBarInsetPx: Int = 0

    @Volatile
    private var currentTrackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT

    @Volatile
    private var currentHttpsOnlyMode: HttpsOnlyMode = HttpsOnlyMode.ALL_TABS

    @Volatile
    private var currentSitePermissionSettings: SitePermissionSettings = SitePermissionSettings()

    internal fun attachView(view: LoreGeckoView, selectedTabId: String? = stateStore.selectedTabId) {
        sessionCoordinator.attachView(view, selectedTabId)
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
        runOnMainThread { session.loadUri(url) }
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
            sessionBridge.applyDesktopModeSettings(session, enabled)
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
            targetId
        }
        zoomExtensionBridge.setZoomPercent(port, clamped)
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
            runOnMainThread { sessionToLoad.loadUri(url) }
        }
        sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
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
        runOnMainThread { RuntimeSettingsMapper.applyHttpsOnlyMode(mode, runtime.get().settings) }
    }

    override fun setDohSettings(level: DohProtectionLevel, providerUri: String) = runOnMainThread { RuntimeSettingsMapper.applyDohSettings(level, providerUri, runtime.get().settings) }

    override fun setGlobalPrivacyControlEnabled(enabled: Boolean) = runOnMainThread { RuntimeSettingsMapper.applyGlobalPrivacyControl(enabled, runtime.get().settings) }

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
        val (failingUrl, session) = synchronized(stateLock) {
            val targetId = stateStore.selectedTabId ?: return
            val url = stateStore.getTab(targetId)?.sessionState?.error?.failingUrl
                ?.takeIf { it.isNotBlank() } ?: return
            stateStore.updateTab(targetId) { it.copy(sessionState = it.sessionState.copy(error = null)) }
            val active = ensureSessionLocked(targetId)
            emitSnapshotsLocked()
            url to active
        }
        val httpUrl = if (failingUrl.startsWith("https://", ignoreCase = true)) {
            "http://" + failingUrl.removePrefix("https://")
        } else {
            failingUrl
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
        updateTabSessionState(selectedId) { state -> state.copy(findInPage = FindInPageMapper.startSearch(query)) }
        val activeSession = session ?: return
        if (query.isEmpty()) {
            runOnMainThread { activeSession.finder.clear() }
            return
        }
        runFind(selectedId = selectedId, session = activeSession, query = query, flags = 0, expectedQuery = query)
    }

    override fun findNextInPage(forward: Boolean) {
        val (selectedId, session, currentQuery) = synchronized(stateLock) {
            val id = stateStore.selectedTabId ?: return
            Triple(id, sessionHolders[id]?.session, stateStore.getTab(id)?.sessionState?.findInPage?.query.orEmpty())
        }
        if (currentQuery.isEmpty()) return
        val activeSession = session ?: return
        val flags = if (forward) GeckoSession.FINDER_FIND_FORWARD else GeckoSession.FINDER_FIND_BACKWARDS
        runFind(selectedId = selectedId, session = activeSession, query = null, flags = flags, expectedQuery = null)
    }

    private fun runFind(
        selectedId: String,
        session: GeckoSession,
        query: String?,
        flags: Int,
        expectedQuery: String?,
    ) {
        runOnMainThread {
            if (query != null) {
                session.finder.setDisplayFlags(GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL)
            }
            session.finder.find(query, flags).accept(
                { result ->
                    if (result != null) {
                        updateTabSessionState(selectedId) { state ->
                            if (expectedQuery != null && state.findInPage.query != expectedQuery) {
                                state
                            } else {
                                state.copy(
                                    findInPage = FindInPageMapper.applyResult(
                                        current = state.findInPage,
                                        query = expectedQuery ?: state.findInPage.query,
                                        currentOrdinal = result.current,
                                        totalMatches = result.total,
                                    ),
                                )
                            }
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
        zoomExtensionBridge.setStatusBarInsetPx(tabId, currentTopStatusBarInsetPx)
        sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
    }

    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean {
        val (removed, sessionToClose) = synchronized(stateLock) {
            val closed = stateStore.closeTab(tabId, selectParentIfExists) ?: return false
            val holder = sessionHolders.remove(tabId)
            emitSnapshotsLocked()
            closed to holder?.session
        }
        sessionToClose?.let { closeAndDetachSessions(listOf(it)) }
        thumbnailStore.deleteThumbnails(listOf(removed.id))
        sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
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
        closeAndDetachSessions(sessionsToClose)
        thumbnailStore.deleteThumbnails(removed.map { it.id })
        sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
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
            sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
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
        closeAndDetachSessions(sessionsToClose)
        thumbnailStore.deleteThumbnails(removed.map { it.id })
    }

    private fun closeAndDetachSessions(sessions: List<GeckoSession>) {
        for (session in sessions) {
            sessionCoordinator.detachViewIfShowing(session)
            sessionCoordinator.closeSessionSafely(session)
        }
    }

    override fun warmUp() {
        runOnMainThread {
            runtime.get()
        }
    }

    override fun prepareSpeculativeSession(isPrivate: Boolean) {
        sessionCoordinator.prepareSpeculativeSession(isPrivate)
    }

    override fun clearSpeculativeSession() {
        sessionCoordinator.clearSpeculativeSession()
    }

    override fun trimMemory(level: Int) {
        if (level != ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL &&
            level != ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        ) {
            return
        }
        sessionCoordinator.clearSpeculativeSession()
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
            sessionCoordinator.closeSessionSafely(session)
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
                    captureThumbnailForTab(selectedId, requireIdle = false) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
            }
        }
    }

    override fun restorePersistedSnapshot(tabs: List<PersistedTab>) {
        val (oldSessions, selectedTabId) = synchronized(stateLock) {
            val existing = sessionHolders.values.mapNotNull { it.session }
            sessionHolders.clear()
            stateStore.restorePersistedSnapshot(tabs)
            emitSnapshotsLocked(notifyPersistence = false)
            existing to stateStore.selectedTabId
        }
        closeAndDetachSessions(oldSessions)
        if (selectedTabId != null) {
            runOnMainThread {
                if (sessionCoordinator.getAttachedView() != null) {
                    sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
                } else {
                    synchronized(stateLock) {
                        if (stateStore.selectedTabId == selectedTabId && stateStore.getTab(selectedTabId) != null) {
                            ensureSessionLocked(selectedTabId)
                        }
                    }
                }
            }
        } else {
            sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
        }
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
        sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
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
        historyEmitter.emitVisitedPageIfNormal(url, title, record.isPrivate)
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

    internal fun markFirstFramePainted(tabId: String) {
        synchronized(stateLock) {
            if (stateStore.getTab(tabId) == null) return
            if (stateStore.updateTab(tabId) { record ->
                    record.copy(
                        sessionState = record.sessionState.copy(
                            hasPaintedFirstFrame = true,
                            pagePaintSequence = record.sessionState.pagePaintSequence + 1,
                        ),
                    )
                }
            ) {
                emitSnapshotsLocked()
            }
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
        val shouldAwaitFirstPaint = record?.sessionState?.currentUrl?.isNotBlank() == true &&
            record.sessionState.error == null
        if (shouldAwaitFirstPaint && record.sessionState.hasPaintedFirstFrame) {
            stateStore.updateTab(tabId) {
                it.copy(sessionState = it.sessionState.copy(hasPaintedFirstFrame = false))
            }
        }
        val isPrivate = record?.isPrivate ?: false
        val isDesktopMode = record?.sessionState?.isDesktopMode ?: false
        val speculative = if (record?.serializedSessionState.isNullOrBlank()) {
            sessionCoordinator.consumeSpeculativeSession(isPrivate = isPrivate, isDesktopMode = isDesktopMode)
        } else {
            null
        }
        val created = if (speculative != null) {
            attachDelegatesToSession(tabId, speculative)
        } else {
            createSessionWithDelegates(
                tabId = tabId,
                isPrivate = isPrivate,
                isDesktopMode = isDesktopMode,
            ).also { it.open(runtime.get()) }
        }
        holder.session = created
        holder.awaitingExternalOpen = false
        zoomExtensionBridge.attachZoomExtension(
            tabId = tabId,
            session = created,
            getCurrentZoom = { synchronized(stateLock) { stateStore.getTab(tabId)?.sessionState?.zoomPercent ?: 100 } },
            getCurrentStatusBarInsetPx = { currentTopStatusBarInsetPx },
        )

        val restored = sessionBridge.restoreSessionStateIfValid(created, record?.serializedSessionState)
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

    private fun attachDelegatesToSession(tabId: String, session: GeckoSession): GeckoSession = sessionBridge.attachDelegates(
        session = session,
        tabId = tabId,
        controller = this,
        trackingProtectionLevel = currentTrackingProtectionLevel,
        sitePermissionSettings = currentSitePermissionSettings,
        onReopenSession = { crashedTabId, crashedSession, lastUrl ->
            sessionCoordinator.reopenCrashedSession(crashedSession, lastUrl) {
                synchronized(stateLock) { sessionHolders[crashedTabId]?.awaitingExternalOpen = false }
            }
        },
    )

    private fun createSessionWithDelegates(
        tabId: String,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): GeckoSession = sessionBridge.createSessionWithDelegates(
        tabId = tabId,
        controller = this,
        isPrivate = isPrivate,
        isDesktopMode = isDesktopMode,
        trackingProtectionLevel = currentTrackingProtectionLevel,
        sitePermissionSettings = currentSitePermissionSettings,
        onReopenSession = { crashedTabId, crashedSession, lastUrl ->
            sessionCoordinator.reopenCrashedSession(crashedSession, lastUrl) {
                synchronized(stateLock) { sessionHolders[crashedTabId]?.awaitingExternalOpen = false }
            }
        },
    )

    private fun activeLiveSession(): GeckoSession? = synchronized(stateLock) {
        val selectedId = stateStore.selectedTabId ?: return null
        sessionHolders[selectedId]?.session
    }

    private fun captureThumbnailForTab(
        tabId: String,
        requireIdle: Boolean = true,
        onCapturedInMemory: (() -> Unit)? = null,
    ) {
        if (thumbnailStore.isLowMemory()) {
            onCapturedInMemory?.invoke()
            return
        }
        val view = sessionCoordinator.getAttachedView() ?: run {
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
        val (hasLiveSession, canCaptureRecord) = synchronized(stateLock) {
            val record = stateStore.getTab(tabId)
            val session = sessionHolders[tabId]?.session
            val live = session != null && view.session === session
            val eligible = record != null &&
                record.sessionState.hasPaintedFirstFrame &&
                record.sessionState.error == null &&
                record.sessionState.currentUrl.isNotBlank() &&
                (!requireIdle || !record.sessionState.isLoading)
            live to eligible
        }
        if (!hasLiveSession || !canCaptureRecord) {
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

    private fun updateTopStatusBarInsetPx(insetPx: Int) {
        val clamped = insetPx.coerceAtLeast(0)
        currentTopStatusBarInsetPx = clamped
        val selectedId = synchronized(stateLock) { stateStore.selectedTabId } ?: return
        zoomExtensionBridge.setStatusBarInsetPx(selectedId, clamped)
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun emitSnapshotsLocked(notifyPersistence: Boolean = true) {
        val selectedId = stateStore.selectedTabId
        val record = selectedId?.let { stateStore.getTab(it) }
        val sessionState = record?.sessionState ?: BrowserSessionState()

        val newTabs = stateStore.toTabsSnapshot()
        if (_tabsState.value != newTabs) {
            _tabsState.value = newTabs
        }

        val newProgress = ActiveTabProgressState(
            tabId = selectedId,
            isLoading = sessionState.isLoading,
            progress = sessionState.progress,
            hasPaintedFirstFrame = sessionState.hasPaintedFirstFrame,
            pagePaintSequence = sessionState.pagePaintSequence,
        )
        if (_activeProgressState.value != newProgress) {
            _activeProgressState.value = newProgress
        }

        val newNav = ActiveTabNavigationState(
            tabId = selectedId,
            url = sessionState.currentUrl,
            title = sessionState.title,
            isPrivate = record?.isPrivate ?: false,
            canGoBack = sessionState.canGoBack,
            canGoForward = sessionState.canGoForward,
            isSecure = sessionState.isSecure,
            isDesktopMode = sessionState.isDesktopMode,
            zoomLevel = sessionState.zoomPercent,
            isFullscreen = sessionState.isFullscreen,
            findInPage = sessionState.findInPage,
            error = sessionState.error,
        )
        if (_activeNavigationState.value != newNav) {
            _activeNavigationState.value = newNav
        }

        if (notifyPersistence) {
            _persistedSnapshot.tryEmit(stateStore.toPersistedSnapshot())
        }
    }

    override fun dismissScriptPrompt(requestId: String) = interactionQueue.takeIfMatches<PendingInteraction.ScriptAlert>(requestId) { it.dismiss() }

    override fun confirmScriptDialog(requestId: String, accepted: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.ScriptConfirm>(requestId) { it.resolve(accepted) }

    override fun submitScriptPrompt(requestId: String, value: String?) = interactionQueue.takeIfMatches<PendingInteraction.ScriptPrompt>(requestId) { it.resolve(value) }

    override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = interactionQueue.takeIfMatches<PendingInteraction.FileUpload>(requestId) { it.resolve(uriStrings) }

    override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = interactionQueue.takeIfMatches<PendingInteraction.OsPermission>(requestId) { it.resolve(grants) }

    override fun resolveSitePermission(requestId: String, allow: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.SitePermission>(requestId) { it.resolve(allow) }

    override fun resolveDownload(requestId: String, confirmed: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.DownloadConfirmation>(requestId) { it.resolve(confirmed) }
}
