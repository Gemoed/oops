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
package com.common.lore.feature.browser.impl.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.common.lore.core.common.url.LoreUrlUtils
import com.common.lore.core.domain.extensions.PageOptionsExtensionsState
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.browser.SiteSecurityInfo
import com.common.lore.core.model.data.BangShortcut
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.feature.browser.impl.BrowserUiState
import com.common.lore.feature.browser.impl.SearchSheetState
import com.common.lore.feature.browser.impl.SearchSheetTarget
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal data class PageOptionsSnapshot(
    val session: ActiveTabNavigationState,
    val hasActivePage: Boolean,
    val isCurrentPageBookmarked: Boolean,
    val editSheetState: SearchSheetState?,
    val originDisplayHost: String,
    val originFaviconUrl: String?,
    val originSearchEngineId: SearchEngineId?,
    val originIsSearchQuery: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchCommitOverlayLayer(
    activeState: BrowserUiState.Active,
    progressStateFlow: StateFlow<ActiveTabProgressState>,
    commitCoordinator: SearchCommitTransitionCoordinator,
    startExpanded: Boolean,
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
    siteSecurityInfo: SiteSecurityInfo? = null,
    onOpenSiteSecurity: () -> Unit = {},
    onOpenTranslatePage: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onResetZoom: () -> Unit,
    isTwoButtonMode: Boolean = !activeState.hasOpenTabs,
    onVoiceSearchClick: (() -> Unit)? = null,
    onCommitTransitionStarted: () -> Unit = {},
    onSheetMorphStateChanged: (FloatingSheetAnchorOrigin?, Float) -> Unit = { _, _ -> },
    scrimColor: Color = LoreFloatingSheetScrimColor,
    extensionsStateFlow: StateFlow<PageOptionsExtensionsState> = MutableStateFlow(PageOptionsExtensionsState()),
    onEnsureExtensionCatalogLoaded: () -> Unit = {},
    onTriggerExtensionAction: (extensionId: String, isPageAction: Boolean) -> Unit = { _, _ -> },
    onOpenInstalledExtension: (String) -> Unit = {},
    onOpenExtensionDetails: (String) -> Unit = {},
    onQuickInstallExtension: (Extension) -> Unit = {},
    onOpenManageExtensions: () -> Unit = {},
    onOpenDiscoverExtensions: (String) -> Unit = {},
) {
    val searchExitState = rememberCommittedSheetExitState<SearchSheetState>()
    val pageOptionsExitState = rememberCommittedSheetExitState<PageOptionsSnapshot>()

    val currentSearchSheet = activeState.searchSheet?.takeUnless { activeState.isPageOptionsOpen }
    var searchOpeningOrigin by remember { mutableStateOf(FloatingSheetAnchorOrigin.SearchPill) }
    var searchOriginDisplayHost by remember { mutableStateOf("") }
    var searchOriginFaviconUrl by remember { mutableStateOf<String?>(null) }
    var searchOriginSearchEngineId by remember { mutableStateOf<SearchEngineId?>(null) }
    var searchOriginIsSearchQuery by remember { mutableStateOf(false) }
    var wasSearchSheetOpen by remember { mutableStateOf(false) }
    val isSearchSheetActive = currentSearchSheet != null
    if (isSearchSheetActive && !wasSearchSheetOpen) {
        searchOpeningOrigin = if (isTwoButtonMode) {
            FloatingSheetAnchorOrigin.CenterWidePlusButton
        } else {
            FloatingSheetAnchorOrigin.SearchPill
        }
        val hasUrl = activeState.hasOpenTabs && activeState.session.url.isNotBlank()
        searchOriginDisplayHost = when {
            !hasUrl -> ""
            activeState.addressBarDisplayText.isNotBlank() -> activeState.addressBarDisplayText
            else -> LoreUrlUtils.extractDisplayHost(activeState.session.url)
        }
        searchOriginFaviconUrl = when {
            !hasUrl -> null
            !activeState.addressBarFaviconUrl.isNullOrBlank() -> activeState.addressBarFaviconUrl
            else -> LoreUrlUtils.deriveDefaultFaviconUrl(activeState.session.url)
        }
        searchOriginSearchEngineId = if (hasUrl) activeState.addressBarSearchEngineId else null
        searchOriginIsSearchQuery = hasUrl && activeState.isAddressBarSearchQuery
    }
    wasSearchSheetOpen = isSearchSheetActive

    val displayedSearchSheet = searchExitState.resolveDisplayed(currentSearchSheet)

    val currentPageOptions = if (activeState.hasOpenTabs && activeState.isPageOptionsOpen) {
        val hasUrl = activeState.session.url.isNotBlank()
        PageOptionsSnapshot(
            session = activeState.session,
            hasActivePage = activeState.hasActivePage,
            isCurrentPageBookmarked = activeState.isCurrentPageBookmarked,
            editSheetState = activeState.searchSheet,
            originDisplayHost = when {
                !hasUrl -> ""
                activeState.addressBarDisplayText.isNotBlank() -> activeState.addressBarDisplayText
                else -> LoreUrlUtils.extractDisplayHost(activeState.session.url)
            },
            originFaviconUrl = when {
                !hasUrl -> null
                !activeState.addressBarFaviconUrl.isNullOrBlank() -> activeState.addressBarFaviconUrl
                else -> LoreUrlUtils.deriveDefaultFaviconUrl(activeState.session.url)
            },
            originSearchEngineId = if (hasUrl) activeState.addressBarSearchEngineId else null,
            originIsSearchQuery = hasUrl && activeState.isAddressBarSearchQuery,
        )
    } else {
        null
    }
    val displayedPageOptions = pageOptionsExitState.resolveDisplayed(currentPageOptions)
    val anySheetDisplayed = displayedSearchSheet != null || displayedPageOptions != null

    LaunchedEffect(anySheetDisplayed) {
        if (!anySheetDisplayed) {
            onSheetMorphStateChanged(null, 0f)
        }
    }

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
            onVoiceSearchClick = onVoiceSearchClick?.let { callback ->
                {
                    searchExitState.markInternalDismiss()
                    onDismissSearchSheet()
                    callback()
                }
            },
            scrimColor = scrimColor,
            startExpanded = startExpanded,
            anchorOrigin = searchOpeningOrigin,
            originDisplayHost = searchOriginDisplayHost,
            originFaviconUrl = searchOriginFaviconUrl,
            originSearchEngineId = searchOriginSearchEngineId,
            originIsSearchQuery = searchOriginIsSearchQuery,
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
            onMorphStateChanged = { origin, progress ->
                onSheetMorphStateChanged(origin, progress)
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
            onOpenSettings = onOpenSettings,
            siteSecurityInfo = siteSecurityInfo,
            onOpenSiteSecurity = onOpenSiteSecurity,
            onOpenTranslatePage = onOpenTranslatePage,
            onOpenDownloads = onOpenDownloads,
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
            onVoiceSearchClick = onVoiceSearchClick?.let { callback ->
                {
                    pageOptionsExitState.markInternalDismiss()
                    onDismissPageOptions()
                    callback()
                }
            },
            anchorOrigin = FloatingSheetAnchorOrigin.SearchPill,
            originDisplayHost = snapshot.originDisplayHost,
            originFaviconUrl = snapshot.originFaviconUrl,
            originSearchEngineId = snapshot.originSearchEngineId,
            originIsSearchQuery = snapshot.originIsSearchQuery,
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
            onMorphStateChanged = { origin, progress ->
                onSheetMorphStateChanged(origin, progress)
            },
            extensionsStateFlow = extensionsStateFlow,
            onEnsureExtensionCatalogLoaded = onEnsureExtensionCatalogLoaded,
            onTriggerExtensionAction = onTriggerExtensionAction,
            onOpenInstalledExtension = onOpenInstalledExtension,
            onOpenExtensionDetails = onOpenExtensionDetails,
            onQuickInstallExtension = onQuickInstallExtension,
            onOpenManageExtensions = onOpenManageExtensions,
            onOpenDiscoverExtensions = onOpenDiscoverExtensions,
        )
    }
}
