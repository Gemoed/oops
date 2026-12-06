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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.feature.browser.impl.BrowserUiState
import com.common.lore.feature.browser.impl.BrowserViewModel
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import com.common.lore.feature.browser.impl.components.chrome.PersistentBrowserBottomChrome
import com.common.lore.feature.browser.impl.components.contextmenu.WebContextMenuSheet
import com.common.lore.feature.browser.impl.components.security.SiteSecuritySheet
import com.common.lore.feature.browser.impl.components.translate.TranslatePageSheet
import com.common.lore.feature.browser.impl.components.voice.InlineVoiceSearchErrorOverlay
import com.common.lore.feature.browser.impl.components.voice.rememberInlineVoiceSearchController
import kotlinx.coroutines.launch

/**
 * Root-level persistent bottom chrome, [SearchCommitTransitionVeil], [NewTabSearchBottomSheet],
 * and [PageOptionsBottomSheet] host shared across `BrowserNavKey` and `TabsNavKey`.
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
    onSearchCommitActiveChanged: (Boolean) -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenExtensions: () -> Unit = {},
    onOpenInstalledExtension: (String) -> Unit = {},
    onOpenExtensionDetails: (String) -> Unit = {},
    onOpenUrlInNewTab: (String) -> Unit = {},
    onShowSnackbar: suspend (String) -> Unit = {},
    isColdLaunchSearchGlowActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeState = uiState as? BrowserUiState.Active ?: return
    val isChromeVisible = (isBrowserRoute || isTabSwitcherOpen) && !activeState.session.isFullscreen
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val copiedUrlMessage = stringResource(R.string.feature_browser_impl_copied_url)
    val copiedCleanUrlMessage = stringResource(R.string.feature_browser_impl_copied_clean_link)
    val copiedImageLocationMessage = stringResource(R.string.feature_browser_impl_copied_image_location)
    val siteDataClearedMessage = stringResource(R.string.feature_browser_impl_security_site_data_cleared)
    val siteSecurityInfo by viewModel.siteSecurityCoordinator.activeSiteSecurityState.collectAsStateWithLifecycle()
    val isSiteSecurityOpen by viewModel.siteSecurityCoordinator.isSheetOpen.collectAsStateWithLifecycle()
    val sitePermissions by viewModel.siteSecurityCoordinator.sitePermissions.collectAsStateWithLifecycle()
    val contextMenuTarget by viewModel.contextMenuCoordinator.contextMenuRequest.collectAsStateWithLifecycle()
    val translationState by viewModel.translationCoordinator.activeTranslationState.collectAsStateWithLifecycle()
    val isTranslateSheetOpen by viewModel.translationCoordinator.isSheetOpen.collectAsStateWithLifecycle()
    var isPreparingTabsTransition by remember { mutableStateOf(false) }
    var activeSheetOrigin by remember { mutableStateOf<FloatingSheetAnchorOrigin?>(null) }
    val sheetMorphProgress = remember { mutableFloatStateOf(0f) }

    val commitCoordinator = rememberSearchCommitTransitionCoordinator()
    val voiceController = rememberInlineVoiceSearchController(
        onRecognizedQuery = { query ->
            onDismissTabSwitcherIfOpen()
            viewModel.onSubmitVoiceQuery(query)
        },
    )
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
        selectedTabId = activeState.selectedTabId,
        session = activeState.session,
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
                hasOpenTabs = activeState.hasOpenTabs,
                isTabSwitcherOpen = isTabSwitcherOpen,
                isPrivate = activeState.session.isPrivate,
                activeTabCount = activeState.activeTabCount,
                tabPreviews = activeState.tabPreviews,
                currentUrl = activeState.session.url,
                addressBarDisplayText = activeState.addressBarDisplayText,
                addressBarFaviconUrl = activeState.addressBarFaviconUrl,
                addressBarSearchEngineId = activeState.addressBarSearchEngineId,
                isAddressBarSearchQuery = activeState.isAddressBarSearchQuery,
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
            onSwipeToAdjacentTab = if (activeState.swipeAddressBarToSwitchTabsEnabled) {
                viewModel::onSwitchToAdjacentTab
            } else {
                null
            },
            scrollBehavior = scrollBehavior,
            progressStateFlow = viewModel.activeProgressState,
            activeSheetOriginProvider = { activeSheetOrigin },
            sheetMorphProgressProvider = { sheetMorphProgress.floatValue },
            voiceStatus = voiceController.status,
            voiceRmsLevelFlow = voiceController.rmsLevelFlow,
            voiceHasPartialTranscript = voiceController.hasPartialTranscript,
            onStopVoiceSearch = voiceController.stopVoiceSearch,
            onCancelVoiceSearch = voiceController.cancelVoiceSearch,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        InlineVoiceSearchErrorOverlay(
            controller = voiceController,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        SearchCommitOverlayLayer(
            activeState = activeState,
            progressStateFlow = viewModel.activeProgressState,
            commitCoordinator = commitCoordinator,
            isTwoButtonMode = isTabSwitcherOpen || !activeState.hasOpenTabs,
            onVoiceSearchClick = voiceController.startVoiceSearch,
            onCommitTransitionStarted = { onSearchCommitActiveChanged(true) },
            onSheetMorphStateChanged = { origin, progress ->
                if (activeSheetOrigin != origin) {
                    activeSheetOrigin = origin
                }
                sheetMorphProgress.floatValue = progress
            },
            scrimColor = if (isColdLaunchSearchGlowActive) {
                Color.Black.copy(alpha = 0.24f)
            } else {
                LoreFloatingSheetScrimColor
            },
            startExpanded = isColdLaunchSearchGlowActive,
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
                if (viewModel.onCopyCurrentUrl()) {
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
            onOpenSettings = {
                viewModel.onDismissPageOptions()
                onOpenSettings()
            },
            siteSecurityInfo = siteSecurityInfo,
            onOpenSiteSecurity = viewModel.siteSecurityCoordinator::openSheet,
            onOpenTranslatePage = viewModel.translationCoordinator::openSheet,
            onOpenDownloads = {
                viewModel.onDismissPageOptions()
                onOpenDownloads()
            },
            onZoomIn = viewModel::onZoomIn,
            onZoomOut = viewModel::onZoomOut,
            onResetZoom = viewModel::onResetZoom,
            extensionsStateFlow = viewModel.pageOptionsExtensionsState,
            onEnsureExtensionCatalogLoaded = viewModel::onEnsureExtensionCatalogLoaded,
            onTriggerExtensionAction = { extId, isPageAction ->
                viewModel.onDismissPageOptions()
                viewModel.onTriggerExtensionAction(extId, isPageAction)
            },
            onOpenInstalledExtension = { extId ->
                viewModel.onDismissPageOptions()
                onOpenInstalledExtension(extId)
            },
            onOpenExtensionDetails = { extId ->
                viewModel.onDismissPageOptions()
                onOpenExtensionDetails(extId)
            },
            onQuickInstallExtension = { ext ->
                viewModel.onDismissPageOptions()
                viewModel.onQuickInstallExtension(ext)
            },
            onOpenManageExtensions = {
                viewModel.onDismissPageOptions()
                onOpenExtensions()
            },
            onOpenDiscoverExtensions = { url ->
                viewModel.onDismissPageOptions()
                onOpenUrlInNewTab(url)
            },
        )

        if (isSiteSecurityOpen && siteSecurityInfo != null) {
            SiteSecuritySheet(
                securityInfo = siteSecurityInfo!!,
                permissions = sitePermissions,
                onDismiss = viewModel.siteSecurityCoordinator::dismissSheet,
                onToggleTrackingProtection = viewModel.siteSecurityCoordinator::toggleTrackingProtection,
                onToggleCookieBannerException = viewModel.siteSecurityCoordinator::toggleCookieBannerException,
                onUpdatePermission = viewModel.siteSecurityCoordinator::updatePermission,
                onClearSiteData = {
                    viewModel.siteSecurityCoordinator.clearSiteData {
                        scope.launch { onShowSnackbar(siteDataClearedMessage) }
                    }
                },
            )
        }

        contextMenuTarget?.let { target ->
            WebContextMenuSheet(
                target = target,
                onDismiss = viewModel.contextMenuCoordinator::dismiss,
                onOpenInNewTab = { url -> viewModel.contextMenuCoordinator.openInNewTab(url, isPrivate = false) },
                onOpenInPrivateTab = { url -> viewModel.contextMenuCoordinator.openInNewTab(url, isPrivate = true) },
                onCopyLink = { url ->
                    viewModel.contextMenuCoordinator.copyRawUrl(url)
                    scope.launch { onShowSnackbar(copiedUrlMessage) }
                },
                onCopyCleanLink = { url ->
                    viewModel.contextMenuCoordinator.copyCleanUrl(url)
                    scope.launch { onShowSnackbar(copiedCleanUrlMessage) }
                },
                onShareLink = { url ->
                    viewModel.contextMenuCoordinator.dismiss()
                    sharePageLink(context, target.linkText ?: target.titleOrAlt.orEmpty(), url)
                },
                onDownloadUrl = { url -> viewModel.contextMenuCoordinator.downloadUrl(url, target.isPrivate) },
                onCopyImageLocation = { url ->
                    viewModel.contextMenuCoordinator.copyRawUrl(url)
                    scope.launch { onShowSnackbar(copiedImageLocationMessage) }
                },
            )
        }

        if (isTranslateSheetOpen) {
            TranslatePageSheet(
                state = translationState,
                isPrivate = activeState.session.isPrivate,
                onDismiss = viewModel.translationCoordinator::dismissSheet,
                onTranslate = viewModel.translationCoordinator::translate,
                onRestoreOriginal = viewModel.translationCoordinator::restoreOriginal,
                onToggleNeverTranslateSite = viewModel.translationCoordinator::setNeverTranslateSite,
            )
        }
    }
}
