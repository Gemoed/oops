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

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.browser.BrowserSurfaceHost
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.model.browser.BookmarkItem
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.HistoryEntry
import com.common.oops.core.model.data.BangShortcut
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.core.ui.DevicePreviews
import com.common.oops.feature.browser.api.PostSplashEntryMode
import com.common.oops.feature.browser.impl.components.ActiveBrowserViewport
import com.common.oops.feature.browser.impl.components.BrowserChromeVisibilityState
import com.common.oops.feature.browser.impl.components.BrowserExternalUriEffect
import com.common.oops.feature.browser.impl.components.BrowserInteractionDialogs
import com.common.oops.feature.browser.impl.components.BrowserPlatformEffects
import com.common.oops.feature.browser.impl.components.NoOpenTabsScreen
import com.common.oops.feature.browser.impl.components.OopsFloatingSheetScrimColor
import com.common.oops.feature.browser.impl.components.PostSplashEntryOverlay
import com.common.oops.feature.browser.impl.components.SearchCommitOverlayLayer
import com.common.oops.feature.browser.impl.components.SearchCommitTransitionEffect
import com.common.oops.feature.browser.impl.components.SearchCommitTransitionVeil
import com.common.oops.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import com.common.oops.feature.browser.impl.components.chrome.PersistentBrowserBottomChrome
import com.common.oops.feature.browser.impl.components.rememberSearchCommitTransitionCoordinator
import com.common.oops.feature.browser.impl.components.sharePageLink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
internal fun BrowserRoute(
    onOpenTabs: () -> Unit,
    onShowSnackbar: suspend (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenHistory: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    useExternalBottomChrome: Boolean = false,
    bottomBarScrollBehavior: BottomAppBarScrollBehavior? = null,
    postSplashEntryMode: PostSplashEntryMode = PostSplashEntryMode.NONE,
    onPostSplashEntryFinished: () -> Unit = {},
    viewModel: BrowserViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedUrlMessage = stringResource(R.string.feature_browser_impl_copied_url)

    BrowserExternalUriEffect(
        externalUriEvents = viewModel.externalUriEvents,
        openLinksInAppsMode = {
            (uiState as? BrowserUiState.Active)?.openLinksInAppsMode
                ?: OpenLinksInAppsMode.ASK_BEFORE_OPENING
        },
        onShowSnackbar = onShowSnackbar,
    )

    LaunchedEffect(viewModel) {
        viewModel.userMessages.collect { message ->
            onShowSnackbar(message)
        }
    }

    BrowserScreen(
        tabsStateFlow = viewModel.tabsState,
        progressStateFlow = viewModel.activeProgressState,
        surfaceHost = viewModel.surfaceHost,
        uiState = uiState,
        onOpenTabs = {
            scope.launch {
                viewModel.prepareTabsTransition()
                onOpenTabs()
            }
        },
        onOpenNewTabSearch = viewModel::onOpenNewTabSearch,
        onDismissSearchSheet = viewModel::onDismissSearchSheet,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onClearSearchQuery = viewModel::onClearSearchQuery,
        onToggleSearchPrivateMode = viewModel::onToggleSearchPrivateMode,
        onSubmitSearchInput = viewModel::onSubmitSearchInput,
        onOpenHistoryItemFromSheet = viewModel::onOpenHistoryItemFromSheet,
        onDeleteHistoryItemFromSheet = viewModel::onDeleteHistoryItemFromSheet,
        onOpenBookmarkFromSheet = viewModel::onOpenBookmarkFromSheet,
        onSelectSearchSuggestion = viewModel::onSelectSearchSuggestion,
        onDeleteRecentSearch = viewModel::onDeleteRecentSearch,
        onOpenClipboardLink = viewModel::onOpenClipboardLink,
        onSelectBangSuggestion = viewModel::onSelectBangSuggestion,
        onClearActiveBang = viewModel::onClearActiveBang,
        onOpenPageOptions = viewModel::onOpenPageOptions,
        onDismissPageOptions = viewModel::onDismissPageOptions,
        onEditCurrentUrl = viewModel::onStartPageOptionsUrlEdit,
        onToggleDesktopMode = viewModel::onToggleDesktopMode,
        onToggleBookmark = viewModel::onToggleBookmark,
        onStartFindInPage = viewModel::onStartFindInPage,
        onFindInPageQueryChanged = viewModel::onFindInPageQueryChanged,
        onFindNextInPage = viewModel::onFindNextInPage,
        onClearFindInPage = viewModel::onClearFindInPage,
        onShareLink = {
            viewModel.onDismissPageOptions()
            val session = (uiState as? BrowserUiState.Active)?.session
            if (session != null && session.url.isNotBlank()) {
                sharePageLink(context, session.title, session.url)
            }
        },
        onCopyLink = {
            if (viewModel.onCopyCurrentUrl()) {
                scope.launch { onShowSnackbar(copiedUrlMessage) }
            }
        },
        onNewPrivateTab = viewModel::onNewPrivateTab,
        onOpenHistory = {
            viewModel.onDismissPageOptions()
            onOpenHistory()
        },
        onOpenBookmarks = {
            viewModel.onDismissPageOptions()
            onOpenBookmarks()
        },
        onOpenSettings = {
            viewModel.onDismissPageOptions()
            onOpenSettings()
        },
        onGoBack = viewModel::onGoBack,
        onGoForward = viewModel::onGoForward,
        onReloadOrStop = viewModel::onReloadOrStop,
        onZoomIn = viewModel::onZoomIn,
        onZoomOut = viewModel::onZoomOut,
        onResetZoom = viewModel::onResetZoom,
        onRetryLoad = viewModel::onRetryLoad,
        onContinueToHttpSite = viewModel::onContinueToHttpSite,
        onSwitchToAdjacentTab = viewModel::onSwitchToAdjacentTab,
        onExitFullscreen = viewModel::onExitFullscreen,
        onProcessBackPressed = viewModel::processBackPressed,
        onDismissActiveInteraction = viewModel::dismissActiveInteraction,
        onDismissScriptAlert = viewModel::onDismissScriptAlert,
        onConfirmScriptDialog = viewModel::onConfirmScriptDialog,
        onSubmitScriptPrompt = viewModel::onSubmitScriptPrompt,
        onResolveChoicePrompt = viewModel::onResolveChoicePrompt,
        onResolveDateTimePrompt = viewModel::onResolveDateTimePrompt,
        onResolveColorPrompt = viewModel::onResolveColorPrompt,
        onResolveAuthPrompt = viewModel::onResolveAuthPrompt,
        onResolveFileUpload = viewModel::onResolveFileUpload,
        onResolveOsPermission = viewModel::onResolveOsPermission,
        onResolveSitePermission = viewModel::onResolveSitePermission,
        onResolveDownload = viewModel::onResolveDownload,
        useExternalBottomChrome = useExternalBottomChrome,
        externalBottomBarScrollBehavior = bottomBarScrollBehavior,
        postSplashEntryMode = postSplashEntryMode,
        onPostSplashEntryFinished = onPostSplashEntryFinished,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BrowserScreen(
    tabsStateFlow: StateFlow<BrowserTabsSnapshot>,
    progressStateFlow: StateFlow<ActiveTabProgressState>,
    surfaceHost: BrowserSurfaceHost,
    uiState: BrowserUiState,
    onOpenTabs: () -> Unit,
    onOpenNewTabSearch: () -> Unit,
    onDismissSearchSheet: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    onToggleSearchPrivateMode: () -> Unit,
    onSubmitSearchInput: (String) -> Unit,
    onOpenHistoryItemFromSheet: (HistoryEntry) -> Unit,
    onDeleteHistoryItemFromSheet: (HistoryEntry) -> Unit,
    onOpenBookmarkFromSheet: (BookmarkItem) -> Unit,
    onSelectSearchSuggestion: (String) -> Unit = onSubmitSearchInput,
    onDeleteRecentSearch: (String) -> Unit = {},
    onOpenClipboardLink: (String) -> Unit = onSelectSearchSuggestion,
    onSelectBangSuggestion: (BangShortcut) -> Unit = {},
    onClearActiveBang: () -> Unit = {},
    onOpenPageOptions: () -> Unit,
    onDismissPageOptions: () -> Unit,
    onEditCurrentUrl: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleBookmark: () -> Unit,
    onStartFindInPage: () -> Unit,
    onFindInPageQueryChanged: (String) -> Unit,
    onFindNextInPage: (Boolean) -> Unit,
    onClearFindInPage: () -> Unit,
    onShareLink: () -> Unit,
    onCopyLink: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSettings: () -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onZoomIn: () -> Unit = {},
    onZoomOut: () -> Unit = {},
    onResetZoom: () -> Unit = {},
    onRetryLoad: () -> Unit,
    onContinueToHttpSite: () -> Unit = {},
    onSwitchToAdjacentTab: (Boolean) -> Unit = {},
    onExitFullscreen: () -> Unit,
    onProcessBackPressed: suspend () -> Boolean,
    onDismissActiveInteraction: () -> Unit,
    onDismissScriptAlert: (String) -> Unit,
    onConfirmScriptDialog: (String, Boolean) -> Unit,
    onSubmitScriptPrompt: (String, String?) -> Unit,
    onResolveChoicePrompt: (String, List<String>?) -> Unit = { _, _ -> },
    onResolveDateTimePrompt: (String, String?) -> Unit = { _, _ -> },
    onResolveColorPrompt: (String, String?) -> Unit = { _, _ -> },
    onResolveAuthPrompt: (String, String?, String?) -> Unit = { _, _, _ -> },
    onResolveFileUpload: (String, List<String>) -> Unit,
    onResolveOsPermission: (String, Map<String, Boolean>) -> Unit,
    onResolveSitePermission: (String, Boolean) -> Unit,
    onResolveDownload: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    useExternalBottomChrome: Boolean = false,
    externalBottomBarScrollBehavior: BottomAppBarScrollBehavior? = null,
    postSplashEntryMode: PostSplashEntryMode = PostSplashEntryMode.NONE,
    onPostSplashEntryFinished: () -> Unit = {},
) {
    val activeState = uiState as BrowserUiState.Active
    val session = activeState.session
    val activeInteraction = activeState.activeInteraction
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current
    val bottomBarScrollBehavior = if (activeState.scrollToHideToolbarEnabled) {
        externalBottomBarScrollBehavior ?: BottomAppBarDefaults.exitAlwaysScrollBehavior()
    } else {
        null
    }

    var requestDownloadConfirm by remember { mutableStateOf<(String) -> Unit>({ id -> onResolveDownload(id, true) }) }

    if (!isInspectionMode) {
        BrowserPlatformEffects(
            isFullscreen = session.isFullscreen,
            isSearchSheetOpen = activeState.searchSheet != null && !activeState.isPageOptionsOpen,
            isPageOptionsOpen = activeState.isPageOptionsOpen,
            isFindInPageActive = session.findInPage.isActive,
            canGoBack = session.canGoBack,
            activeInteraction = activeInteraction,
            onDismissSearchSheet = onDismissSearchSheet,
            onDismissPageOptions = onDismissPageOptions,
            onClearFindInPage = onClearFindInPage,
            onExitFullscreen = onExitFullscreen,
            onGoBack = onGoBack,
            onProcessBackPressed = onProcessBackPressed,
            onDismissActiveInteraction = onDismissActiveInteraction,
            onResolveFileUpload = onResolveFileUpload,
            onResolveOsPermission = onResolveOsPermission,
            onResolveDownload = onResolveDownload,
            onRegisterDownloadHandler = { handler -> requestDownloadConfirm = handler },
        )
    }

    var hadOpenTabsBefore by rememberSaveable { mutableStateOf(activeState.hasOpenTabs) }
    var animateLogoEntry by rememberSaveable { mutableStateOf(false) }
    if (activeState.hasOpenTabs) {
        if (!hadOpenTabsBefore) hadOpenTabsBefore = true
        if (animateLogoEntry) animateLogoEntry = false
    } else if (hadOpenTabsBefore) {
        hadOpenTabsBefore = false
        animateLogoEntry = true
    }

    val localCommitCoordinator = if (!useExternalBottomChrome) {
        rememberSearchCommitTransitionCoordinator()
    } else {
        null
    }
    if (localCommitCoordinator != null) {
        SearchCommitTransitionEffect(
            coordinator = localCommitCoordinator,
            selectedTabId = activeState.selectedTabId,
            session = activeState.session,
            progressStateFlow = progressStateFlow,
        )
    }

    var activeSheetOrigin by remember { mutableStateOf<FloatingSheetAnchorOrigin?>(null) }
    val sheetMorphProgress = remember { mutableFloatStateOf(0f) }

    Box(modifier = modifier.fillMaxSize()) {
        if (!activeState.hasOpenTabs) {
            NoOpenTabsScreen(
                animateLogoEntry = animateLogoEntry,
                onEmblemEntryConsumed = { animateLogoEntry = false },
                modifier = Modifier.fillMaxSize(),
            )
            if (!useExternalBottomChrome) {
                PersistentBrowserBottomChrome(
                    state = BrowserChromeVisibilityState(
                        isVisible = !session.isFullscreen,
                        hasOpenTabs = false,
                        isTabSwitcherOpen = false,
                        isPrivate = false,
                        activeTabCount = 0,
                        tabPreviews = emptyList(),
                        currentUrl = "",
                    ),
                    onEditCurrentUrl = onEditCurrentUrl,
                    onOpenTabs = onOpenTabs,
                    onOpenNewTabSearch = onOpenNewTabSearch,
                    onOpenPageOptions = onOpenPageOptions,
                    onOpenSettings = onOpenSettings,
                    activeSheetOriginProvider = { activeSheetOrigin },
                    sheetMorphProgressProvider = { sheetMorphProgress.floatValue },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        } else {
            ActiveBrowserViewport(
                tabsStateFlow = tabsStateFlow,
                progressFlow = progressStateFlow,
                surfaceHost = surfaceHost,
                activeState = activeState,
                bottomBarScrollBehavior = bottomBarScrollBehavior,
                useExternalBottomChrome = useExternalBottomChrome,
                onOpenTabs = onOpenTabs,
                onOpenNewTabSearch = onOpenNewTabSearch,
                onOpenPageOptions = onOpenPageOptions,
                onEditCurrentUrl = onEditCurrentUrl,
                onSwitchToAdjacentTab = onSwitchToAdjacentTab,
                onFindInPageQueryChanged = onFindInPageQueryChanged,
                onFindNextInPage = onFindNextInPage,
                onClearFindInPage = onClearFindInPage,
                onRetryLoad = onRetryLoad,
                onContinueToHttpSite = onContinueToHttpSite,
                activeSheetOriginProvider = { activeSheetOrigin },
                sheetMorphProgressProvider = { sheetMorphProgress.floatValue },
            )
        }

        if (!useExternalBottomChrome && localCommitCoordinator != null) {
            SearchCommitTransitionVeil(coordinator = localCommitCoordinator)
            SearchCommitOverlayLayer(
                activeState = activeState,
                progressStateFlow = progressStateFlow,
                commitCoordinator = localCommitCoordinator,
                isTwoButtonMode = !activeState.hasOpenTabs,
                scrimColor = OopsFloatingSheetScrimColor,
                startExpanded = false,
                onSheetMorphStateChanged = { origin, progress ->
                    if (activeSheetOrigin != origin) {
                        activeSheetOrigin = origin
                    }
                    sheetMorphProgress.floatValue = progress
                },
                onDismissSearchSheet = onDismissSearchSheet,
                onSearchQueryChanged = onSearchQueryChanged,
                onClearSearchQuery = onClearSearchQuery,
                onToggleSearchPrivateMode = onToggleSearchPrivateMode,
                onSubmitSearchInput = onSubmitSearchInput,
                onOpenHistoryItemFromSheet = onOpenHistoryItemFromSheet,
                onDeleteHistoryItemFromSheet = onDeleteHistoryItemFromSheet,
                onOpenBookmarkFromSheet = onOpenBookmarkFromSheet,
                onSelectSearchSuggestion = onSelectSearchSuggestion,
                onDeleteRecentSearch = onDeleteRecentSearch,
                onOpenClipboardLink = onOpenClipboardLink,
                onSelectBangSuggestion = onSelectBangSuggestion,
                onClearActiveBang = onClearActiveBang,
                onDismissPageOptions = onDismissPageOptions,
                onGoBack = onGoBack,
                onGoForward = onGoForward,
                onEditCurrentUrl = onEditCurrentUrl,
                onCopyLink = onCopyLink,
                onReloadOrStop = onReloadOrStop,
                onToggleBookmark = onToggleBookmark,
                onFindInPage = onStartFindInPage,
                onShareLink = onShareLink,
                onToggleDesktopMode = onToggleDesktopMode,
                onNewPrivateTab = onNewPrivateTab,
                onOpenHistory = onOpenHistory,
                onOpenBookmarks = onOpenBookmarks,
                onOpenSettings = onOpenSettings,
                onZoomIn = onZoomIn,
                onZoomOut = onZoomOut,
                onResetZoom = onResetZoom,
            )
        }

        if (postSplashEntryMode != PostSplashEntryMode.NONE) {
            PostSplashEntryOverlay(
                mode = postSplashEntryMode,
                onDirectLandingFinished = onPostSplashEntryFinished,
            )
        }
    }

    BrowserInteractionDialogs(
        request = activeInteraction,
        onDismissAlert = onDismissScriptAlert,
        onConfirmDialog = onConfirmScriptDialog,
        onSubmitPrompt = onSubmitScriptPrompt,
        onResolveChoicePrompt = onResolveChoicePrompt,
        onResolveDateTimePrompt = onResolveDateTimePrompt,
        onResolveColorPrompt = onResolveColorPrompt,
        onResolveAuthPrompt = onResolveAuthPrompt,
        onResolveSitePermission = onResolveSitePermission,
        onConfirmDownload = { requestId ->
            val needsLegacyStoragePermission = !isInspectionMode &&
                Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ) != PackageManager.PERMISSION_GRANTED
            val needsNotificationPermission = !isInspectionMode &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            if (needsLegacyStoragePermission || needsNotificationPermission) {
                requestDownloadConfirm(requestId)
            } else {
                onResolveDownload(requestId, true)
            }
        },
        onCancelDownload = { requestId ->
            onResolveDownload(requestId, false)
        },
    )
}

@DevicePreviews
@Composable
private fun BrowserScreenPreview(
    @PreviewParameter(BrowserUiStatePreviewParameterProvider::class)
    uiState: BrowserUiState,
) {
    OopsTheme {
        OopsBackground {
            BrowserScreenPreviewContent(uiState = uiState)
        }
    }
}

@ThemePreviews
@Composable
private fun BrowserScreenThemePreview() {
    OopsTheme {
        OopsBackground {
            BrowserScreenPreviewContent(uiState = BrowserPreviewData.emptyStartState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserScreenPreviewContent(uiState: BrowserUiState) {
    BrowserScreen(
        tabsStateFlow = remember { MutableStateFlow(BrowserTabsSnapshot()) },
        progressStateFlow = remember { MutableStateFlow(ActiveTabProgressState()) },
        surfaceHost = PreviewBrowserSurfaceHost,
        uiState = uiState,
        onOpenTabs = {},
        onOpenNewTabSearch = {},
        onDismissSearchSheet = {},
        onSearchQueryChanged = {},
        onClearSearchQuery = {},
        onToggleSearchPrivateMode = {},
        onSubmitSearchInput = {},
        onOpenHistoryItemFromSheet = {},
        onDeleteHistoryItemFromSheet = {},
        onOpenBookmarkFromSheet = {},
        onOpenPageOptions = {},
        onDismissPageOptions = {},
        onEditCurrentUrl = {},
        onToggleDesktopMode = {},
        onToggleBookmark = {},
        onStartFindInPage = {},
        onFindInPageQueryChanged = {},
        onFindNextInPage = {},
        onClearFindInPage = {},
        onShareLink = {},
        onCopyLink = {},
        onNewPrivateTab = {},
        onOpenHistory = {},
        onOpenBookmarks = {},
        onOpenSettings = {},
        onGoBack = {},
        onGoForward = {},
        onReloadOrStop = {},
        onRetryLoad = {},
        onExitFullscreen = {},
        onProcessBackPressed = { false },
        onDismissActiveInteraction = {},
        onDismissScriptAlert = {},
        onConfirmScriptDialog = { _, _ -> },
        onSubmitScriptPrompt = { _, _ -> },
        onResolveFileUpload = { _, _ -> },
        onResolveOsPermission = { _, _ -> },
        onResolveSitePermission = { _, _ -> },
        onResolveDownload = { _, _ -> },
    )
}
