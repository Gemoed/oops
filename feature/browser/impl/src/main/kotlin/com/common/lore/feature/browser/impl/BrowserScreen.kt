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

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.data.OpenLinksInAppsMode
import com.common.lore.core.ui.DevicePreviews
import com.common.lore.feature.browser.impl.components.ActiveBrowserViewport
import com.common.lore.feature.browser.impl.components.BrowserChromeVisibilityState
import com.common.lore.feature.browser.impl.components.BrowserInteractionDialogs
import com.common.lore.feature.browser.impl.components.BrowserPlatformEffects
import com.common.lore.feature.browser.impl.components.NewTabSearchBottomSheet
import com.common.lore.feature.browser.impl.components.NoOpenTabsScreen
import com.common.lore.feature.browser.impl.components.PageOptionsBottomSheet
import com.common.lore.feature.browser.impl.components.PersistentBrowserBottomChrome
import com.common.lore.feature.browser.impl.components.PostSplashEntryMode
import com.common.lore.feature.browser.impl.components.PostSplashEntryOverlay
import com.common.lore.feature.browser.impl.components.copyTextToClipboard
import com.common.lore.feature.browser.impl.components.sharePageLink
import kotlinx.coroutines.launch

/**
 * Root-level persistent bottom chrome and [NewTabSearchBottomSheet] host shared across
 * `BrowserNavKey` and `TabsNavKey`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserPersistentChromeHost(
    viewModel: BrowserViewModel,
    isBrowserRoute: Boolean,
    isTabSwitcherOpen: Boolean,
    scrollBehavior: BottomAppBarScrollBehavior?,
    onOpenTabs: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissTabSwitcherIfOpen: () -> Unit,
    isColdLaunchSearchGlowActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeState = uiState as? BrowserUiState.Active ?: return
    val isChromeVisible = (isBrowserRoute || isTabSwitcherOpen) && !activeState.session.isFullscreen
    val scope = rememberCoroutineScope()
    var isPreparingTabsTransition by remember { mutableStateOf(false) }

    LaunchedEffect(isTabSwitcherOpen) {
        if (!isTabSwitcherOpen) {
            isPreparingTabsTransition = false
        }
    }

    if (activeState.searchSheet != null && isTabSwitcherOpen) {
        BackHandler(onBack = viewModel::onDismissSearchSheet)
    }

    Box(modifier = modifier.fillMaxSize()) {
        PersistentBrowserBottomChrome(
            state = BrowserChromeVisibilityState(
                isVisible = isChromeVisible,
                hasOpenTabs = activeState.hasOpenTabs,
                isTabSwitcherOpen = isTabSwitcherOpen,
                isPrivate = activeState.session.isPrivate,
                activeTabCount = activeState.activeTabCount,
                tabPreviews = activeState.tabPreviews,
            ),
            onOpenTabs = {
                if (!isPreparingTabsTransition && !isTabSwitcherOpen) {
                    isPreparingTabsTransition = true
                    scope.launch {
                        try {
                            viewModel.prepareTabsTransition()
                            onOpenTabs()
                        } finally {
                            isPreparingTabsTransition = false
                        }
                    }
                }
            },
            onOpenNewTabSearch = viewModel::onOpenNewTabSearch,
            onOpenPageOptions = viewModel::onOpenPageOptions,
            onOpenSettings = onOpenSettings,
            onSwipeToAdjacentTab = if (activeState.swipeAddressBarToSwitchTabsEnabled) {
                viewModel::onSwitchToAdjacentTab
            } else {
                null
            },
            scrollBehavior = scrollBehavior,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        activeState.searchSheet?.takeUnless { activeState.isPageOptionsOpen }?.let { sheetState ->
            NewTabSearchBottomSheet(
                state = sheetState,
                onDismiss = viewModel::onDismissSearchSheet,
                onQueryChanged = viewModel::onSearchQueryChanged,
                onClearQuery = viewModel::onClearSearchQuery,
                onTogglePrivateMode = viewModel::onToggleSearchPrivateMode,
                onSubmit = { rawInput ->
                    viewModel.onSubmitSearchInput(rawInput)
                    if (rawInput.isNotBlank()) {
                        onDismissTabSwitcherIfOpen()
                    }
                },
                onHistoryItemClick = { entry ->
                    viewModel.onOpenHistoryItemFromSheet(entry)
                    onDismissTabSwitcherIfOpen()
                },
                onDeleteHistoryItem = viewModel::onDeleteHistoryItemFromSheet,
                onBookmarkClick = { bookmark ->
                    viewModel.onOpenBookmarkFromSheet(bookmark)
                    onDismissTabSwitcherIfOpen()
                },
                onSelectSearchSuggestion = { query ->
                    viewModel.onSelectSearchSuggestion(query)
                    if (query.isNotBlank()) {
                        onDismissTabSwitcherIfOpen()
                    }
                },
                onDeleteRecentSearch = viewModel::onDeleteRecentSearch,
                onOpenClipboardLink = { url ->
                    viewModel.onOpenClipboardLink(url)
                    if (url.isNotBlank()) {
                        onDismissTabSwitcherIfOpen()
                    }
                },
                scrimColor = if (isColdLaunchSearchGlowActive) {
                    Color.Black.copy(alpha = 0.20f)
                } else {
                    BottomSheetDefaults.ScrimColor
                },
                startExpanded = isColdLaunchSearchGlowActive,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val noExternalAppMessage = stringResource(R.string.feature_browser_impl_no_external_app)
    val openLinksDisabledMessage = stringResource(R.string.feature_browser_impl_open_links_disabled)
    val copiedUrlMessage = stringResource(R.string.feature_browser_impl_copied_url)
    var pendingExternalUri by remember { mutableStateOf<Pair<String, String?>?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.externalUriEvents.collect { event ->
            val mode = (uiState as? BrowserUiState.Active)?.openLinksInAppsMode
                ?: OpenLinksInAppsMode.ASK_BEFORE_OPENING
            when (mode) {
                OpenLinksInAppsMode.NEVER -> onShowSnackbar(openLinksDisabledMessage)

                OpenLinksInAppsMode.ALWAYS -> {
                    if (!ExternalAppLinkHandler.launchExternalApp(context, event.uri)) {
                        onShowSnackbar(noExternalAppMessage)
                    }
                }

                OpenLinksInAppsMode.ASK_BEFORE_OPENING -> {
                    val appLabel = ExternalAppLinkHandler.resolveTargetAppLabel(context, event.uri)
                    pendingExternalUri = event.uri to appLabel
                }
            }
        }
    }

    pendingExternalUri?.let { (uri, appLabel) ->
        AlertDialog(
            onDismissRequest = { pendingExternalUri = null },
            title = { Text(text = stringResource(R.string.feature_browser_impl_open_in_app_title)) },
            text = {
                Text(
                    text = if (appLabel != null) {
                        stringResource(R.string.feature_browser_impl_open_in_app_body, uri, appLabel)
                    } else {
                        stringResource(R.string.feature_browser_impl_open_in_app_body_generic)
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingExternalUri = null
                        if (!ExternalAppLinkHandler.launchExternalApp(context, uri)) {
                            scope.launch { onShowSnackbar(noExternalAppMessage) }
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.feature_browser_impl_open_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExternalUri = null }) {
                    Text(text = stringResource(R.string.feature_browser_impl_cancel))
                }
            },
        )
    }

    LaunchedEffect(viewModel) {
        viewModel.userMessages.collect { message ->
            onShowSnackbar(message)
        }
    }

    BrowserScreen(
        controller = viewModel.controller,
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
            if (session != null && session.currentUrl.isNotBlank()) {
                sharePageLink(context, session.title, session.currentUrl)
            }
        },
        onCopyLink = {
            viewModel.onDismissPageOptions()
            val url = (uiState as? BrowserUiState.Active)?.session?.currentUrl.orEmpty()
            if (url.isNotBlank()) {
                copyTextToClipboard(context, url)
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
    controller: BrowserController,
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
    LaunchedEffect(activeState.hasOpenTabs) {
        if (activeState.hasOpenTabs) {
            hadOpenTabsBefore = true
            animateLogoEntry = false
        } else if (hadOpenTabsBefore) {
            hadOpenTabsBefore = false
            animateLogoEntry = true
        }
    }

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
                    ),
                    onOpenTabs = onOpenTabs,
                    onOpenNewTabSearch = onOpenNewTabSearch,
                    onOpenPageOptions = onOpenPageOptions,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        } else {
            ActiveBrowserViewport(
                controller = controller,
                activeState = activeState,
                bottomBarScrollBehavior = bottomBarScrollBehavior,
                useExternalBottomChrome = useExternalBottomChrome,
                onOpenTabs = onOpenTabs,
                onOpenNewTabSearch = onOpenNewTabSearch,
                onOpenPageOptions = onOpenPageOptions,
                onSwitchToAdjacentTab = onSwitchToAdjacentTab,
                onFindInPageQueryChanged = onFindInPageQueryChanged,
                onFindNextInPage = onFindNextInPage,
                onClearFindInPage = onClearFindInPage,
                onRetryLoad = onRetryLoad,
                onContinueToHttpSite = onContinueToHttpSite,
            )
        }

        if (!useExternalBottomChrome) {
            activeState.searchSheet?.takeUnless { activeState.isPageOptionsOpen }?.let { sheetState ->
                NewTabSearchBottomSheet(
                    state = sheetState,
                    onDismiss = onDismissSearchSheet,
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
                )
            }
        }

        if (activeState.hasOpenTabs && activeState.isPageOptionsOpen) {
            PageOptionsBottomSheet(
                session = session,
                hasActivePage = activeState.hasActivePage,
                isCurrentPageBookmarked = activeState.isCurrentPageBookmarked,
                onDismiss = onDismissPageOptions,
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
                editSheetState = activeState.searchSheet,
                onQueryChanged = onSearchQueryChanged,
                onClearQuery = onClearSearchQuery,
                onSubmitUrlOrSearch = onSubmitSearchInput,
                onHistoryItemClick = onOpenHistoryItemFromSheet,
                onDeleteHistoryItem = onDeleteHistoryItemFromSheet,
                onBookmarkClick = onOpenBookmarkFromSheet,
                onSelectSearchSuggestion = onSelectSearchSuggestion,
                onDeleteRecentSearch = onDeleteRecentSearch,
                onOpenClipboardLink = onOpenClipboardLink,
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
        onResolveSitePermission = onResolveSitePermission,
        onConfirmDownload = { requestId ->
            if (!isInspectionMode &&
                Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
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
    LoreTheme {
        LoreBackground {
            BrowserScreenPreviewContent(uiState = uiState)
        }
    }
}

@ThemePreviews
@Composable
private fun BrowserScreenThemePreview() {
    LoreTheme {
        LoreBackground {
            BrowserScreenPreviewContent(uiState = BrowserPreviewData.emptyStartState)
        }
    }
}

@Composable
private fun BrowserScreenPreviewContent(uiState: BrowserUiState) {
    BrowserScreen(
        controller = PreviewBrowserController,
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
