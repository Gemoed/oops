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
package com.common.oops.feature.browser.impl

import android.view.View
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.oops.core.browser.BrowserSurfaceHost
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.model.browser.BrowserError
import com.common.oops.core.model.browser.BrowserErrorType
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.model.browser.FindInPageState
import com.common.oops.core.model.browser.SitePermissionType
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.ui.OopsPreviewParameterData

internal object PreviewBrowserSurfaceHost : BrowserSurfaceHost {
    override fun attachView(view: View, selectedTabId: String?) = Unit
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
            pinnedSites = OopsPreviewParameterData.sampleBookmarks,
            historyItems = OopsPreviewParameterData.sampleHistoryEntries,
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
