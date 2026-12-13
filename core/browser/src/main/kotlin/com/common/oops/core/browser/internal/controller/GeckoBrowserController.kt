/*
 * Copyright 2026 Oops Project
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
package com.common.oops.core.browser.internal.controller

import android.content.Context
import com.common.oops.core.browser.BrowserController
import com.common.oops.core.browser.BrowserSurfaceHost
import com.common.oops.core.browser.internal.downloads.DownloadHandoffHandler
import com.common.oops.core.browser.internal.engine.EngineSessionAdapter
import com.common.oops.core.browser.internal.engine.EngineStorageGateway
import com.common.oops.core.browser.internal.engine.GeckoRuntimeManager
import com.common.oops.core.browser.internal.engine.GeckoSessionBridge
import com.common.oops.core.browser.internal.engine.GeckoSessionFactory
import com.common.oops.core.browser.internal.engine.GeckoTabSessionCoordinator
import com.common.oops.core.browser.internal.engine.MainThreadDispatcher
import com.common.oops.core.browser.internal.engine.NetworkMeteredChecker
import com.common.oops.core.browser.internal.engine.SpeculativeSessionHolder
import com.common.oops.core.browser.internal.extensions.GeckoZoomExtensionBridge
import com.common.oops.core.browser.internal.finder.GeckoFindInPageHelper
import com.common.oops.core.browser.internal.security.GeckoSiteSecurityController
import com.common.oops.core.browser.internal.security.SessionPermissionStore
import com.common.oops.core.browser.internal.state.ActiveTabProgressPublisher
import com.common.oops.core.browser.internal.state.PendingInteraction
import com.common.oops.core.browser.internal.state.TabRecord
import com.common.oops.core.browser.internal.state.TabScopedInteractionQueue
import com.common.oops.core.browser.internal.thumbnails.GeckoTabThumbnailHelper
import com.common.oops.core.browser.internal.thumbnails.TabThumbnailStore
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.model.browser.BrowserDownloadEvent
import com.common.oops.core.model.browser.BrowserErrorType
import com.common.oops.core.model.browser.BrowserExternalUriEvent
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.model.browser.BrowserSessionState
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.ContextMenuTarget
import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.SitePermissionEntry
import com.common.oops.core.model.browser.SitePermissionScope
import com.common.oops.core.model.browser.SitePermissionState
import com.common.oops.core.model.browser.SiteSecurityInfo
import com.common.oops.core.model.browser.VisitedPageEvent
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.DohProtectionLevel
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.SitePermissionSettings
import com.common.oops.core.model.data.TrackingProtectionLevel
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin `@Singleton` [BrowserController] facade delegating navigation, tab management,
 * privacy/security policy, session lifecycle, thumbnails, and find-in-page to dedicated coordinators.
 */
