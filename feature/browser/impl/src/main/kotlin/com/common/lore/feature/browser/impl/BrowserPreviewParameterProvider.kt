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
package com.common.lore.feature.browser.impl

import android.view.View
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BrowserError
import com.common.lore.core.model.browser.BrowserErrorType
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.FindInPageState
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.SitePermissionType
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.model.browser.VisitedPageEvent
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.HttpsOnlyMode
import com.common.lore.core.model.data.SitePermissionSettings
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.ui.LorePreviewParameterData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

internal object PreviewBrowserController : BrowserController {
    override val activeNavigationState: StateFlow<ActiveTabNavigationState> =
        MutableStateFlow(ActiveTabNavigationState())

    override val activeProgressState: StateFlow<ActiveTabProgressState> =
        MutableStateFlow(ActiveTabProgressState())

    override val surfaceHost: BrowserSurfaceHost = object : BrowserSurfaceHost {
        override fun attachView(view: View, selectedTabId: String?) {
        }
    }

    override val tabsState: StateFlow<BrowserTabsSnapshot> =
        MutableStateFlow(BrowserTabsSnapshot())
    override val persistedSnapshot: Flow<List<PersistedTab>> = emptyFlow()
    override val visitedPages: Flow<VisitedPageEvent> = emptyFlow()
    override val interactionRequest: StateFlow<BrowserInteractionRequest?> =
        MutableStateFlow(null)
    override val externalUriEvents: Flow<BrowserExternalUriEvent> = emptyFlow()
    override val userMessages: Flow<String> = emptyFlow()

    override fun loadUrl(url: String) = Unit
    override fun reload() = Unit
    override fun stopLoading() = Unit
    override fun goBack() = Unit
    override fun goForward() = Unit
    override fun exitFullscreen() = Unit
    override fun setDesktopMode(enabled: Boolean) = Unit
    override suspend fun processBackPressed(): Boolean = false
    override fun openNewTab(
        url: String?,
        parentTabId: String?,
        select: Boolean,
        isPrivate: Boolean,
    ): String = "preview-tab"
    override fun openUrlInActiveOrNewTab(url: String) = Unit
    override fun selectTab(tabId: String) = Unit
    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean = false
    override fun closeTabs(tabIds: Set<String>): Int = 0
    override fun undoCloseTabs(): Boolean = false
    override fun purgeExpiredTabs(tabIds: Set<String>) = Unit
    override fun setTrackingProtectionLevel(level: TrackingProtectionLevel) = Unit
    override fun setHttpsOnlyMode(mode: HttpsOnlyMode) = Unit
    override fun setDohSettings(level: DohProtectionLevel, providerUri: String) = Unit
    override fun setGlobalPrivacyControlEnabled(enabled: Boolean) = Unit
    override fun setSitePermissionSettings(settings: SitePermissionSettings) = Unit
    override fun allowHttpsOnlyBypassAndReload() = Unit
    override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> = Result.success(Unit)
    override fun startFindInPage() = Unit
    override fun findInPage(query: String) = Unit
    override fun findNextInPage(forward: Boolean) = Unit
    override fun clearFindInPage() = Unit
    override fun trimMemory(level: Int) = Unit
    override fun flushActiveSessionState() = Unit
    override fun captureActiveThumbnail() = Unit
    override fun restorePersistedSnapshot(tabs: List<PersistedTab>) = Unit
    override fun currentPersistedSnapshot(): List<PersistedTab> = emptyList()
    override fun dismissScriptPrompt(requestId: String) = Unit
    override fun confirmScriptDialog(requestId: String, accepted: Boolean) = Unit
    override fun submitScriptPrompt(requestId: String, value: String?) = Unit
    override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = Unit
    override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = Unit
    override fun resolveSitePermission(requestId: String, allow: Boolean) = Unit
    override fun resolveDownload(requestId: String, confirmed: Boolean) = Unit
}

internal object BrowserPreviewData {
    private val sampleNormalTabs = listOf(
        TabSummary(
            id = "t1",
            url = "https://kotlinlang.org",
            title = "Kotlin",
            createdAtEpochMs = 1_700_000_000_000L,
            lastAccessedAtEpochMs = 1_700_000_000_000L,
        ),
        TabSummary(
            id = "t2",
            url = "https://developer.android.com/compose",
            title = "Jetpack Compose",
            createdAtEpochMs = 1_700_000_001_000L,
            lastAccessedAtEpochMs = 1_700_000_001_000L,
        ),
    )

    val emptyStartState = BrowserUiState.Active(
        session = ActiveTabNavigationState(),
        activeInteraction = null,
        hasOpenTabs = false,
        hasActivePage = false,
    )

    val loadingState = BrowserUiState.Active(
        session = ActiveTabNavigationState(
            url = "https://developer.android.com/compose",
            title = "Jetpack Compose",
            canGoBack = true,
            canGoForward = false,
            isSecure = true,
        ),
        activeInteraction = null,
        hasOpenTabs = true,
        hasActivePage = true,
        activeTabCount = 2,
        tabPreviews = sampleNormalTabs,
    )

