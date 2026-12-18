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
package com.common.oops.feature.browser.impl.components

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.model.browser.BookmarkItem
import com.common.oops.core.model.browser.HistoryEntry
import com.common.oops.core.model.data.BangShortcut
import com.common.oops.feature.browser.impl.BrowserUiState
import com.common.oops.feature.browser.impl.SearchSheetState
import com.common.oops.feature.browser.impl.SearchSheetTarget
import com.common.oops.feature.browser.impl.components.security.SiteSettingsUiState
import kotlinx.coroutines.flow.StateFlow

internal data class PageOptionsSnapshot(
    val session: ActiveTabNavigationState,
    val hasActivePage: Boolean,
    val isCurrentPageBookmarked: Boolean,
    val editSheetState: SearchSheetState?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchCommitOverlayLayer(
    activeState: BrowserUiState.Active,
    progressStateFlow: StateFlow<ActiveTabProgressState>,
    commitCoordinator: SearchCommitTransitionCoordinator,
    onDismissSearchSheet: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    onToggleSearchPrivateMode: () -> Unit,
    onSubmitSearchInput: (String) -> Unit,
    onOpenHistoryItemFromSheet: (HistoryEntry) -> Unit,
    onDeleteHistoryItemFromSheet: (HistoryEntry) -> Unit,
    onOpenBookmarkFromSheet: (BookmarkItem) -> Unit,
    onSelectSearchSuggestion: (String) -> Unit,
    onDeleteRecentSearch: (String) -> Unit,
    onOpenClipboardLink: (String) -> Unit,
    onSelectBangSuggestion: (BangShortcut) -> Unit = {},
    onClearActiveBang: () -> Unit = {},
    onDismissPageOptions: () -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onEditCurrentUrl: () -> Unit,
    onCopyLink: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onFindInPage: () -> Unit,
    onShareLink: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    isSiteSettingsOpen: Boolean = false,
    siteSettingsState: SiteSettingsUiState? = null,
    onOpenSiteSettings: () -> Unit = {},
    onCloseSiteSettings: () -> Unit = {},
    onToggleTrackingProtection: (exempt: Boolean) -> Unit = {},
    onToggleCookieBannerException: (exempt: Boolean) -> Unit = {},
    onToggleBlockAds: (enabled: Boolean) -> Unit = {},
    onToggleForceDarkTheme: (enabled: Boolean) -> Unit = {},
    onClearSiteData: () -> Unit = {},
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onResetZoom: () -> Unit,
    onCommitTransitionStarted: () -> Unit = {},
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
) {
    val searchExitState = rememberCommittedSheetExitState<SearchSheetState>()
    val pageOptionsExitState = rememberCommittedSheetExitState<PageOptionsSnapshot>()

    val currentSearchSheet = activeState.searchSheet?.takeUnless { activeState.isPageOptionsOpen }
    val displayedSearchSheet = searchExitState.resolveDisplayed(currentSearchSheet)

    val currentPageOptions = if (activeState.hasOpenTabs && activeState.isPageOptionsOpen) {
        PageOptionsSnapshot(
            session = activeState.session,
            hasActivePage = activeState.hasActivePage,
            isCurrentPageBookmarked = activeState.isCurrentPageBookmarked,
            editSheetState = activeState.searchSheet,
        )
    } else {
        null
    }
    val displayedPageOptions = pageOptionsExitState.resolveDisplayed(currentPageOptions)

    displayedSearchSheet?.let { sheetState ->
        NewTabSearchBottomSheet(
            state = sheetState,
            onDismiss = {
                searchExitState.markInternalDismiss()
                onDismissSearchSheet()
            },
            onQueryChanged = onSearchQueryChanged,
            onClearQuery = onClearSearchQuery,
            onTogglePrivateMode = onToggleSearchPrivateMode,
            onSubmit = onSubmitSearchInput,
            onHistoryItemClick = onOpenHistoryItemFromSheet,
            onDeleteHistoryItem = onDeleteHistoryItemFromSheet,
            onBookmarkClick = onOpenBookmarkFromSheet,
            onSelectSearchSuggestion = onSelectSearchSuggestion,
            onDeleteRecentSearch = onDeleteRecentSearch,
            onOpenClipboardLink = onOpenClipboardLink,
            onSelectBangSuggestion = onSelectBangSuggestion,
            onClearActiveBang = onClearActiveBang,
            scrimColor = scrimColor,
            exitMode = searchExitState.exitMode,
            onExitAnimationFinished = {
                searchExitState.finishCommitExit()
                commitCoordinator.markSheetExitCompleted()
            },
            onCommitNavigation = {
                onCommitTransitionStarted()
                commitCoordinator.beginCommit(
                    isNewTabCommit = sheetState.target == SearchSheetTarget.NEW_TAB,
                    currentSelectedTabId = activeState.selectedTabId,
                    currentPaintSequence = progressStateFlow.value.pagePaintSequence,
                    isPrivate = sheetState.isPrivate,
                )
                searchExitState.triggerCommitExit(sheetState)
            },
        )
    }

    displayedPageOptions?.let { snapshot ->
        PageOptionsBottomSheet(
            session = snapshot.session,
            progressStateFlow = progressStateFlow,
            hasActivePage = snapshot.hasActivePage,
            isCurrentPageBookmarked = snapshot.isCurrentPageBookmarked,
            onDismiss = {
                pageOptionsExitState.markInternalDismiss()
                onDismissPageOptions()
            },
            onGoBack = onGoBack,
            onGoForward = onGoForward,
            onEditCurrentUrl = onEditCurrentUrl,
            onCopyLink = onCopyLink,
            onReloadOrStop = onReloadOrStop,
            onToggleBookmark = onToggleBookmark,
            onFindInPage = onFindInPage,
            onShareLink = onShareLink,
            onToggleDesktopMode = onToggleDesktopMode,
            onNewPrivateTab = onNewPrivateTab,
            onOpenHistory = onOpenHistory,
            onOpenBookmarks = onOpenBookmarks,
            onOpenDownloads = onOpenDownloads,
            onOpenSettings = onOpenSettings,
            isSiteSettingsOpen = isSiteSettingsOpen,
            siteSettingsState = siteSettingsState,
            onOpenSiteSettings = onOpenSiteSettings,
            onCloseSiteSettings = onCloseSiteSettings,
            onToggleTrackingProtection = onToggleTrackingProtection,
            onToggleCookieBannerException = onToggleCookieBannerException,
            onToggleBlockAds = onToggleBlockAds,
            onToggleForceDarkTheme = onToggleForceDarkTheme,
            onClearSiteData = onClearSiteData,
            onZoomIn = onZoomIn,
            onZoomOut = onZoomOut,
            onResetZoom = onResetZoom,
            editSheetState = snapshot.editSheetState,
            onQueryChanged = onSearchQueryChanged,
            onClearQuery = onClearSearchQuery,
            onSubmitUrlOrSearch = onSubmitSearchInput,
            onHistoryItemClick = onOpenHistoryItemFromSheet,
            onDeleteHistoryItem = onDeleteHistoryItemFromSheet,
            onBookmarkClick = onOpenBookmarkFromSheet,
            onSelectSearchSuggestion = onSelectSearchSuggestion,
            onDeleteRecentSearch = onDeleteRecentSearch,
            onOpenClipboardLink = onOpenClipboardLink,
            onSelectBangSuggestion = onSelectBangSuggestion,
            onClearActiveBang = onClearActiveBang,
            onTogglePrivateMode = onToggleSearchPrivateMode,
            exitMode = pageOptionsExitState.exitMode,
            onExitAnimationFinished = {
                pageOptionsExitState.finishCommitExit()
                commitCoordinator.markSheetExitCompleted()
            },
            onCommitNavigation = {
                onCommitTransitionStarted()
                commitCoordinator.beginCommit(
                    isNewTabCommit = false,
                    currentSelectedTabId = activeState.selectedTabId,
                    currentPaintSequence = progressStateFlow.value.pagePaintSequence,
                    isPrivate = snapshot.session.isPrivate,
                )
                pageOptionsExitState.triggerCommitExit(snapshot)
            },
        )
    }
}
