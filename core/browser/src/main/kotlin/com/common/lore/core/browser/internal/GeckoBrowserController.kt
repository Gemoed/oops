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
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.browser.internal.extensions.GeckoExtensionController
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BrowserDownloadEvent
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.ContextMenuTarget
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.SitePermissionEntry
import com.common.lore.core.model.browser.SitePermissionScope
import com.common.lore.core.model.browser.SitePermissionState
import com.common.lore.core.model.browser.SiteSecurityInfo
import com.common.lore.core.model.browser.TabTranslationState
import com.common.lore.core.model.browser.VisitedPageEvent
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.CookieBannerMode
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.GlobalPermissionPolicy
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
import org.mozilla.geckoview.ContentBlocking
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
    private val extensionController: Lazy<GeckoExtensionController>,
    private val translationController: GeckoTranslationController,
) : BrowserController {

    private val stateLock = Any()
    private val stateStore = MultiTabStateStore()
    private val sessionHolders = mutableMapOf<String, GeckoSessionHolder>()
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

    override val downloadEvents: Flow<BrowserDownloadEvent> = downloadHandoffHandler.downloadEvents

    private val _privateSessionEndedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    override val privateSessionEndedEvents: Flow<Unit> = _privateSessionEndedEvents.asSharedFlow()

    private val _contextMenuRequest = MutableStateFlow<ContextMenuTarget?>(null)
    override val contextMenuRequest: StateFlow<ContextMenuTarget?> = _contextMenuRequest.asStateFlow()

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
        onInstallExtensionUri = { url, method ->
            extensionController.get().installExtension(url = url, method = method)
        },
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
    )

    override val surfaceHost: BrowserSurfaceHost = sessionCoordinator
    private val historyEmitter = GeckoHistoryEmitter(_visitedPages)
    private val zoomExtensionBridge = GeckoZoomExtensionBridge(sessionBridge)
    private val siteSecurityController = GeckoSiteSecurityController(
        runtime = runtime,
        sessionPermissionStore = sessionPermissionStore,
        runOnMainThread = ::runOnMainThread,
        getSelectedTabId = { synchronized(stateLock) { stateStore.selectedTabId } },
    )
    override val activeSiteSecurityState: StateFlow<SiteSecurityInfo?> = siteSecurityController.activeSiteSecurityState
    override val activeTranslationState: StateFlow<TabTranslationState> = translationController.activeTranslationState
    private val findInPageHelper = GeckoFindInPageHelper(
        runOnMainThread = ::runOnMainThread,
        updateTabSessionState = ::updateTabSessionState,
        activeFinderInfo = {
            synchronized(stateLock) {
                val id = stateStore.selectedTabId ?: return@synchronized null
                Triple(id, sessionHolders[id]?.session, stateStore.getTab(id)?.sessionState?.findInPage?.query.orEmpty())
            }
        },
    )
    private val thumbnailHelper: GeckoTabThumbnailHelper = GeckoTabThumbnailHelper(
        thumbnailStore = thumbnailStore,
        getAttachedView = { sessionCoordinator.getAttachedView() },
        isTabEligible = { tabId, view, requireIdle ->
            synchronized(stateLock) {
                GeckoTabThumbnailHelper.isRecordEligible(
                    record = stateStore.getTab(tabId),
                    session = sessionHolders[tabId]?.session,
                    view = view,
                    requireIdle = requireIdle,
                )
            }
        },
        onThumbnailSaved = { tabId, path -> updateTabRecord(tabId) { it.copy(thumbnailPath = path) } },
    )

    @Volatile
    private var currentTrackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT

    @Volatile
    private var currentHttpsOnlyMode: HttpsOnlyMode = HttpsOnlyMode.ALL_TABS

    @Volatile
    private var bypassedHttpsOnlyHost: String? = null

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
            val holder = sessionHolders.getOrPut(targetId) { GeckoSessionHolder() }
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
        val tabId = synchronized(stateLock) {
            val targetId = stateStore.selectedTabId ?: return
            stateStore.updateTab(targetId) { record ->
                record.copy(sessionState = record.sessionState.copy(zoomPercent = clamped))
            }
            emitSnapshotsLocked()
            targetId
        }
        zoomExtensionBridge.setZoomPercent(tabId, clamped)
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
            thumbnailHelper.capture(previousSelectedId)
        }

        val (created, sessionToLoad) = synchronized(stateLock) {
            val record = stateStore.openNewTab(
                url = url,
                parentTabId = parentTabId,
                select = select,
                isPrivate = isPrivate,
            )
            val holder = sessionHolders.getOrPut(record.id) { GeckoSessionHolder() }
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
        bypassedHttpsOnlyHost = null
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
            val runtimeSettings = runtime.get().settings
            runtimeSettings.setLnaEnabled(true)
            runtimeSettings.setLnaBlocking(settings.localNetworkDevices == GlobalPermissionPolicy.BLOCKED)
            for (session in sessions) {
                (session.permissionDelegate as? LorePermissionDelegate)?.sitePermissionSettings = settings
            }
        }
    }

    override fun setCookieBannerMode(normalMode: CookieBannerMode, privateMode: CookieBannerMode) {
        runOnMainThread {
            RuntimeSettingsMapper.applyCookieBannerModes(normalMode, privateMode, runtime.get().settings.contentBlocking)
        }
    }

    override suspend fun getSitePermissions(origin: String, isPrivate: Boolean): List<SitePermissionEntry> = siteSecurityController.getSitePermissions(origin, isPrivate)

    override suspend fun setSitePermission(origin: String, scope: SitePermissionScope, decision: SitePermissionState, isPrivate: Boolean) = siteSecurityController.setSitePermission(origin, scope, decision, isPrivate)

    override suspend fun setTrackingProtectionException(origin: String, exempt: Boolean, isPrivate: Boolean) {
        val tabId = synchronized(stateLock) { stateStore.selectedTabId }
        siteSecurityController.setTrackingProtectionException(tabId, origin, exempt, isPrivate)
        runOnMainThread { reload() }
    }

    override suspend fun setCookieBannerException(domain: String, exempt: Boolean, isPrivate: Boolean) {
        val tabId = synchronized(stateLock) { stateStore.selectedTabId }
        siteSecurityController.setCookieBannerException(tabId, domain, exempt, isPrivate)
        runOnMainThread { reload() }
    }

    override suspend fun clearSiteData(domain: String): Result<Unit> = siteSecurityController.clearSiteData(domain)

    override fun setTranslationOfferPopupEnabled(enabled: Boolean) {
        runOnMainThread { RuntimeSettingsMapper.applyTranslationsOfferPopup(enabled, runtime.get().settings) }
    }

    override fun translateActivePage(fromLanguage: String, toLanguage: String) {
        val (tabId, session) = activeTabIdAndSession() ?: return
        translationController.translateSession(tabId, session, fromLanguage, toLanguage)
    }

    override fun restoreActivePageOriginal() {
        val (tabId, session) = activeTabIdAndSession() ?: return
        translationController.restoreOriginal(tabId, session)
    }

    override fun setNeverTranslateActiveSite(neverTranslate: Boolean) {
        val (tabId, session) = activeTabIdAndSession() ?: return
        translationController.setNeverTranslateSite(tabId, session, neverTranslate)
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
        bypassedHttpsOnlyHost = Uri.parse(httpUrl).host?.lowercase()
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

    override fun startFindInPage() = findInPageHelper.startFindInPage(synchronized(stateLock) { stateStore.selectedTabId })

    override fun findInPage(query: String) = findInPageHelper.findInPage(query)

    override fun findNextInPage(forward: Boolean) = findInPageHelper.findNextInPage(forward)

    override fun clearFindInPage() = findInPageHelper.clearFindInPage()

    override fun selectTab(tabId: String) {
        val previousSelectedId = synchronized(stateLock) { stateStore.selectedTabId }
        if (previousSelectedId != null && previousSelectedId != tabId && bypassedHttpsOnlyHost != null) {
            bypassedHttpsOnlyHost = null
            runOnMainThread { RuntimeSettingsMapper.applyHttpsOnlyMode(currentHttpsOnlyMode, runtime.get().settings) }
        }
        val previousSession = if (previousSelectedId != null && previousSelectedId != tabId) {
            thumbnailHelper.capture(previousSelectedId)
            val prev = synchronized(stateLock) {
                stateStore.updateTab(previousSelectedId) { record ->
                    record.copy(
                        sessionState = record.sessionState.copy(
                            findInPage = FindInPageMapper.cleared(),
                        ),
                    )
                }
                sessionHolders[previousSelectedId]?.session
            }
            prev?.let { session ->
                runOnMainThread { session.finder.clear() }
            }
            prev
        } else {
            null
        }

        val (selectedSession, isPrivate) = synchronized(stateLock) {
            if (!stateStore.selectTab(tabId)) return
            val session = ensureSessionLocked(tabId)
            val priv = stateStore.getTab(tabId)?.isPrivate ?: false
            emitSnapshotsLocked()
            session to priv
        }
        extensionController.get().onActiveSessionChanged(previousSession, selectedSession, isPrivate)
        sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
    }

    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean {
        val (removed, sessionToClose, privateSessionEnded) = synchronized(stateLock) {
            val hadPrivate = stateStore.hasPrivateTabs()
            val closed = stateStore.closeTab(tabId, selectParentIfExists) ?: return false
            val holder = sessionHolders.remove(tabId)
            emitSnapshotsLocked()
            Triple(closed, holder?.session, hadPrivate && !stateStore.hasPrivateTabs())
        }
        sessionToClose?.let { closeAndDetachSessions(listOf(it)) }
        siteSecurityController.onTabClosed(removed.id)
        translationController.onTabClosed(removed.id)
        thumbnailStore.deleteThumbnails(listOf(removed.id))
        if (privateSessionEnded) _privateSessionEndedEvents.tryEmit(Unit)
        sessionCoordinator.syncAttachedView(stateStore.selectedTabId)
        return true
    }

    override fun closeTabs(tabIds: Set<String>): Int {
        val (removed, sessionsToClose, privateSessionEnded) = synchronized(stateLock) {
            val hadPrivate = stateStore.hasPrivateTabs()
            val closedList = stateStore.closeTabs(tabIds)
            if (closedList.isEmpty()) return 0
            val sessions = closedList.mapNotNull { sessionHolders.remove(it.id)?.session }
            emitSnapshotsLocked()
            Triple(closedList, sessions, hadPrivate && !stateStore.hasPrivateTabs())
        }
        closeAndDetachSessions(sessionsToClose)
        removed.forEach {
            siteSecurityController.onTabClosed(it.id)
            translationController.onTabClosed(it.id)
        }
        thumbnailStore.deleteThumbnails(removed.map { it.id })
        if (privateSessionEnded) _privateSessionEndedEvents.tryEmit(Unit)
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
        removed.forEach {
            siteSecurityController.onTabClosed(it.id)
            translationController.onTabClosed(it.id)
        }
        thumbnailStore.deleteThumbnails(removed.map { it.id })
    }

    private fun closeAndDetachSessions(sessions: List<GeckoSession>) {
        for (session in sessions) {
            extensionController.get().onSessionClosed(session)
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
            val sessions = collectSessionsForMemoryTrim(stateStore, sessionHolders)
            if (sessions.isNotEmpty()) emitSnapshotsLocked()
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
            thumbnailHelper.capture(selectedId)
        }
    }

    override suspend fun captureActiveThumbnailBeforeTransition(timeoutMs: Long) {
        val selectedId = synchronized(stateLock) { stateStore.selectedTabId } ?: return
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                runOnMainThread {
                    thumbnailHelper.capture(selectedId, requireIdle = false) {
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
        extensionController.get().onTabsRestored()
    }

    override fun currentPersistedSnapshot(): List<PersistedTab> = synchronized(stateLock) {
        stateStore.toPersistedSnapshot()
    }

    internal fun openChildTabFromNewSession(parentTabId: String, initialUrl: String): GeckoSession {
        thumbnailHelper.capture(parentTabId)
        val childSession = synchronized(stateLock) {
            val parentIsPrivate = stateStore.getTab(parentTabId)?.isPrivate ?: false
            val record = stateStore.openNewTab(
                url = initialUrl,
                parentTabId = parentTabId,
                select = true,
                isPrivate = parentIsPrivate,
            )
            val holder = GeckoSessionHolder(
                isInitialLoad = initialUrl.isBlank(),
                awaitingExternalOpen = true,
            )
            val createdSession = configureSessionDelegates(record.id, isPrivate = parentIsPrivate)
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
            val holder = sessionHolders.getOrPut(tabId) { GeckoSessionHolder() }
            holder.isInitialLoad = false
            holder.awaitingExternalOpen = false
        }
    }

    internal fun setPageLoadingUrl(tabId: String, url: String) {
        synchronized(stateLock) {
            val holder = sessionHolders.getOrPut(tabId) { GeckoSessionHolder() }
            holder.pageLoadingUrl = url
            holder.awaitingExternalOpen = false
        }
    }

    internal fun pageLoadingUrl(tabId: String): String? = synchronized(stateLock) {
        sessionHolders[tabId]?.pageLoadingUrl
    }

    internal fun onContextMenuRequested(target: ContextMenuTarget) {
        _contextMenuRequest.value = target
    }

    override fun dismissContextMenu() {
        _contextMenuRequest.value = null
    }

    override fun startDownloadFromUrl(url: String, fileName: String?, isPrivate: Boolean) {
        if (url.isBlank()) return
        downloadHandoffHandler.enqueueDirectUrl(url, fileName, isPrivate, ::emitDownloadEvent)
    }

    internal fun emitDownloadEvent(event: BrowserDownloadEvent) {
        downloadHandoffHandler.emit(event)
    }

    internal fun currentUrlForTab(tabId: String): String = synchronized(stateLock) { stateStore.getTab(tabId)?.sessionState?.currentUrl.orEmpty() }

    internal fun currentTitleForTab(tabId: String): String = synchronized(stateLock) { stateStore.getTab(tabId)?.sessionState?.title.orEmpty() }

    internal fun emitVisitedPageIfNormal(tabId: String, url: String, title: String) {
        val record = synchronized(stateLock) { stateStore.getTab(tabId) } ?: return
        historyEmitter.emitVisitedPageIfNormal(url, title, record.isPrivate)
    }

    internal fun captureThumbnailIfSelected(tabId: String) {
        val isSelected = synchronized(stateLock) { stateStore.selectedTabId == tabId }
        if (!isSelected) return
        runOnMainThread { thumbnailHelper.capture(tabId) }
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
        val holder = sessionHolders.getOrPut(tabId) { GeckoSessionHolder() }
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
            configureSessionDelegates(tabId = tabId, existingSession = speculative)
        } else {
            configureSessionDelegates(
                tabId = tabId,
                isPrivate = isPrivate,
                isDesktopMode = isDesktopMode,
            ).also { it.open(runtime.get()) }
        }
        holder.session = created
        holder.awaitingExternalOpen = false
        extensionController.get().onSessionCreated(created, isPrivate, stateStore.selectedTabId == tabId)
        zoomExtensionBridge.attachZoomExtension(
            tabId = tabId,
            session = created,
            getCurrentZoom = { synchronized(stateLock) { stateStore.getTab(tabId)?.sessionState?.zoomPercent ?: 100 } },
        )
        sessionBridge.attachFaviconExtension(created) { iconUrl, pageOrigin ->
            val isValidScheme = iconUrl.startsWith("https://", ignoreCase = true) ||
                iconUrl.startsWith("http://", ignoreCase = true) ||
                iconUrl.startsWith("data:image/", ignoreCase = true)
            if (!isValidScheme) return@attachFaviconExtension
            val currentUrl = currentUrlForTab(tabId)
            val currentOrigin = runCatching {
                val uri = java.net.URI(currentUrl)
                if (!uri.scheme.isNullOrBlank() && !uri.authority.isNullOrBlank()) {
                    "${uri.scheme}://${uri.authority}"
                } else {
                    ""
                }
            }.getOrDefault("")
            if (pageOrigin.isBlank() || currentOrigin.isBlank() || pageOrigin.equals(currentOrigin, ignoreCase = true)) {
                updateTabRecord(tabId) { it.copy(faviconUrl = iconUrl) }
            }
        }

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

    private fun configureSessionDelegates(
        tabId: String,
        existingSession: GeckoSession? = null,
        isPrivate: Boolean = false,
        isDesktopMode: Boolean = false,
    ): GeckoSession {
        val onReopen: (String, GeckoSession, String) -> Unit = { crashedTabId, crashedSession, lastUrl ->
            sessionCoordinator.reopenCrashedSession(crashedSession, lastUrl) {
                synchronized(stateLock) { sessionHolders[crashedTabId]?.awaitingExternalOpen = false }
            }
        }
        return if (existingSession != null) {
            sessionBridge.attachDelegates(
                session = existingSession,
                tabId = tabId,
                controller = this,
                trackingProtectionLevel = currentTrackingProtectionLevel,
                sitePermissionSettings = currentSitePermissionSettings,
                translationController = translationController,
                onReopenSession = onReopen,
            )
        } else {
            sessionBridge.createSessionWithDelegates(
                tabId = tabId,
                controller = this,
                isPrivate = isPrivate,
                isDesktopMode = isDesktopMode,
                trackingProtectionLevel = currentTrackingProtectionLevel,
                sitePermissionSettings = currentSitePermissionSettings,
                translationController = translationController,
                onReopenSession = onReopen,
            )
        }
    }

    private fun activeTabIdAndSession(): Pair<String, GeckoSession?>? = synchronized(stateLock) {
        val id = stateStore.selectedTabId ?: return null
        id to sessionHolders[id]?.session
    }

    private fun activeLiveSession(): GeckoSession? = synchronized(stateLock) {
        val selectedId = stateStore.selectedTabId ?: return null
        sessionHolders[selectedId]?.session
    }

    internal fun isTabPrivate(tabId: String): Boolean = synchronized(stateLock) { stateStore.getTab(tabId)?.isPrivate == true }

    internal fun onLocationSecurityUpdated(
        tabId: String,
        url: String,
        perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
    ) {
        val bypassedHost = bypassedHttpsOnlyHost
        if (bypassedHost != null) {
            val currentHost = Uri.parse(url).host?.lowercase()
            if (currentHost != bypassedHost) {
                bypassedHttpsOnlyHost = null
                runOnMainThread {
                    RuntimeSettingsMapper.applyHttpsOnlyMode(currentHttpsOnlyMode, runtime.get().settings)
                }
            }
        }
        val isPrivate = synchronized(stateLock) { stateStore.getTab(tabId)?.isPrivate ?: false }
        siteSecurityController.onLocationChange(tabId, url, perms, isPrivate)
    }

    internal fun onSecurityChanged(
        tabId: String,
        securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
    ) {
        val (url, isPrivate) = synchronized(stateLock) {
            val tab = stateStore.getTab(tabId)
            (tab?.sessionState?.currentUrl.orEmpty()) to (tab?.isPrivate ?: false)
        }
        siteSecurityController.onSecurityChange(tabId, url, isPrivate, securityInfo)
    }

    internal fun onContentBlocked(tabId: String, event: ContentBlocking.BlockEvent) = siteSecurityController.onContentBlocked(tabId, event)

    internal fun onCookieBannerDetected(tabId: String) = siteSecurityController.onCookieBannerDetected(tabId)

    internal fun onCookieBannerHandled(tabId: String) = siteSecurityController.onCookieBannerHandled(tabId)

    private fun runOnMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun emitSnapshotsLocked(notifyPersistence: Boolean = true) {
        val selectedId = stateStore.selectedTabId
        val newTabs = stateStore.toTabsSnapshot()
        if (_tabsState.value != newTabs) _tabsState.value = newTabs

        val newProgress = stateStore.toActiveProgressState()
        if (_activeProgressState.value != newProgress) _activeProgressState.value = newProgress

        val newNav = stateStore.toActiveNavigationState()
        if (_activeNavigationState.value != newNav) _activeNavigationState.value = newNav

        siteSecurityController.onActiveTabChanged(selectedId)
        translationController.onActiveTabChanged(selectedId)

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

    internal fun openTabFromExtension(url: String?, select: Boolean, isPrivate: Boolean): GeckoSession = openNewTab(url = url, select = select, isPrivate = isPrivate).let { tabId -> synchronized(stateLock) { ensureSessionLocked(tabId) } }

    internal fun closeTabBySession(session: GeckoSession): Boolean = synchronized(stateLock) { sessionHolders.entries.firstOrNull { it.value.session === session }?.key }?.let(::closeTab) ?: false

    internal fun updateTabBySession(session: GeckoSession, active: Boolean?, url: String?): Boolean {
        val tabId = synchronized(stateLock) { sessionHolders.entries.firstOrNull { it.value.session === session }?.key } ?: return false
        if (active == true) selectTab(tabId)
        if (!url.isNullOrBlank()) runOnMainThread { session.loadUri(url) }
        return true
    }

    internal fun closeOrphanedExtensionTabs(activeBaseUrls: Set<String>) {
        val orphanIds = currentPersistedSnapshot().filter { tab ->
            tab.url.startsWith("moz-extension://", ignoreCase = true) && activeBaseUrls.none { base -> tab.url.startsWith(base, ignoreCase = true) }
        }.map { it.id }.toSet()
        if (orphanIds.isNotEmpty()) closeTabs(orphanIds)
    }
}
