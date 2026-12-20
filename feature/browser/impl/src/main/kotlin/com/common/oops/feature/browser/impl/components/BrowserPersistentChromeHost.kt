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

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.ui.ClipboardFeedbackPolicy
import com.common.oops.core.ui.OopsMotion
import com.common.oops.feature.browser.impl.BrowserUiState
import com.common.oops.feature.browser.impl.BrowserViewModel
import com.common.oops.feature.browser.impl.ExternalAppLinkHandler
import com.common.oops.feature.browser.impl.R
import com.common.oops.feature.browser.impl.components.chrome.PersistentBrowserBottomChrome
import com.common.oops.feature.browser.impl.components.contextmenu.WebContextMenuAction
import com.common.oops.feature.browser.impl.components.contextmenu.WebContextMenuPopup
import com.common.oops.feature.browser.impl.components.contextmenu.resolvedDisplayLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Root-level persistent bottom chrome, [SearchCommitTransitionVeil], [NewTabSearchBottomSheet],
 * and [PageOptionsBottomSheet] host shared across `BrowserNavKey` and `TabsNavKey`.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowserPersistentChromeHost(
    viewModel: BrowserViewModel,
    isBrowserRoute: Boolean,
    isTabSwitcherOpen: Boolean,
    scrollBehavior: BottomAppBarScrollBehavior?,
    onOpenTabs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenArchivedTabs: () -> Unit,
    onDismissTabSwitcherIfOpen: () -> Unit,
    onSearchCommitActiveChanged: (Boolean) -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenUrlInNewTab: (String) -> Unit = {},
    onShowSnackbar: suspend (String) -> Unit = {},
    isColdLaunchSearchGlowActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val coreState by viewModel.coreUiState.collectAsStateWithLifecycle()
    val isChromeVisible = (isBrowserRoute || isTabSwitcherOpen) && !coreState.session.isFullscreen
    val isFindInPageVisible = isBrowserRoute && !coreState.session.isFullscreen && coreState.session.findInPage.isActive
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val copiedUrlMessage = stringResource(R.string.feature_browser_impl_copied_url)
    val copiedImageMessage = stringResource(R.string.feature_browser_impl_copied_image)
    val copiedEmailMessage = stringResource(R.string.feature_browser_impl_copied_email_address)
    val siteDataClearedMessage = stringResource(R.string.feature_browser_impl_security_site_data_cleared)
    val isSiteSettingsOpen by viewModel.siteSecurityCoordinator.isSiteSettingsOpen.collectAsStateWithLifecycle()
    val siteSettingsState =
        viewModel.siteSecurityCoordinator.siteSettingsState.collectAsStateWithLifecycle().value
    val contextMenuTarget by viewModel.contextMenuCoordinator.contextMenuRequest.collectAsStateWithLifecycle()
    var isPreparingTabsTransition by remember { mutableStateOf(false) }

    val commitCoordinator = rememberSearchCommitTransitionCoordinator()
    DisposableEffect(commitCoordinator, onSearchCommitActiveChanged) {
        onDispose {
            onSearchCommitActiveChanged(false)
        }
    }
    LaunchedEffect(commitCoordinator.isVeilActive, onSearchCommitActiveChanged) {
        onSearchCommitActiveChanged(commitCoordinator.isVeilActive)
    }
    SearchCommitTransitionEffect(
        coordinator = commitCoordinator,
        selectedTabId = coreState.selectedTabId,
        session = coreState.session,
        progressStateFlow = viewModel.activeProgressState,
    )

    LaunchedEffect(isTabSwitcherOpen) {
        if (!isTabSwitcherOpen) {
            isPreparingTabsTransition = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        SearchCommitTransitionVeil(coordinator = commitCoordinator)

        PersistentBrowserBottomChrome(
            state = BrowserChromeVisibilityState(
                isVisible = isChromeVisible,
                hasOpenTabs = coreState.hasOpenTabs,
                isTabSwitcherOpen = isTabSwitcherOpen,
                isPrivate = coreState.session.isPrivate,
                activeTabCount = coreState.activeTabCount,
                tabPreviews = coreState.tabPreviews,
                currentUrl = coreState.session.url,
                addressBarDisplayText = coreState.addressBarDisplayText,
                addressBarFaviconUrl = coreState.addressBarFaviconUrl,
                addressBarSearchEngineId = coreState.addressBarSearchEngineId,
                isAddressBarSearchQuery = coreState.isAddressBarSearchQuery,
            ),
            onEditCurrentUrl = viewModel::onEditCurrentUrl,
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
            onOpenArchivedTabs = onOpenArchivedTabs,
            onSwipeToAdjacentTab = if (coreState.swipeAddressBarToSwitchTabsEnabled) {
                viewModel::onSwitchToAdjacentTab
            } else {
                null
            },
            scrollBehavior = scrollBehavior,
            progressStateFlow = viewModel.activeProgressState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        val bottomChromeClearance = if (isChromeVisible) BrowserBottomBarHeight else 0.dp
        val expressiveMotionScheme = OopsMotion.expressive
        AnimatedVisibility(
            visible = isFindInPageVisible,
            enter = slideInVertically(
                animationSpec = expressiveMotionScheme.fastSpatialSpec(),
                initialOffsetY = { it / 2 },
            ) + fadeIn(
                animationSpec = expressiveMotionScheme.fastEffectsSpec(),
            ),
            exit = slideOutVertically(
                animationSpec = expressiveMotionScheme.fastSpatialSpec(),
                targetOffsetY = { it / 2 },
            ) + fadeOut(
                animationSpec = expressiveMotionScheme.fastEffectsSpec(),
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.ime.union(
                        WindowInsets.navigationBars.add(WindowInsets(bottom = bottomChromeClearance)),
                    ),
                ),
        ) {
            FindInPageBar(
                state = coreState.session.findInPage,
                onQueryChanged = viewModel::onFindInPageQueryChanged,
                onFindPrevious = { viewModel.onFindNextInPage(forward = false) },
                onFindNext = { viewModel.onFindNextInPage(forward = true) },
                onClose = viewModel::onClearFindInPage,
            )
        }

        BrowserChromeOverlayLayerSlot(
            viewModel = viewModel,
            commitCoordinator = commitCoordinator,
            onSearchCommitActiveChanged = onSearchCommitActiveChanged,
            scrimColor = if (isColdLaunchSearchGlowActive) {
                Color.Black.copy(alpha = 0.24f)
            } else {
                BottomSheetDefaults.ScrimColor
            },
            onDismissTabSwitcherIfOpen = onDismissTabSwitcherIfOpen,
            copiedUrlMessage = copiedUrlMessage,
            siteDataClearedMessage = siteDataClearedMessage,
            onOpenHistory = onOpenHistory,
            onOpenBookmarks = onOpenBookmarks,
            onOpenDownloads = onOpenDownloads,
            onOpenSettings = onOpenSettings,
            isSiteSettingsOpen = isSiteSettingsOpen,
            siteSettingsState = siteSettingsState,
            onShowSnackbar = onShowSnackbar,
        )

        contextMenuTarget?.let { target ->
            val candidate = remember(target.requestId, target.linkUrl, target.srcUrl) {
                target.resolvedDisplayLink()
            }
            val canOpenInExternalApp by produceState(
                initialValue = false,
                key1 = target.requestId,
                key2 = candidate,
            ) {
                value = if (candidate.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        ExternalAppLinkHandler.resolveTargetAppLabel(context, candidate) != null
                    }
                } else {
                    false
                }
            }
            WebContextMenuPopup(
                target = target,
                canOpenInExternalApp = canOpenInExternalApp,
                onDismiss = viewModel.contextMenuCoordinator::dismiss,
                onAction = { action ->
                    when (action) {
                        is WebContextMenuAction.OpenInNewTab ->
                            viewModel.contextMenuCoordinator.openInNewTab(action.url, isPrivate = false)

                        is WebContextMenuAction.OpenInPrivateTab ->
                            viewModel.contextMenuCoordinator.openInNewTab(action.url, isPrivate = true)

                        is WebContextMenuAction.CopyLink -> {
                            viewModel.contextMenuCoordinator.copyCleanUrl(action.url)
                            if (ClipboardFeedbackPolicy.shouldShowInAppConfirmation(Build.VERSION.SDK_INT)) {
                                scope.launch { onShowSnackbar(copiedUrlMessage) }
                            }
                        }

                        is WebContextMenuAction.ShareLink -> {
                            viewModel.contextMenuCoordinator.dismiss()
                            sharePageLink(context, target.linkText ?: target.titleOrAlt.orEmpty(), action.url)
                        }

                        is WebContextMenuAction.ShareImage -> {
                            viewModel.contextMenuCoordinator.dismiss()
                            sharePageLink(context, target.titleOrAlt.orEmpty(), action.imageUrl)
                        }

                        is WebContextMenuAction.OpenImageInNewTab ->
                            viewModel.contextMenuCoordinator.openInNewTab(action.imageUrl, isPrivate = target.isPrivate)

                        is WebContextMenuAction.CopyImage -> {
                            viewModel.contextMenuCoordinator.copyRawUrl(action.imageUrl, label = "Image URL")
                            if (ClipboardFeedbackPolicy.shouldShowInAppConfirmation(Build.VERSION.SDK_INT)) {
                                scope.launch { onShowSnackbar(copiedImageMessage) }
                            }
                        }

                        is WebContextMenuAction.SaveImage ->
                            viewModel.contextMenuCoordinator.downloadUrl(action.imageUrl, target.isPrivate)

                        is WebContextMenuAction.SaveFileToDevice ->
                            viewModel.contextMenuCoordinator.downloadUrl(action.mediaUrl, target.isPrivate)

                        is WebContextMenuAction.AddToContact -> {
                            viewModel.contextMenuCoordinator.dismiss()
                            addEmailToContact(context, action.email)
                        }

                        is WebContextMenuAction.ShareEmailAddress -> {
                            viewModel.contextMenuCoordinator.dismiss()
                            sharePageLink(context, title = "", url = action.email)
                        }

                        is WebContextMenuAction.CopyEmailAddress -> {
                            viewModel.contextMenuCoordinator.copyRawUrl(action.email, label = "Email")
                            if (ClipboardFeedbackPolicy.shouldShowInAppConfirmation(Build.VERSION.SDK_INT)) {
                                scope.launch { onShowSnackbar(copiedEmailMessage) }
                            }
                        }

                        is WebContextMenuAction.OpenInExternalApp -> {
                            viewModel.contextMenuCoordinator.dismiss()
                            ExternalAppLinkHandler.launchExternalApp(context, action.url)
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun BrowserChromeOverlayLayerSlot(
    viewModel: BrowserViewModel,
    commitCoordinator: SearchCommitTransitionCoordinator,
    onSearchCommitActiveChanged: (Boolean) -> Unit,
    scrimColor: Color,
    onDismissTabSwitcherIfOpen: () -> Unit,
    copiedUrlMessage: String,
    siteDataClearedMessage: String,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    isSiteSettingsOpen: Boolean,
    siteSettingsState: com.common.oops.feature.browser.impl.components.security.SiteSettingsUiState?,
    onShowSnackbar: suspend (String) -> Unit,
) {
    val overlayState by viewModel.overlayUiState.collectAsStateWithLifecycle()
    var keepOverlayMountedForExit by remember { mutableStateOf(false) }
    val shouldMountOverlay = overlayState.hasModalSheetOpen || keepOverlayMountedForExit
    LaunchedEffect(overlayState.hasModalSheetOpen) {
        if (overlayState.hasModalSheetOpen) {
            keepOverlayMountedForExit = true
        }
    }
    if (!shouldMountOverlay) return
    BrowserChromeOverlayLayerContent(
        viewModel = viewModel,
        commitCoordinator = commitCoordinator,
        onSearchCommitActiveChanged = onSearchCommitActiveChanged,
        scrimColor = scrimColor,
        onDismissTabSwitcherIfOpen = onDismissTabSwitcherIfOpen,
        copiedUrlMessage = copiedUrlMessage,
        siteDataClearedMessage = siteDataClearedMessage,
        onOpenHistory = onOpenHistory,
        onOpenBookmarks = onOpenBookmarks,
        onOpenDownloads = onOpenDownloads,
        onOpenSettings = onOpenSettings,
        isSiteSettingsOpen = isSiteSettingsOpen,
        siteSettingsState = siteSettingsState,
        onShowSnackbar = onShowSnackbar,
        onAllOverlayExitsFinished = {
            if (!overlayState.hasModalSheetOpen) {
                keepOverlayMountedForExit = false
            }
        },
    )
}

@Composable
private fun BrowserChromeOverlayLayerContent(
    viewModel: BrowserViewModel,
    commitCoordinator: SearchCommitTransitionCoordinator,
    onSearchCommitActiveChanged: (Boolean) -> Unit,
    scrimColor: Color,
    onDismissTabSwitcherIfOpen: () -> Unit,
    copiedUrlMessage: String,
    siteDataClearedMessage: String,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    isSiteSettingsOpen: Boolean,
    siteSettingsState: com.common.oops.feature.browser.impl.components.security.SiteSettingsUiState?,
    onShowSnackbar: suspend (String) -> Unit,
    onAllOverlayExitsFinished: () -> Unit,
) {
    val activeState = viewModel.uiState.collectAsStateWithLifecycle().value as? BrowserUiState.Active ?: return
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    SearchCommitOverlayLayer(
        activeState = activeState,
        progressStateFlow = viewModel.activeProgressState,
        commitCoordinator = commitCoordinator,
        onCommitTransitionStarted = { onSearchCommitActiveChanged(true) },
        onOverlayExitFinished = onAllOverlayExitsFinished,
        scrimColor = scrimColor,
        onDismissSearchSheet = viewModel::onDismissSearchSheet,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onClearSearchQuery = viewModel::onClearSearchQuery,
        onToggleSearchPrivateMode = viewModel::onToggleSearchPrivateMode,
        onSubmitSearchInput = { rawInput ->
            if (rawInput.isNotBlank()) {
                onDismissTabSwitcherIfOpen()
            }
            viewModel.onSubmitSearchInput(rawInput)
        },
        onOpenHistoryItemFromSheet = { entry ->
            onDismissTabSwitcherIfOpen()
            viewModel.onOpenHistoryItemFromSheet(entry)
        },
        onDeleteHistoryItemFromSheet = viewModel::onDeleteHistoryItemFromSheet,
        onOpenBookmarkFromSheet = { bookmark ->
            onDismissTabSwitcherIfOpen()
            viewModel.onOpenBookmarkFromSheet(bookmark)
        },
        onSelectSearchSuggestion = { query ->
            if (query.isNotBlank()) {
                onDismissTabSwitcherIfOpen()
            }
            viewModel.onSelectSearchSuggestion(query)
        },
        onDeleteRecentSearch = viewModel::onDeleteRecentSearch,
        onOpenClipboardLink = { url ->
            if (url.isNotBlank()) {
                onDismissTabSwitcherIfOpen()
            }
            viewModel.onOpenClipboardLink(url)
        },
        onSelectBangSuggestion = viewModel::onSelectBangSuggestion,
        onClearActiveBang = viewModel::onClearActiveBang,
        onDismissPageOptions = viewModel::onDismissPageOptions,
        onGoBack = viewModel::onGoBack,
        onGoForward = viewModel::onGoForward,
        onEditCurrentUrl = viewModel::onStartPageOptionsUrlEdit,
        onCopyLink = {
            if (viewModel.onCopyCurrentUrl() &&
                ClipboardFeedbackPolicy.shouldShowInAppConfirmation(Build.VERSION.SDK_INT)
            ) {
                scope.launch { onShowSnackbar(copiedUrlMessage) }
            }
        },
        onReloadOrStop = viewModel::onReloadOrStop,
        onToggleBookmark = viewModel::onToggleBookmark,
        onFindInPage = viewModel::onStartFindInPage,
        onShareLink = {
            viewModel.onDismissPageOptions()
            val session = activeState.session
            if (session.url.isNotBlank()) {
                sharePageLink(context, session.title, session.url)
            }
        },
        onToggleDesktopMode = viewModel::onToggleDesktopMode,
        onNewPrivateTab = viewModel::onNewPrivateTab,
        onOpenHistory = {
            viewModel.onDismissPageOptions()
            onOpenHistory()
        },
        onOpenBookmarks = {
            viewModel.onDismissPageOptions()
            onOpenBookmarks()
        },
        onOpenDownloads = {
            viewModel.onDismissPageOptions()
            onOpenDownloads()
        },
        onOpenSettings = {
            viewModel.onDismissPageOptions()
            onOpenSettings()
        },
        isSiteSettingsOpen = isSiteSettingsOpen,
        siteSettingsState = siteSettingsState,
        onOpenSiteSettings = viewModel.siteSecurityCoordinator::openSiteSettings,
        onCloseSiteSettings = viewModel.siteSecurityCoordinator::closeSiteSettings,
        onToggleTrackingProtection = viewModel.siteSecurityCoordinator::toggleTrackingProtection,
        onToggleCookieBannerException = viewModel.siteSecurityCoordinator::toggleCookieBannerException,
        onToggleBlockAds = viewModel.siteSecurityCoordinator::toggleBlockAds,
        onToggleForceDarkTheme = viewModel.siteSecurityCoordinator::toggleForceDarkTheme,
        onClearSiteData = {
            viewModel.siteSecurityCoordinator.clearSiteData {
                scope.launch { onShowSnackbar(siteDataClearedMessage) }
            }
        },
        onZoomIn = viewModel::onZoomIn,
        onZoomOut = viewModel::onZoomOut,
        onResetZoom = viewModel::onResetZoom,
    )
}
