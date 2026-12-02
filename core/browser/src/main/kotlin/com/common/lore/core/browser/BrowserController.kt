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
package com.common.lore.core.browser

import android.content.Context
import android.view.View
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BrowserDownloadEvent
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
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
import com.common.lore.core.model.data.HttpsOnlyMode
import com.common.lore.core.model.data.SitePermissionSettings
import com.common.lore.core.model.data.TrackingProtectionLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

interface BrowserSurfaceHost {
    fun createView(context: Context): View = View(context)

    fun applyFirstPaintCover(view: View, colorArgb: Int) = Unit

    fun attachView(view: View, selectedTabId: String?)

    fun releaseView(view: View) = Unit

    fun setCornerRadiusPx(view: View, radiusPx: Float) = Unit

    fun setBackdropSamplingEnabled(view: View, enabled: Boolean) = Unit

    fun setDynamicToolbarMaxHeightPx(view: View, heightPx: Int) = Unit

    fun setVerticalClippingPx(view: View, clippingPx: Int) = Unit
}

/**
 * Public engine-agnostic contract for controlling multi-tab browser sessions, memory trimming,
 * privacy/tracking policy, find-in-page, and opaque session snapshot persistence.
 */
interface BrowserController {
    val tabsState: StateFlow<BrowserTabsSnapshot>
    val activeProgressState: StateFlow<ActiveTabProgressState>
    val activeNavigationState: StateFlow<ActiveTabNavigationState>
    val activeSiteSecurityState: StateFlow<SiteSecurityInfo?>
        get() = EmptySiteSecurityStateFlow
    val activeTranslationState: StateFlow<TabTranslationState>
        get() = EmptyTranslationStateFlow
    val contextMenuRequest: StateFlow<ContextMenuTarget?>
        get() = EmptyContextMenuFlow

    val surfaceHost: BrowserSurfaceHost

    val persistedSnapshot: Flow<List<PersistedTab>>
    val visitedPages: Flow<VisitedPageEvent>
    val interactionRequest: StateFlow<BrowserInteractionRequest?>
    val externalUriEvents: Flow<BrowserExternalUriEvent>
    val userMessages: Flow<String>
    val downloadEvents: Flow<BrowserDownloadEvent>
        get() = emptyFlow()
    val privateSessionEndedEvents: Flow<Unit>
        get() = emptyFlow()

    // Navigation & active-tab controls (Phase 1 preserved)
    fun loadUrl(url: String)
    fun reload()
    fun stopLoading()
    fun goBack()
    fun goForward()
    fun exitFullscreen()
    fun setDesktopMode(enabled: Boolean)
    fun setZoomPercent(zoomPercent: Int) = Unit

    /**
     * Asks the underlying engine session whether the webpage consumes back navigation.
     */
    suspend fun processBackPressed(): Boolean

    // Multi-tab lifecycle (Phase 2 + Phase 3 private tabs)
    fun openNewTab(
        url: String? = null,
        parentTabId: String? = null,
        select: Boolean = true,
        isPrivate: Boolean = false,
    ): String

    /**
     * Opens [url] in the currently active tab (preserving Private mode), or creates a new normal
     * tab when no active tab is selected.
     */
    fun openUrlInActiveOrNewTab(url: String)

    fun selectTab(tabId: String)
    fun closeTab(tabId: String, selectParentIfExists: Boolean = true): Boolean
    fun closeTabs(tabIds: Set<String>): Int
    fun undoCloseTabs(): Boolean
    fun purgeExpiredTabs(tabIds: Set<String>)

    // Tracking protection & data clearing (Phase 3)
    fun setTrackingProtectionLevel(level: TrackingProtectionLevel)
    fun setHttpsOnlyMode(mode: HttpsOnlyMode)
    fun setDohSettings(level: DohProtectionLevel, providerUri: String)
    fun setGlobalPrivacyControlEnabled(enabled: Boolean)
    fun setSitePermissionSettings(settings: SitePermissionSettings)
    fun setCookieBannerMode(normalMode: CookieBannerMode, privateMode: CookieBannerMode) = Unit
    fun allowHttpsOnlyBypassAndReload()
    suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit>

    // Site security & per-site overrides
    suspend fun getSitePermissions(origin: String, isPrivate: Boolean): List<SitePermissionEntry> = emptyList()
    suspend fun setSitePermission(
        origin: String,
        scope: SitePermissionScope,
        decision: SitePermissionState,
        isPrivate: Boolean,
    ) = Unit
    suspend fun setTrackingProtectionException(origin: String, exempt: Boolean, isPrivate: Boolean) = Unit
    suspend fun setCookieBannerException(domain: String, exempt: Boolean, isPrivate: Boolean) = Unit
    suspend fun clearSiteData(domain: String): Result<Unit> = Result.success(Unit)

    // Find in page (Phase 3)
    fun startFindInPage()
    fun findInPage(query: String)
    fun findNextInPage(forward: Boolean)
    fun clearFindInPage()

    // Memory & lifecycle hooks (Phase 2)
    fun warmUp() = Unit
    fun prepareSpeculativeSession(isPrivate: Boolean = false) = Unit
    fun clearSpeculativeSession() = Unit
    fun trimMemory(level: Int)
    fun flushActiveSessionState()
    fun captureActiveThumbnail()

    /**
     * Captures the active tab's live pixels into [TabPreviewBitmapCache] before navigating into
     * the tab switcher, waiting at most [timeoutMs] so the shrink transition starts with a live frame.
     */
    suspend fun captureActiveThumbnailBeforeTransition(timeoutMs: Long = 55L) {
        captureActiveThumbnail()
    }

    // Persistence hydration (Phase 2)
    fun restorePersistedSnapshot(tabs: List<PersistedTab>)
    fun currentPersistedSnapshot(): List<PersistedTab>

    // Interaction resolution methods (Phase 1 preserved)
    fun dismissScriptPrompt(requestId: String)
    fun confirmScriptDialog(requestId: String, accepted: Boolean)
    fun submitScriptPrompt(requestId: String, value: String?)
    fun resolveFileUpload(requestId: String, uriStrings: List<String>)
    fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>)
    fun resolveSitePermission(requestId: String, allow: Boolean)
    fun resolveDownload(requestId: String, confirmed: Boolean)

    // Context menu & direct URL download initiation
    fun dismissContextMenu() = Unit
    fun startDownloadFromUrl(url: String, fileName: String? = null, isPrivate: Boolean) = Unit

    // On-device page translations
    fun setTranslationOfferPopupEnabled(enabled: Boolean) = Unit
    fun translateActivePage(fromLanguage: String, toLanguage: String) = Unit
    fun restoreActivePageOriginal() = Unit
    fun setNeverTranslateActiveSite(neverTranslate: Boolean) = Unit

    private companion object {
        val EmptySiteSecurityStateFlow = MutableStateFlow<SiteSecurityInfo?>(null)
        val EmptyTranslationStateFlow = MutableStateFlow(TabTranslationState())
        val EmptyContextMenuFlow = MutableStateFlow<ContextMenuTarget?>(null)
    }
}