    val loadedState = BrowserUiState.Active(
        session = ActiveTabNavigationState(
            url = "https://example.org",
            title = "Example Domain",
            canGoBack = true,
            canGoForward = true,
            isSecure = true,
        ),
        activeInteraction = null,
        hasOpenTabs = true,
        hasActivePage = true,
        activeTabCount = 2,
        tabPreviews = sampleNormalTabs,
    )

    val privateLoadedState = BrowserUiState.Active(
        session = ActiveTabNavigationState(
            url = "https://duckduckgo.com",
            title = "DuckDuckGo",
            canGoBack = false,
            canGoForward = false,
            isSecure = true,
            isPrivate = true,
            findInPage = FindInPageState(
                isActive = true,
                query = "privacy",
                currentMatch = 1,
                totalMatches = 4,
            ),
        ),
        activeInteraction = null,
        hasOpenTabs = true,
        hasActivePage = true,
        activeTabCount = 1,
        tabPreviews = listOf(
            TabSummary(
                id = "p1",
                url = "https://duckduckgo.com",
                title = "DuckDuckGo",
                createdAtEpochMs = 1_700_000_000_000L,
                lastAccessedAtEpochMs = 1_700_000_000_000L,
                isPrivate = true,
            ),
        ),
    )

    val searchSheetOpenState = BrowserUiState.Active(
        session = ActiveTabNavigationState(
            url = "https://example.org",
            title = "Example Domain",
            isSecure = true,
        ),
        hasOpenTabs = true,
        hasActivePage = true,
        activeTabCount = 2,
        tabPreviews = sampleNormalTabs,
        searchSheet = SearchSheetState(
            target = SearchSheetTarget.NEW_TAB,
            query = "",
            isPrivate = false,
            canTogglePrivate = true,
            pinnedSites = LorePreviewParameterData.sampleBookmarks,
            historyItems = LorePreviewParameterData.sampleHistoryEntries,
            searchEngineName = "Google",
        ),
    )

    val pageOptionsOpenState = BrowserUiState.Active(
        session = ActiveTabNavigationState(
            url = "https://developer.android.com/compose",
            title = "Jetpack Compose",
            canGoBack = true,
            canGoForward = false,
            isSecure = true,
            isDesktopMode = true,
        ),
        hasOpenTabs = true,
        hasActivePage = true,
        isCurrentPageBookmarked = true,
        activeTabCount = 2,
        tabPreviews = sampleNormalTabs,
        isPageOptionsOpen = true,
    )

    val sampleError = BrowserError(
        failingUrl = "https://example.org",
        type = BrowserErrorType.OFFLINE,
        detail = "The device appears to be offline.",
    )

    val errorState = BrowserUiState.Active(
        session = ActiveTabNavigationState(
            url = "https://example.org",
            canGoBack = true,
            error = sampleError,
        ),
        activeInteraction = null,
        hasOpenTabs = true,
        hasActivePage = true,
        activeTabCount = 1,
    )

    val interactionRequests: List<BrowserInteractionRequest> = listOf(
        BrowserInteractionRequest.ScriptAlert(
            requestId = "preview-alert",
            title = "example.org says",
            message = "Changes saved successfully.",
        ),
        BrowserInteractionRequest.ScriptConfirm(
            requestId = "preview-confirm",
            title = "Confirm action",
            message = "Leave this page and discard unsaved edits?",
        ),
        BrowserInteractionRequest.ScriptPrompt(
            requestId = "preview-prompt",
            title = "Enter nickname",
            message = "Choose a display name for this session:",
            defaultValue = "Reader",
        ),
        BrowserInteractionRequest.SitePermission(
            requestId = "preview-permission",
            origin = "https://maps.example.org",
            permissions = setOf(SitePermissionType.LOCATION),
        ),
        BrowserInteractionRequest.DownloadConfirmation(
            requestId = "preview-download",
            fileName = "architecture-guide.pdf",
            url = "https://example.org/files/architecture-guide.pdf",
            mimeType = "application/pdf",
            contentLengthBytes = 2_450_000L,
        ),
    )
}

internal class BrowserUiStatePreviewParameterProvider : PreviewParameterProvider<BrowserUiState> {
    override val values: Sequence<BrowserUiState> = sequenceOf(
        BrowserPreviewData.emptyStartState,
        BrowserPreviewData.loadingState,
        BrowserPreviewData.loadedState,
        BrowserPreviewData.privateLoadedState,
        BrowserPreviewData.searchSheetOpenState,
        BrowserPreviewData.pageOptionsOpenState,
        BrowserPreviewData.errorState,
    )
}

internal class BrowserInteractionPreviewParameterProvider : PreviewParameterProvider<BrowserInteractionRequest> {
    override val values: Sequence<BrowserInteractionRequest> =
        BrowserPreviewData.interactionRequests.asSequence()
}