@Singleton
internal class GeckoBrowserController @Inject constructor(
    @ApplicationContext appContext: Context,
    private val runtime: Lazy<GeckoRuntime>,
    private val runtimeManager: GeckoRuntimeManager,
    private val mainThreadDispatcher: MainThreadDispatcher,
    storageGateway: EngineStorageGateway,
    networkMeteredChecker: NetworkMeteredChecker,
    @ApplicationScope appScope: CoroutineScope,
    @Dispatcher(OopsDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    private val downloadHandoffHandler: DownloadHandoffHandler,
    thumbnailStore: TabThumbnailStore,
) : BrowserController {

    private val sessionPermissionStore = SessionPermissionStore()
    private val interactionQueue = TabScopedInteractionQueue()
    private val progressPublisher = ActiveTabProgressPublisher()
    private val lifecycleCoordinator = GeckoTabLifecycleCoordinator(mainThreadDispatcher, appScope)
    private lateinit var tabOperationsCoordinator: GeckoTabOperationsCoordinator

    private val siteSecurityController: GeckoSiteSecurityController = GeckoSiteSecurityController(
        storageGateway = storageGateway,
        sessionPermissionStore = sessionPermissionStore,
        appScope = appScope,
        getSelectedTabId = { tabStateHolder.selectedTabId() },
    )
    private val tabStateHolder: GeckoTabStateHolder = GeckoTabStateHolder(
        sessionPermissionStore = sessionPermissionStore,
        interactionQueue = interactionQueue,
        progressPublisher = progressPublisher,
        lifecycleCoordinator = lifecycleCoordinator,
        siteSecurityController = siteSecurityController,
        runOnMainThread = mainThreadDispatcher::run,
    )
    private val privacyCoordinator: GeckoPrivacyPolicyCoordinator = GeckoPrivacyPolicyCoordinator(
        runtime = runtime,
        mainThreadDispatcher = mainThreadDispatcher,
        sessionPermissionStore = sessionPermissionStore,
        siteSecurityController = siteSecurityController,
    )
    private val sessionBridge: GeckoSessionBridge = GeckoSessionBridge(
        appContext = appContext,
        runtime = runtime,
        appScope = appScope,
        ioDispatcher = ioDispatcher,
        interactionQueue = interactionQueue,
        downloadHandoffHandler = downloadHandoffHandler,
        sessionPermissionStore = sessionPermissionStore,
        networkMeteredChecker = networkMeteredChecker,
        externalUriEvents = tabStateHolder.externalUriEventsFlow,
        userMessages = tabStateHolder.userMessagesFlow,
        runOnMainThread = mainThreadDispatcher::run,
    )
    private val sessionCoordinator: GeckoTabSessionCoordinator = GeckoTabSessionCoordinator(
        runtime = runtime,
        speculativeSessionHolder = SpeculativeSessionHolder(
            createSession = { isPrivate, isDesktopMode ->
                sessionBridge.createSession(isPrivate, isDesktopMode, privacyCoordinator.currentTrackingProtectionLevel)
            },
            openSession = { session -> session.open(runtime.get()) },
            closeSession = { session -> mainThreadDispatcher.run { if (session.isOpen) session.close() } },
            attachCrashObserver = sessionBridge::attachSpeculativeCrashObserver,
        ),
        runOnMainThread = mainThreadDispatcher::run,
        getSession = tabStateHolder::getSession,
        speculativeConnect = runtimeManager::speculativeConnect,
    )
    private val zoomExtensionBridge: GeckoZoomExtensionBridge = GeckoZoomExtensionBridge(sessionBridge)
    private val thumbnailHelper: GeckoTabThumbnailHelper = GeckoTabThumbnailHelper(
        thumbnailStore = thumbnailStore,
        getAttachedView = { sessionCoordinator.getAttachedView() },
        isTabEligible = { tabId, view, requireIdle ->
            synchronized(tabStateHolder.stateLock) {
                val progressSnapshot = progressPublisher.snapshotFor(tabId)
                GeckoTabThumbnailHelper.isRecordEligible(
                    record = tabStateHolder.stateStore.getTab(tabId),
                    session = tabStateHolder.sessionHolders[tabId]?.session,
                    view = view,
                    requireIdle = requireIdle,
                    hasPaintedFirstFrame = progressSnapshot.hasPaintedFirstFrame,
                    isLoading = progressSnapshot.isLoading,
                )
            }
        },
        onThumbnailSaved = { tabId, path -> tabStateHolder.updateTabRecord(tabId) { it.copy(thumbnailPath = path) } },
    )
    private val sessionFactory: GeckoSessionFactory = GeckoSessionFactory(
        runtime = runtime,
        mainThreadDispatcher = mainThreadDispatcher,
        stateHolder = tabStateHolder,
        sessionBridge = sessionBridge,
        sessionCoordinator = sessionCoordinator,
        zoomExtensionBridge = zoomExtensionBridge,
        privacyCoordinator = privacyCoordinator,
        thumbnailHelper = thumbnailHelper,
        controllerProvider = { this },
    )
    private val navigationCoordinator: GeckoNavigationCoordinator = GeckoNavigationCoordinator(
        stateHolder = tabStateHolder,
        sessionFactory = sessionFactory,
        sessionBridge = sessionBridge,
        sessionCoordinator = sessionCoordinator,
        zoomExtensionBridge = zoomExtensionBridge,
        privacyCoordinator = privacyCoordinator,
        mainThreadDispatcher = mainThreadDispatcher,
    )
    private val findInPageHelper = GeckoFindInPageHelper(
        runOnMainThread = mainThreadDispatcher::run,
        updateTabSessionState = tabStateHolder::updateTabSessionState,
        activeFinderInfo = {
            synchronized(tabStateHolder.stateLock) {
                val id = tabStateHolder.stateStore.selectedTabId ?: return@synchronized null
                Triple(
                    id,
                    tabStateHolder.sessionHolders[id]?.session,
                    tabStateHolder.stateStore.getTab(id)?.sessionState?.findInPage?.query.orEmpty(),
                )
            }
        },
    )

    init {
        tabOperationsCoordinator = GeckoTabOperationsCoordinator(
            stateHolder = tabStateHolder,
            sessionFactory = sessionFactory,
            navigationCoordinator = navigationCoordinator,
            sessionCoordinator = sessionCoordinator,
            privacyCoordinator = privacyCoordinator,
            thumbnailHelper = thumbnailHelper,
            thumbnailStore = thumbnailStore,
            mainThreadDispatcher = mainThreadDispatcher,
        )
    }

    override val surfaceHost: BrowserSurfaceHost = sessionCoordinator
    override val tabsState: StateFlow<BrowserTabsSnapshot> = tabStateHolder.tabsState
    override val activeProgressState: StateFlow<ActiveTabProgressState> = progressPublisher.activeProgressState
    override val activeNavigationState: StateFlow<ActiveTabNavigationState> = tabStateHolder.activeNavigationState
    override val persistedSnapshot: Flow<List<PersistedTab>> = tabStateHolder.persistedSnapshotFlow.asSharedFlow()
    override val visitedPages: Flow<VisitedPageEvent> = tabStateHolder.visitedPagesFlow.asSharedFlow()
    override val interactionRequest: StateFlow<BrowserInteractionRequest?> = interactionQueue.current
    override val externalUriEvents: Flow<BrowserExternalUriEvent> = tabStateHolder.externalUriEventsFlow.asSharedFlow()
    override val userMessages: Flow<String> = tabStateHolder.userMessagesFlow.asSharedFlow()
    override val downloadEvents: Flow<BrowserDownloadEvent> = downloadHandoffHandler.downloadEvents
    override val privateSessionEndedEvents: Flow<Unit> = tabStateHolder.privateSessionEndedEventsFlow.asSharedFlow()
    override val contextMenuRequest: StateFlow<ContextMenuTarget?> = tabStateHolder.contextMenuRequestFlow.asStateFlow()
    override val activeSiteSecurityState: StateFlow<SiteSecurityInfo?> = siteSecurityController.activeSiteSecurityState

    override fun loadUrl(url: String) = navigationCoordinator.loadUrl(url)
    override fun reload() = navigationCoordinator.reload()
    override fun stopLoading() = navigationCoordinator.stopLoading()
    override fun goBack() = navigationCoordinator.goBack()
    override fun goForward() = navigationCoordinator.goForward()
    override fun exitFullscreen() = navigationCoordinator.exitFullscreen()
    override fun setDesktopMode(enabled: Boolean) = navigationCoordinator.setDesktopMode(enabled)
    override fun setZoomPercent(zoomPercent: Int) = navigationCoordinator.setZoomPercent(zoomPercent)
    override suspend fun processBackPressed(): Boolean = navigationCoordinator.processBackPressed()

    override fun openNewTab(url: String?, parentTabId: String?, select: Boolean, isPrivate: Boolean): String = tabOperationsCoordinator.openNewTab(url, parentTabId, select, isPrivate)
    override fun openUrlInActiveOrNewTab(url: String) = tabOperationsCoordinator.openUrlInActiveOrNewTab(url)
    override fun selectTab(tabId: String) = tabOperationsCoordinator.selectTab(tabId)
    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean = tabOperationsCoordinator.closeTab(tabId, selectParentIfExists)
    override fun closeTabs(tabIds: Set<String>): Int = tabOperationsCoordinator.closeTabs(tabIds)
    override fun undoCloseTabs(): Boolean = tabOperationsCoordinator.undoCloseTabs()
    override fun purgeExpiredTabs(tabIds: Set<String>) = tabOperationsCoordinator.purgeExpiredTabs(tabIds)
    override fun warmUp() = sessionFactory.warmUp()
    override fun prepareSpeculativeSession(isPrivate: Boolean, speculativeUrl: String?) = sessionFactory.prepareSpeculativeSession(isPrivate, speculativeUrl)
    override fun clearSpeculativeSession() = sessionFactory.clearSpeculativeSession()
    override fun trimMemory(level: Int) = tabOperationsCoordinator.trimMemory(level)
    override fun flushActiveSessionState() = tabOperationsCoordinator.flushActiveSessionState()
    override fun captureActiveThumbnail() = tabOperationsCoordinator.captureActiveThumbnail()
    override suspend fun captureActiveThumbnailBeforeTransition(timeoutMs: Long) = tabOperationsCoordinator.captureActiveThumbnailBeforeTransition(timeoutMs)
    override fun restorePersistedSnapshot(tabs: List<PersistedTab>) = tabOperationsCoordinator.restorePersistedSnapshot(tabs)
    override fun currentPersistedSnapshot(): List<PersistedTab> = tabOperationsCoordinator.currentPersistedSnapshot()

    override fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
        val sessions = synchronized(tabStateHolder.stateLock) { GeckoPrivacyPolicyCoordinator.collectLiveSessions(tabStateHolder.sessionHolders) }
        privacyCoordinator.setTrackingProtectionLevel(level, sessions)
    }
    override fun setHttpsOnlyMode(mode: HttpsOnlyMode) = privacyCoordinator.setHttpsOnlyMode(mode)
    override fun setDohSettings(level: DohProtectionLevel, providerUri: String) = privacyCoordinator.setDohSettings(level, providerUri)
    override fun setGlobalPrivacyControlEnabled(enabled: Boolean) = privacyCoordinator.setGlobalPrivacyControlEnabled(enabled)
    override fun setSitePermissionSettings(settings: SitePermissionSettings) {
        val sessions = synchronized(tabStateHolder.stateLock) { GeckoPrivacyPolicyCoordinator.collectLiveSessions(tabStateHolder.sessionHolders) }
        privacyCoordinator.setSitePermissionSettings(settings, sessions)
    }
    override fun setCookieBannerMode(normalMode: CookieBannerMode, privateMode: CookieBannerMode) = privacyCoordinator.setCookieBannerMode(normalMode, privateMode)
    override fun setPreferredColorScheme(darkThemeConfig: DarkThemeConfig) = mainThreadDispatcher.run {
        runtimeManager.setPreferredColorScheme(darkThemeConfig)
    }
    override suspend fun getSitePermissions(origin: String, isPrivate: Boolean): List<SitePermissionEntry> = privacyCoordinator.getSitePermissions(origin, isPrivate)
    override suspend fun setSitePermission(origin: String, scope: SitePermissionScope, decision: SitePermissionState, isPrivate: Boolean) = privacyCoordinator.setSitePermission(origin, scope, decision, isPrivate)
    override suspend fun setTrackingProtectionException(origin: String, exempt: Boolean, isPrivate: Boolean) {
        privacyCoordinator.setTrackingProtectionException(tabStateHolder.selectedTabId(), origin, exempt, isPrivate)
        mainThreadDispatcher.run { reload() }
    }
    override suspend fun setCookieBannerException(domain: String, exempt: Boolean, isPrivate: Boolean) {
        privacyCoordinator.setCookieBannerException(tabStateHolder.selectedTabId(), domain, exempt, isPrivate)
        mainThreadDispatcher.run { reload() }
    }
    override suspend fun clearSiteData(domain: String): Result<Unit> = privacyCoordinator.clearSiteData(domain)
    override fun allowHttpsOnlyBypassAndReload() {
        val (targetId, failingUrl) = synchronized(tabStateHolder.stateLock) {
            val id = tabStateHolder.stateStore.selectedTabId ?: return
            val url = tabStateHolder.stateStore.getTab(id)?.sessionState?.error?.failingUrl?.takeIf { it.isNotBlank() } ?: return
            tabStateHolder.stateStore.updateTab(id) { it.copy(sessionState = it.sessionState.copy(error = null)) }
            tabStateHolder.emitSnapshotsLocked()
            id to url
        }
        val session = sessionFactory.acquireOrCreateSession(targetId, skipFallbackLoad = true) ?: return
        privacyCoordinator.allowHttpsOnlyBypassAndReload(targetId, failingUrl, session)
    }
    override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> = privacyCoordinator.clearEngineData(categories)

    override fun startFindInPage() = findInPageHelper.startFindInPage(tabStateHolder.selectedTabId())
    override fun findInPage(query: String) = findInPageHelper.findInPage(query)
    override fun findNextInPage(forward: Boolean) = findInPageHelper.findNextInPage(forward)
    override fun clearFindInPage() = findInPageHelper.clearFindInPage()
    override fun dismissContextMenu() {
        tabStateHolder.contextMenuRequestFlow.value = null
    }
    override fun startDownloadFromUrl(url: String, fileName: String?, isPrivate: Boolean) {
        if (url.isNotBlank()) downloadHandoffHandler.enqueueDirectUrl(url, fileName, isPrivate, ::emitDownloadEvent)
    }

    override fun dismissScriptPrompt(requestId: String) = interactionQueue.takeIfMatches<PendingInteraction.ScriptAlert>(requestId) { it.dismiss() }
    override fun confirmScriptDialog(requestId: String, accepted: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.ScriptConfirm>(requestId) { it.resolve(accepted) }
    override fun submitScriptPrompt(requestId: String, value: String?) = interactionQueue.takeIfMatches<PendingInteraction.ScriptPrompt>(requestId) { it.resolve(value) }
    override fun resolveChoicePrompt(requestId: String, selectedIds: List<String>?) = interactionQueue.takeIfMatches<PendingInteraction.ChoicePrompt>(requestId) { it.resolve(selectedIds) }
    override fun resolveDateTimePrompt(requestId: String, value: String?) = interactionQueue.takeIfMatches<PendingInteraction.DateTimePrompt>(requestId) { it.resolve(value) }
    override fun resolveColorPrompt(requestId: String, color: String?) = interactionQueue.takeIfMatches<PendingInteraction.ColorPrompt>(requestId) { it.resolve(color) }
    override fun resolveAuthPrompt(requestId: String, username: String?, password: String?) = interactionQueue.takeIfMatches<PendingInteraction.AuthPrompt>(requestId) { it.resolve(username, password) }
    override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = interactionQueue.takeIfMatches<PendingInteraction.FileUpload>(requestId) { it.resolve(uriStrings) }
    override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = interactionQueue.takeIfMatches<PendingInteraction.OsPermission>(requestId) { it.resolve(grants) }
    override fun resolveSitePermission(requestId: String, allow: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.SitePermission>(requestId) { it.resolve(allow) }
    override fun resolveDownload(requestId: String, confirmed: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.DownloadConfirmation>(requestId) { it.resolve(confirmed) }

    internal fun openChildTabFromNewSession(parentTabId: String, initialUrl: String): GeckoSession = sessionFactory.openChildTabFromNewSession(parentTabId, initialUrl)
    internal fun isInitialLoad(tabId: String): Boolean = tabStateHolder.isInitialLoad(tabId)
    internal fun resetInitialLoad(tabId: String) = tabStateHolder.resetInitialLoad(tabId)
    internal fun markNonInitialLoad(tabId: String) = tabStateHolder.markNonInitialLoad(tabId)
    internal fun setPageLoadingUrl(tabId: String, url: String) = tabStateHolder.setPageLoadingUrl(tabId, url)
    internal fun pageLoadingUrl(tabId: String): String? = tabStateHolder.pageLoadingUrl(tabId)
    internal fun onContextMenuRequested(target: ContextMenuTarget) {
        tabStateHolder.contextMenuRequestFlow.value = target
    }
    internal fun emitDownloadEvent(event: BrowserDownloadEvent) = downloadHandoffHandler.emit(event)
    internal fun currentUrlForTab(tabId: String): String = tabStateHolder.currentUrlForTab(tabId)
    internal fun currentTitleForTab(tabId: String): String = tabStateHolder.currentTitleForTab(tabId)
    internal fun emitVisitedPageIfNormal(tabId: String, url: String, title: String) = tabStateHolder.historyEmitter.emitVisitedPageIfNormal(url, title, isTabPrivate(tabId))
    internal fun captureThumbnailIfSelected(tabId: String) {
        if (tabStateHolder.selectedTabId() == tabId) mainThreadDispatcher.run { thumbnailHelper.capture(tabId) }
    }
    internal fun clearFinderForTab(tabId: String) = tabStateHolder.clearFindInPageForTab(tabId)
    internal fun clearFindInPageForTab(tabId: String) = tabStateHolder.clearFindInPageForTab(tabId)
    internal fun updateTabRecord(tabId: String, transform: (TabRecord) -> TabRecord) = tabStateHolder.updateTabRecord(tabId, transform)
    internal fun updateTabSessionState(tabId: String, transform: (BrowserSessionState) -> BrowserSessionState) = tabStateHolder.updateTabSessionState(tabId, transform)
    internal fun onPageStarted(tabId: String, progressStart: Int) = navigationCoordinator.onPageStarted(tabId, progressStart)
    internal fun onProgressChanged(tabId: String, progress: Int) = navigationCoordinator.onProgressChanged(tabId, progress)
    internal fun onPageStopped(tabId: String, success: Boolean, hasRealPage: Boolean, progressStop: Int) = navigationCoordinator.onPageStopped(tabId, success, hasRealPage, progressStop)
    internal fun onLoadError(tabId: String, uri: String?, errorType: BrowserErrorType, detail: String) = navigationCoordinator.onLoadError(tabId, uri, errorType, detail)
    internal fun markFirstFramePainted(tabId: String) = navigationCoordinator.markFirstFramePainted(tabId)
    internal fun updateSerializedSessionState(tabId: String, serializedState: String) = navigationCoordinator.updateSerializedSessionState(tabId, serializedState)
    internal fun isTabPrivate(tabId: String): Boolean = tabStateHolder.isTabPrivate(tabId)
    internal fun onCrossOriginNavigation(tabId: String, newOrigin: String) = navigationCoordinator.onCrossOriginNavigation(tabId, newOrigin)
    internal fun onLocationSecurityUpdated(tabId: String, url: String, perms: List<GeckoSession.PermissionDelegate.ContentPermission>) = navigationCoordinator.onLocationSecurityUpdated(tabId, url, perms)
    internal fun onSecurityChanged(tabId: String, securityInfo: GeckoSession.ProgressDelegate.SecurityInformation) = navigationCoordinator.onSecurityChanged(tabId, securityInfo)
    internal fun onContentBlocked(tabId: String, event: ContentBlocking.BlockEvent, session: EngineSessionAdapter? = null) = siteSecurityController.onContentBlocked(tabId, event, session)
    internal fun onCookieBannerDetected(tabId: String) = siteSecurityController.onCookieBannerDetected(tabId)
    internal fun onCookieBannerHandled(tabId: String) = siteSecurityController.onCookieBannerHandled(tabId)
}
