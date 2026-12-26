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
package com.common.oops.core.browser.internal.engine

import android.os.Trace
import com.common.oops.core.browser.internal.controller.GeckoBrowserController
import com.common.oops.core.browser.internal.controller.GeckoPrivacyPolicyCoordinator
import com.common.oops.core.browser.internal.controller.GeckoTabStateHolder
import com.common.oops.core.browser.internal.extensions.GeckoZoomExtensionBridge
import com.common.oops.core.browser.internal.state.GeckoSessionHolder
import com.common.oops.core.browser.internal.state.TabIdGenerator
import com.common.oops.core.browser.internal.thumbnails.GeckoTabThumbnailHelper
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.browser.SpeculativeIntent
import com.common.oops.core.model.telemetry.TelemetryMetric
import dagger.Lazy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import java.net.URI

/**
 * Acquires, lazily restores, configures delegates/extensions, and shuts down [GeckoSession]
 * instances without performing heavy Gecko calls inside [GeckoTabStateHolder.stateLock].
 */
internal class GeckoSessionFactory(
    private val runtime: Lazy<GeckoRuntime>,
    private val mainThreadDispatcher: MainThreadDispatcher,
    private val stateHolder: GeckoTabStateHolder,
    private val sessionBridge: GeckoSessionBridge,
    private val sessionCoordinator: GeckoTabSessionCoordinator,
    private val zoomExtensionBridge: GeckoZoomExtensionBridge,
    private val privacyCoordinator: GeckoPrivacyPolicyCoordinator,
    private val thumbnailHelper: GeckoTabThumbnailHelper,
    private val controllerProvider: () -> GeckoBrowserController,
    private val appScope: CoroutineScope? = null,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onSessionBecameLive: () -> Unit = {},
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) {
    @Volatile
    private var sessionStateLoader: (suspend (String) -> String?)? = null

    fun setSessionStateLoader(loader: (suspend (String) -> String?)?) {
        sessionStateLoader = loader
    }

    fun hasSessionStateLoader(): Boolean = sessionStateLoader != null

    internal fun isSessionStillInstalled(tabId: String, session: GeckoSession): Boolean = synchronized(stateHolder.stateLock) {
        val record = stateHolder.stateStore.getTab(tabId)
        val holder = stateHolder.sessionHolders[tabId]
        record != null && !record.isCrashed && holder?.session === session
    }
    private data class SessionPreparationPlan(
        val existingSession: GeckoSession?,
        val awaitingExternalOpen: Boolean,
        val isPrivate: Boolean,
        val isDesktopMode: Boolean,
        val serializedState: String?,
        val fallbackUrl: String,
        val skipLazySessionStateFetch: Boolean = false,
        val preloadedSessionState: GeckoSession.SessionState? = null,
    )

    fun warmUp() {
        mainThreadDispatcher.run {
            runtime.get()
            sessionBridge.prewarmBuiltInExtensions()
        }
    }

    fun prepareSpeculativeSession(isPrivate: Boolean, speculativeUrl: String?) {
        sessionCoordinator.prepareSpeculativeSession(isPrivate = isPrivate, speculativeUrl = speculativeUrl)
    }

    fun prepareSpeculativeIntent(
        intent: SpeculativeIntent,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): Boolean = sessionCoordinator.handleSpeculativeIntent(
        intent = intent,
        isPrivate = isPrivate,
        isDesktopMode = isDesktopMode,
    )

    fun clearSpeculativeSession() {
        sessionCoordinator.clearSpeculativeSession()
    }

    fun closeAndDetachSessions(sessions: List<GeckoSession>) {
        for (session in sessions) {
            sessionCoordinator.detachViewIfShowing(session)
            sessionCoordinator.closeSessionSafely(session)
        }
    }

    fun acquireOrCreateSession(
        tabId: String,
        skipFallbackLoad: Boolean = false,
        restoreSavedState: Boolean = true,
        publishSnapshotOnInstall: Boolean = true,
    ): GeckoSession? {
        val plan = synchronized(stateHolder.stateLock) {
            val record = stateHolder.stateStore.getTab(tabId) ?: return null
            if (record.isCrashed) return null
            val holder = stateHolder.sessionHolders.getOrPut(tabId) { GeckoSessionHolder() }
            val existing = holder.session
            if (existing != null) {
                stateHolder.stateStore.updateTab(tabId) { it.copy(isEngineSessionLive = true) }
                SessionPreparationPlan(
                    existingSession = existing,
                    awaitingExternalOpen = holder.awaitingExternalOpen,
                    isPrivate = record.isPrivate,
                    isDesktopMode = record.sessionState.isDesktopMode,
                    serializedState = null,
                    fallbackUrl = "",
                )
            } else {
                val progressSnap = stateHolder.progressPublisher.snapshotFor(tabId)
                val shouldAwaitFirstPaint = record.sessionState.currentUrl.isNotBlank() &&
                    record.sessionState.error == null
                if (shouldAwaitFirstPaint && progressSnap.hasPaintedFirstFrame) {
                    stateHolder.progressPublisher.setHasPaintedFirstFrame(tabId, false) {
                        stateHolder.stateStore.selectedTabId == tabId
                    }
                }
                val skipLazyFetch = holder.skipLazySessionStateFetch
                holder.skipLazySessionStateFetch = false
                val preloadedState = if (restoreSavedState) holder.preloadedSessionState else null
                holder.preloadedSessionState = null
                SessionPreparationPlan(
                    existingSession = null,
                    awaitingExternalOpen = holder.awaitingExternalOpen,
                    isPrivate = record.isPrivate,
                    isDesktopMode = record.sessionState.isDesktopMode,
                    serializedState = if (restoreSavedState) {
                        (holder.lastKnownSessionState ?: record.serializedSessionState)
                            ?.takeIf(GeckoSessionStatePolicy::hasRestorableContent)
                    } else {
                        null
                    },
                    fallbackUrl = if (skipFallbackLoad) "" else record.sessionState.currentUrl,
                    skipLazySessionStateFetch = skipLazyFetch,
                    preloadedSessionState = preloadedState,
                )
            }
        }

        val existing = plan.existingSession
        if (existing != null) {
            if (!existing.isOpen && !plan.awaitingExternalOpen) {
                mainThreadDispatcher.run {
                    if (!existing.isOpen) existing.open(runtime.get())
                }
            }
            return existing
        }

        val lazyRestoreWillFetchState = restoreSavedState &&
            appScope != null &&
            !skipFallbackLoad &&
            !plan.isPrivate &&
            !plan.skipLazySessionStateFetch &&
            plan.serializedState.isNullOrBlank() &&
            plan.fallbackUrl.isNotBlank() &&
            sessionStateLoader != null
        val speculative = if (plan.serializedState.isNullOrBlank() && !lazyRestoreWillFetchState) {
            sessionCoordinator.consumeSpeculativeSession(
                isPrivate = plan.isPrivate,
                isDesktopMode = plan.isDesktopMode,
            )
        } else {
            // Never consume a speculative pre-opened session blindly when a lazy restore may
            // still contain a saved SessionState in storage.
            null
        }
        val created = if (speculative != null) {
            configureSessionDelegates(tabId = tabId, existingSession = speculative)
        } else {
            configureSessionDelegates(
                tabId = tabId,
                isPrivate = plan.isPrivate,
                isDesktopMode = plan.isDesktopMode,
            )
        }
        val shouldParseSerializedAsync = restoreSavedState &&
            appScope != null &&
            !skipFallbackLoad &&
            !plan.serializedState.isNullOrBlank() &&
            plan.preloadedSessionState == null
        val loader = sessionStateLoader
        val shouldFetchSerializedLazily = restoreSavedState &&
            appScope != null &&
            !skipFallbackLoad &&
            !plan.isPrivate &&
            !plan.skipLazySessionStateFetch &&
            plan.serializedState.isNullOrBlank() &&
            plan.fallbackUrl.isNotBlank() &&
            loader != null
        val parsedState = if (shouldParseSerializedAsync || shouldFetchSerializedLazily) {
            null
        } else {
            plan.preloadedSessionState ?: plan.serializedState
                ?.takeIf(GeckoSessionStatePolicy::hasRestorableContent)
                ?.let { raw -> runCatching { GeckoSession.SessionState.fromString(raw) }.getOrNull() }
                ?.takeIf { !it.isEmpty() }
        }

        var sessionToCloseOnRace: GeckoSession? = null
        var emission: GeckoTabStateHolder.SnapshotEmission? = null
        val installed = synchronized(stateHolder.stateLock) {
            val record = stateHolder.stateStore.getTab(tabId)
            val holder = stateHolder.sessionHolders[tabId]
            if (record == null || holder == null) {
                sessionToCloseOnRace = created
                null
            } else if (holder.session != null) {
                sessionToCloseOnRace = created
                holder.session
            } else {
                holder.session = created
                holder.awaitingExternalOpen = false
                // A newly opened GeckoSession always starts with an initial about:blank load.
                // Keep it marked as an initial load until Gecko reports a real location/load so
                // restored tab metadata is not clobbered before restoreState/loadUri runs.
                holder.isInitialLoad = true
                stateHolder.lifecycleCoordinator.registerSession(
                    tabId = tabId,
                    isPrivate = record.isPrivate,
                    session = GeckoSessionAdapter(created, runtime),
                    lastKnownState = holder.lastKnownSessionState ?: record.serializedSessionState,
                )
                stateHolder.stateStore.updateTab(tabId) { it.copy(isEngineSessionLive = true) }
                emission = stateHolder.prepareSnapshotEmissionLocked()
                created
            }
        }
        sessionToCloseOnRace?.let { sessionCoordinator.closeSessionSafely(it) }
        if (installed !== created) return installed

        attachBuiltInExtensions(tabId, created)
        // Open the session before it becomes visible to an attached GeckoView. Restoring the
        // saved state can be deferred while parsing large history blobs, but the session itself
        // must already be open when the view attaches or it can remain blank until reattached.
        mainThreadDispatcher.run {
            if (!created.isOpen) {
                created.open(runtime.get())
            }
        }
        // Publish only after the session is open so Compose's first BrowserSurface attachment
        // can never hand GeckoView a closed session. New-tab commits defer this emission to
        // right after loadUri() dispatch so StateFlow/recomposition work cannot delay the
        // engine load request.
        if (publishSnapshotOnInstall) {
            emission?.let(stateHolder::publishSnapshotEmission)
        }
        val rawSerialized = plan.serializedState
        if (shouldParseSerializedAsync) {
            val serializedToParse = rawSerialized.orEmpty()
            appScope.launch(defaultDispatcher) {
                val restoredState = if (GeckoSessionStatePolicy.isBlankOnlyHistory(serializedToParse)) {
                    null
                } else {
                    runCatching { GeckoSession.SessionState.fromString(serializedToParse) }
                        .getOrNull()
                        ?.takeIf { !it.isEmpty() }
                }
                if (!isSessionStillInstalled(tabId, created)) {
                    sessionCoordinator.closeSessionSafely(created)
                    return@launch
                }
                openAndApplyRestoredState(
                    tabId = tabId,
                    session = created,
                    restoredState = restoredState,
                    fallbackUrl = plan.fallbackUrl,
                    rawSerializedState = rawSerialized,
                )
            }
        } else if (shouldFetchSerializedLazily) {
            appScope.launch(ioDispatcher) {
                val fetchedRaw = runCatching { loader(tabId) }.getOrNull()
                val usableFetchedRaw = fetchedRaw
                    ?.takeIf(GeckoSessionStatePolicy::hasRestorableContent)
                if (usableFetchedRaw != null) {
                    synchronized(stateHolder.stateLock) {
                        val currentHolder = stateHolder.sessionHolders[tabId]
                        if (currentHolder?.session === created) {
                            currentHolder.lastKnownSessionState = usableFetchedRaw
                        }
                    }
                }
                val restoredState = usableFetchedRaw
                    ?.let { raw -> runCatching { GeckoSession.SessionState.fromString(raw) }.getOrNull() }
                    ?.takeIf { !it.isEmpty() }
                if (!isSessionStillInstalled(tabId, created)) {
                    sessionCoordinator.closeSessionSafely(created)
                    return@launch
                }
                openAndApplyRestoredState(
                    tabId = tabId,
                    session = created,
                    restoredState = restoredState,
                    fallbackUrl = plan.fallbackUrl,
                    rawSerializedState = usableFetchedRaw,
                )
            }
        } else {
            openAndApplyRestoredState(
                tabId = tabId,
                session = created,
                restoredState = parsedState,
                fallbackUrl = plan.fallbackUrl,
                rawSerializedState = rawSerialized,
            )
        }
        onSessionBecameLive()
        return created
    }

    private val relaunchGenerationByTab = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicLong>()

    private fun nextRelaunchGeneration(tabId: String): Long = relaunchGenerationByTab.computeIfAbsent(tabId) { java.util.concurrent.atomic.AtomicLong(0L) }.incrementAndGet()

    private fun isCurrentRelaunchGeneration(tabId: String, generation: Long): Boolean = (relaunchGenerationByTab[tabId]?.get() ?: generation) == generation

    private fun openAndApplyRestoredState(
        tabId: String,
        session: GeckoSession,
        restoredState: GeckoSession.SessionState?,
        fallbackUrl: String,
        rawSerializedState: String? = null,
    ) {
        if (!isSessionStillInstalled(tabId, session)) {
            sessionCoordinator.closeSessionSafely(session)
            return
        }
        val record = synchronized(stateHolder.stateLock) {
            stateHolder.stateStore.getTab(tabId)
        }
        val isPrivate = record?.isPrivate == true
        val launchPlan = RelaunchLoadPlan.create(
            tabId = tabId,
            targetUrl = fallbackUrl,
            serializedSessionState = rawSerializedState,
            thumbnailPath = record?.thumbnailPath,
            isPrivate = isPrivate,
        )
        val generation = nextRelaunchGeneration(tabId)
        mainThreadDispatcher.run {
            Trace.beginSection("Oops:restore_apply")
            try {
                if (!isSessionStillInstalled(tabId, session)) {
                    return@run
                }
                if (!session.isOpen) {
                    session.open(runtime.get())
                }
                if (restoredState != null) {
                    session.restoreState(restoredState)
                }
                val shouldIssueImmediateLiveLoad = launchPlan?.shouldIssueImmediateLiveLoad == true ||
                    (
                        restoredState == null &&
                            fallbackUrl.isNotBlank() &&
                            SpeculativeIntent.isHttpOrHttpsUrl(fallbackUrl) &&
                            !isPrivate
                        )
                Trace.beginSection("Oops:restore_live_load")
                try {
                    if (fallbackUrl.isNotBlank() &&
                        (restoredState == null || shouldIssueImmediateLiveLoad) &&
                        isCurrentRelaunchGeneration(tabId, generation)
                    ) {
                        // Atomic relaunch: restore history when valid and immediately start exactly one
                        // full live load with LoadUrlFlags.NONE (never BYPASS_CACHE, never a 1.5s stall).
                        stateHolder.armLoadRequestFeedbackSuppression(tabId, fallbackUrl)
                        session.load(
                            GeckoSession.Loader()
                                .uri(fallbackUrl)
                                .flags(launchPlan?.loadFlags ?: RelaunchLoadPlan.LIVE_LOAD_FLAGS),
                        )
                    } else if (restoredState == null && fallbackUrl.isNotBlank()) {
                        stateHolder.armLoadRequestFeedbackSuppression(tabId, fallbackUrl)
                        session.loadUri(fallbackUrl)
                    }
                } finally {
                    Trace.endSection()
                }
            } finally {
                Trace.endSection()
            }
        }
    }

    fun openChildTabFromNewSession(parentTabId: String, initialUrl: String): GeckoSession {
        thumbnailHelper.capture(parentTabId)
        val (newTabId, parentIsPrivate) = synchronized(stateHolder.stateLock) {
            TabIdGenerator.next() to (stateHolder.stateStore.getTab(parentTabId)?.isPrivate == true)
        }
        val createdSession = configureSessionDelegates(newTabId, isPrivate = parentIsPrivate)
        val (selectedId, emission) = synchronized(stateHolder.stateLock) {
            val record = stateHolder.stateStore.openNewTab(
                url = initialUrl,
                parentTabId = parentTabId,
                select = true,
                isPrivate = parentIsPrivate,
                tabId = newTabId,
            )
            val holder = GeckoSessionHolder(
                awaitingExternalOpen = true,
                session = createdSession,
            )
            stateHolder.sessionHolders[record.id] = holder
            stateHolder.lifecycleCoordinator.registerSession(
                tabId = record.id,
                isPrivate = parentIsPrivate,
                session = GeckoSessionAdapter(createdSession, runtime),
            )
            stateHolder.stateStore.updateTab(record.id) { it.copy(isEngineSessionLive = true) }
            stateHolder.progressPublisher.onTabSelected(
                tabId = record.id,
                defaultHasPaintedFirstFrame = initialUrl.isBlank(),
            )
            stateHolder.stateStore.selectedTabId to stateHolder.prepareSnapshotEmissionLocked()
        }
        stateHolder.publishSnapshotEmission(emission)
        attachBuiltInExtensions(newTabId, createdSession)
        stateHolder.lifecycleCoordinator.onTabActivated(newTabId, parentTabId)
        sessionCoordinator.syncAttachedView(selectedId)
        onSessionBecameLive()
        return createdSession
    }

    private fun attachBuiltInExtensions(tabId: String, session: GeckoSession) {
        privacyCoordinator.attachAdBlockerActionDelegate(session)
        zoomExtensionBridge.attachZoomExtension(
            tabId = tabId,
            session = session,
            getCurrentZoom = {
                synchronized(stateHolder.stateLock) {
                    stateHolder.stateStore.getTab(tabId)?.sessionState?.zoomPercent ?: 100
                }
            },
        )
        sessionBridge.attachFaviconExtension(session) { iconUrl, pageOrigin ->
            val isValidScheme = iconUrl.startsWith("https://", ignoreCase = true) ||
                iconUrl.startsWith("http://", ignoreCase = true) ||
                iconUrl.startsWith("data:image/", ignoreCase = true)
            if (!isValidScheme) {
                recordFaviconSkippedIfNormal(tabId)
                return@attachFaviconExtension
            }
            val currentUrl = stateHolder.currentUrlForTab(tabId)
            val currentOrigin = runCatching {
                val uri = URI(currentUrl)
                if (!uri.scheme.isNullOrBlank() && !uri.authority.isNullOrBlank()) {
                    "${uri.scheme}://${uri.authority}"
                } else {
                    ""
                }
            }.getOrDefault("")
            val originMatches = pageOrigin.isNotBlank() &&
                (currentOrigin.isBlank() || pageOrigin.equals(currentOrigin, ignoreCase = true))
            if (originMatches) {
                stateHolder.updateTabRecord(tabId) { it.copy(faviconUrl = iconUrl) }
            } else if (pageOrigin.isNotBlank() && currentOrigin.isNotBlank()) {
                recordFaviconSkippedIfNormal(tabId)
            }
        }
    }

    private fun recordFaviconSkippedIfNormal(tabId: String) {
        if (!stateHolder.isTabPrivate(tabId)) {
            telemetryRecorder.recordUsage(TelemetryMetric.FaviconsSkipped)
        }
    }

    private fun handleSessionCrashed(crashedTabId: String) {
        val (deadSession, emission) = synchronized(stateHolder.stateLock) {
            val holder = stateHolder.sessionHolders[crashedTabId]
            val existing = holder?.session
            holder?.session = null
            holder?.awaitingExternalOpen = false
            stateHolder.stateStore.updateTab(crashedTabId) {
                it.copy(
                    isEngineSessionLive = false,
                    isCrashed = true,
                )
            }
            existing to stateHolder.prepareSnapshotEmissionLocked()
        }
        stateHolder.publishSnapshotEmission(emission)
        stateHolder.progressPublisher.setHasPaintedFirstFrame(crashedTabId, false) {
            stateHolder.selectedTabId() == crashedTabId
        }
        deadSession?.let { sessionCoordinator.detachViewIfShowing(it) }
        stateHolder.lifecycleCoordinator.onSessionCrashedOrKilled(crashedTabId)
        sessionCoordinator.syncAttachedView(stateHolder.selectedTabId())
        val shouldRecoverSelectedTab = stateHolder.isAppForeground &&
            stateHolder.selectedTabId() == crashedTabId &&
            stateHolder.currentUrlForTab(crashedTabId).isNotBlank()
        if (shouldRecoverSelectedTab) {
            mainThreadDispatcher.post {
                runCatching { controllerProvider().recoverCrashedTabIfNeeded(crashedTabId) }
            }
        }
    }

    private fun configureSessionDelegates(
        tabId: String,
        existingSession: GeckoSession? = null,
        isPrivate: Boolean = false,
        isDesktopMode: Boolean = false,
    ): GeckoSession {
        val controller = controllerProvider()
        return if (existingSession != null) {
            sessionBridge.attachDelegates(
                session = existingSession,
                tabId = tabId,
                controller = controller,
                historyEmitter = stateHolder.historyEmitter,
                trackingProtectionLevel = privacyCoordinator.currentTrackingProtectionLevel,
                sitePermissionSettings = privacyCoordinator.currentSitePermissionSettings,
                onSessionCrashed = ::handleSessionCrashed,
            )
        } else {
            sessionBridge.createSessionWithDelegates(
                tabId = tabId,
                controller = controller,
                historyEmitter = stateHolder.historyEmitter,
                isPrivate = isPrivate,
                isDesktopMode = isDesktopMode,
                trackingProtectionLevel = privacyCoordinator.currentTrackingProtectionLevel,
                sitePermissionSettings = privacyCoordinator.currentSitePermissionSettings,
                onSessionCrashed = ::handleSessionCrashed,
            )
        }
    }
}
