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

import com.common.oops.core.browser.internal.engine.GeckoSessionBridge
import com.common.oops.core.browser.internal.engine.GeckoSessionFactory
import com.common.oops.core.browser.internal.engine.GeckoTabSessionCoordinator
import com.common.oops.core.browser.internal.engine.MainThreadDispatcher
import com.common.oops.core.browser.internal.extensions.GeckoZoomExtensionBridge
import com.common.oops.core.browser.internal.state.GeckoSessionHolder
import com.common.oops.core.model.browser.BrowserError
import com.common.oops.core.model.browser.BrowserErrorType
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.GeckoSession
import kotlin.coroutines.resume

/**
 * Coordinates active-tab URL loading, reload/crash recovery, history traversal, desktop mode,
 * zoom, progress state transitions, and cross-origin cleanup.
 */
internal class GeckoNavigationCoordinator(
    private val stateHolder: GeckoTabStateHolder,
    private val sessionFactory: GeckoSessionFactory,
    private val sessionBridge: GeckoSessionBridge,
    private val sessionCoordinator: GeckoTabSessionCoordinator,
    private val zoomExtensionBridge: GeckoZoomExtensionBridge,
    private val privacyCoordinator: GeckoPrivacyPolicyCoordinator,
    private val mainThreadDispatcher: MainThreadDispatcher,
) {
    fun loadUrl(url: String) {
        if (url.isBlank()) return
        val targetId = synchronized(stateHolder.stateLock) {
            val isNewTab = stateHolder.stateStore.selectedTabId == null
            val id = stateHolder.stateStore.selectedTabId
                ?: stateHolder.stateStore.openNewTab(url = url, select = true).id
            val holder = stateHolder.sessionHolders.getOrPut(id) { GeckoSessionHolder() }
            holder.isInitialLoad = false
            val tabRecord = stateHolder.stateStore.getTab(id)
            val hadError = tabRecord?.sessionState?.error != null
            val wasCrashed = tabRecord?.isCrashed == true
            if (hadError || wasCrashed) {
                stateHolder.stateStore.updateTab(id) { record ->
                    record.copy(
                        isCrashed = false,
                        sessionState = record.sessionState.copy(error = null),
                    )
                }
            }
            if (wasCrashed) {
                stateHolder.lifecycleCoordinator.clearCrashState(id)
            }
            if (isNewTab) {
                stateHolder.progressPublisher.onTabSelected(id, defaultHasPaintedFirstFrame = false)
            }
            if (isNewTab || hadError || wasCrashed) {
                stateHolder.emitSnapshotsLocked()
            }
            id
        }
        val session = sessionFactory.acquireOrCreateSession(targetId, skipFallbackLoad = true) ?: return
        mainThreadDispatcher.run { session.loadUri(url) }
    }

    fun reload() {
        val (targetId, failingUrl, wasCrashed) = synchronized(stateHolder.stateLock) {
            val id = stateHolder.stateStore.selectedTabId ?: return
            val tabRecord = stateHolder.stateStore.getTab(id)
            val errUrl = tabRecord?.sessionState?.error?.failingUrl
            val crashed = tabRecord?.isCrashed == true
            if ((errUrl.isNullOrBlank() && tabRecord?.sessionState?.error != null) || crashed) {
                stateHolder.stateStore.updateTab(id) {
                    it.copy(
                        isCrashed = false,
                        sessionState = it.sessionState.copy(error = null),
                    )
                }
                stateHolder.emitSnapshotsLocked()
            }
            if (crashed) {
                stateHolder.lifecycleCoordinator.clearCrashState(id)
            }
            Triple(id, errUrl, crashed)
        }
        if (!failingUrl.isNullOrBlank()) {
            loadUrl(failingUrl)
            return
        }
        val session = sessionFactory.acquireOrCreateSession(targetId) ?: return
        if (wasCrashed) {
            sessionCoordinator.syncAttachedView(targetId)
            return
        }
        mainThreadDispatcher.run { session.reload() }
    }

    fun stopLoading() {
        val session = stateHolder.activeLiveSession() ?: return
        mainThreadDispatcher.run { session.stop() }
    }

    fun goBack() {
        val session = stateHolder.activeLiveSession() ?: return
        mainThreadDispatcher.run { session.goBack() }
    }

    fun goForward() {
        val session = stateHolder.activeLiveSession() ?: return
        mainThreadDispatcher.run { session.goForward() }
    }

    fun exitFullscreen() {
        val session = stateHolder.activeLiveSession() ?: return
        mainThreadDispatcher.run { session.exitFullScreen() }
    }

    fun setDesktopMode(enabled: Boolean) {
        val (targetId, failingUrl) = synchronized(stateHolder.stateLock) {
            val id = stateHolder.stateStore.selectedTabId ?: return
            val previousErrorUrl = stateHolder.stateStore.getTab(id)?.sessionState?.error?.failingUrl
            stateHolder.stateStore.updateTab(id) { record ->
                record.copy(
                    sessionState = record.sessionState.copy(
                        isDesktopMode = enabled,
                        error = null,
                    ),
                )
            }
            stateHolder.emitSnapshotsLocked()
            id to previousErrorUrl
        }
        val session = sessionFactory.acquireOrCreateSession(
            tabId = targetId,
            skipFallbackLoad = !failingUrl.isNullOrBlank(),
        ) ?: return
        mainThreadDispatcher.run {
            sessionBridge.applyDesktopModeSettings(session, enabled)
            if (!failingUrl.isNullOrBlank()) {
                session.loadUri(failingUrl)
            } else {
                session.reload()
            }
        }
    }

    fun setZoomPercent(zoomPercent: Int) {
        val clamped = zoomPercent.coerceIn(30, 300)
        val tabId = synchronized(stateHolder.stateLock) {
            val targetId = stateHolder.stateStore.selectedTabId ?: return
            stateHolder.stateStore.updateTab(targetId) { record ->
                record.copy(sessionState = record.sessionState.copy(zoomPercent = clamped))
            }
            stateHolder.emitSnapshotsLocked()
            targetId
        }
        zoomExtensionBridge.setZoomPercent(tabId, clamped)
    }

    fun updateViewportSafeInsets(topCssPx: Int, bottomCssPx: Int) {
        val tabId = synchronized(stateHolder.stateLock) {
            stateHolder.stateStore.selectedTabId
        }
        sessionBridge.updateViewportSafeInsets(tabId, topCssPx, bottomCssPx)
    }

    suspend fun processBackPressed(): Boolean {
        val session = stateHolder.activeLiveSession() ?: return false
        return suspendCancellableCoroutine { continuation ->
            session.processBackPressed().accept(
                { handled -> if (continuation.isActive) continuation.resume(handled == true) },
                { if (continuation.isActive) continuation.resume(false) },
            )
        }
    }

    fun onCrossOriginNavigation(tabId: String, newOrigin: String) {
        stateHolder.interactionQueue.cancelForNavigation(tabId, newOrigin)
        stateHolder.sessionPermissionStore.clearTemporaryPermissions(isPrivate = stateHolder.isTabPrivate(tabId))
    }

    fun onLocationSecurityUpdated(
        tabId: String,
        url: String,
        perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
    ) {
        privacyCoordinator.onLocationUpdated(tabId, url)
        val isPrivate = stateHolder.isTabPrivate(tabId)
        stateHolder.siteSecurityController.onLocationChange(tabId, url, perms, isPrivate)
    }

    fun onSecurityChanged(
        tabId: String,
        securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
    ) {
        val (url, isPrivate) = synchronized(stateHolder.stateLock) {
            val tab = stateHolder.stateStore.getTab(tabId)
            (tab?.sessionState?.currentUrl.orEmpty()) to (tab?.isPrivate ?: false)
        }
        stateHolder.siteSecurityController.onSecurityChange(tabId, url, isPrivate, securityInfo)
    }

    fun onPageStarted(tabId: String, progressStart: Int) {
        stateHolder.progressPublisher.onPageStart(tabId, progressStart) {
            synchronized(stateHolder.stateLock) { stateHolder.stateStore.selectedTabId == tabId }
        }
        val hadError = synchronized(stateHolder.stateLock) {
            stateHolder.stateStore.getTab(tabId)?.sessionState?.error != null
        }
        if (hadError) {
            stateHolder.updateTabSessionState(tabId) { it.copy(error = null) }
        }
    }

    fun onProgressChanged(tabId: String, progress: Int) {
        stateHolder.progressPublisher.onProgressChange(tabId, progress) {
            synchronized(stateHolder.stateLock) { stateHolder.stateStore.selectedTabId == tabId }
        }
    }

    fun onPageStopped(
        tabId: String,
        success: Boolean,
        hasRealPage: Boolean,
        progressStop: Int,
    ) {
        stateHolder.progressPublisher.onPageStop(
            tabId = tabId,
            success = success,
            hasRealPage = hasRealPage,
            progressStop = progressStop,
        ) {
            synchronized(stateHolder.stateLock) { stateHolder.stateStore.selectedTabId == tabId }
        }
    }

    fun onLoadError(
        tabId: String,
        uri: String?,
        errorType: BrowserErrorType,
        detail: String,
    ) {
        stateHolder.progressPublisher.onLoadError(tabId) {
            synchronized(stateHolder.stateLock) { stateHolder.stateStore.selectedTabId == tabId }
        }
        stateHolder.updateTabSessionState(tabId) { state ->
            val failingUrl = uri ?: state.currentUrl
            state.copy(
                error = BrowserError(
                    failingUrl = failingUrl,
                    type = errorType,
                    detail = detail,
                ),
            )
        }
    }

    fun markFirstFramePainted(tabId: String) {
        stateHolder.progressPublisher.onFirstFramePainted(tabId) {
            synchronized(stateHolder.stateLock) { stateHolder.stateStore.selectedTabId == tabId }
        }
    }

    fun updateSerializedSessionState(tabId: String, serializedState: String) {
        stateHolder.lifecycleCoordinator.updateLastKnownState(tabId, serializedState)
        synchronized(stateHolder.stateLock) {
            stateHolder.sessionHolders[tabId]?.lastKnownSessionState = serializedState
            if (stateHolder.stateStore.updateTab(tabId) { record ->
                    record.copy(serializedSessionState = serializedState)
                }
            ) {
                stateHolder.persistedSnapshotFlow.tryEmit(stateHolder.buildPersistedSnapshotLocked())
            }
        }
    }
}
