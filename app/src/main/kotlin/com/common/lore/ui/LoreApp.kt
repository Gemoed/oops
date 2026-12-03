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
package com.common.lore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarDuration.Indefinite
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.common.lore.R
import com.common.lore.core.designsystem.component.fluid.LocalFluidBackdropController
import com.common.lore.core.designsystem.component.fluid.rememberFluidBackdropController
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.model.data.UserData
import com.common.lore.core.navigation.toKeyedEntries
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalBrowserSharedTransitionScope
import com.common.lore.core.ui.LocalSuppressBrowserSharedTransition
import com.common.lore.core.ui.LocalTranslucentBackdrop
import com.common.lore.core.ui.captureTranslucentBackdrop
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.core.ui.rememberTranslucentBackdropState
import com.common.lore.feature.browser.api.BROWSER_BOTTOM_BAR_HEIGHT_DP
import com.common.lore.feature.browser.api.BrowserNavKey
import com.common.lore.feature.browser.api.PostSplashEntryMode
import com.common.lore.feature.browser.api.navigateToBrowser
import com.common.lore.feature.browser.impl.navigation.BrowserChromeOverlay
import com.common.lore.feature.browser.impl.navigation.browserEntry
import com.common.lore.feature.browser.impl.navigation.rememberBrowserChromeBridge
import com.common.lore.feature.downloads.api.DownloadsNavKey
import com.common.lore.feature.downloads.api.navigateToDownloads
import com.common.lore.feature.downloads.impl.navigation.downloadsEntry
import com.common.lore.feature.extensions.api.ExtensionsDestinationNavKey
import com.common.lore.feature.extensions.api.navigateToExtensionDetails
import com.common.lore.feature.extensions.api.navigateToExtensions
import com.common.lore.feature.extensions.api.navigateToInstalledExtension
import com.common.lore.feature.extensions.impl.navigation.extensionEntries
import com.common.lore.feature.history.api.BookmarksNavKey
import com.common.lore.feature.history.api.HistoryNavKey
import com.common.lore.feature.history.api.navigateToBookmarks
import com.common.lore.feature.history.api.navigateToHistory
import com.common.lore.feature.history.impl.navigation.historyEntries
import com.common.lore.feature.onboarding.impl.OnboardingRoute
import com.common.lore.feature.settings.api.SettingsDestinationNavKey
import com.common.lore.feature.settings.api.navigateToSettings
import com.common.lore.feature.settings.impl.components.prewarmSettingsBadgeColors
import com.common.lore.feature.settings.impl.navigation.settingsEntries
import com.common.lore.feature.tabs.api.ArchivedTabsNavKey
import com.common.lore.feature.tabs.api.TabsNavKey
import com.common.lore.feature.tabs.api.navigateToArchivedTabs
import com.common.lore.feature.tabs.api.navigateToTabs
import com.common.lore.feature.tabs.impl.navigation.tabsEntry
import com.common.lore.ui.extensions.ExtensionHostViewModel
import com.common.lore.ui.extensions.ExtensionOverlayHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext

/**
 * Returns `true` when [startupUserData] is loaded and the user has not completed or skipped
 * first-run onboarding yet.
 */
internal fun shouldShowOnboarding(startupUserData: UserData?): Boolean = startupUserData != null && !startupUserData.hasCompletedOnboarding

/**
 * Resolves the one-shot post-splash launch transition mode on cold start.
 */
internal fun resolveColdLaunchEntryMode(
    hasConsumedColdLaunch: Boolean,
    hasExternalViewIntentOnLaunch: Boolean,
    startupUserData: UserData?,
): PostSplashEntryMode? {
    if (hasConsumedColdLaunch || startupUserData == null) return null
    return when {
        hasExternalViewIntentOnLaunch -> PostSplashEntryMode.DIRECT_LANDING
        startupUserData.autoOpenKeyboardOnLaunch -> PostSplashEntryMode.AUTO_OPEN_SEARCH
        else -> PostSplashEntryMode.DIRECT_LANDING
    }
}

/**
 * Root Compose shell hosting Navigation 3 [NavDisplay] inside [SharedTransitionLayout] alongside
 * the persistent bottom chrome and shared new-tab search sheet overlay.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun LoreApp(
    appState: LoreAppState,
    modifier: Modifier = Modifier,
    externalLinkOpenedEvents: Flow<Unit> = emptyFlow(),
    privateScreenshotAttemptEvents: Flow<Unit> = emptyFlow(),
    onPrivateSurfaceVisibilityChanged: (Boolean) -> Unit = {},
    startupUserData: UserData? = null,
    hasExternalViewIntentOnLaunch: Boolean = false,
    pendingExternalUrl: String? = null,
    onConsumePendingExternalUrl: () -> String? = { null },
    onOpenPendingExternalUrl: (String) -> Unit = {},
) {
    LoreBackground(modifier = modifier) {
        val snackbarHostState = remember { SnackbarHostState() }
        val isOffline by appState.isOffline.collectAsStateWithLifecycle()
        val notConnectedMessage = stringResource(R.string.not_connected)
        val privateScreenshotBlockedMessage = stringResource(R.string.private_browsing_screenshot_blocked_snackbar)
        val chromeBridge = rememberBrowserChromeBridge()
        val extensionHostViewModel: ExtensionHostViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
        val isOnboardingVisible = shouldShowOnboarding(startupUserData)

        LaunchedEffect(Unit) {
            withContext(Dispatchers.Default) {
                prewarmSettingsBadgeColors()
            }
        }

        var hasConsumedColdLaunch by rememberSaveable { mutableStateOf(false) }
        var postSplashEntryMode by remember { mutableStateOf(PostSplashEntryMode.NONE) }
        LaunchedEffect(
            startupUserData,
            isOnboardingVisible,
            pendingExternalUrl,
            hasExternalViewIntentOnLaunch,
            hasConsumedColdLaunch,
        ) {
            if (startupUserData == null || isOnboardingVisible) return@LaunchedEffect
            val consumedPendingUrl = onConsumePendingExternalUrl()
            if (consumedPendingUrl != null) {
                hasConsumedColdLaunch = true
                postSplashEntryMode = PostSplashEntryMode.DIRECT_LANDING
                chromeBridge.prepareColdLaunchSearchSheetIfNeeded(shouldAutoOpen = false)
                onOpenPendingExternalUrl(consumedPendingUrl)
                return@LaunchedEffect
            }
            val resolvedColdLaunchMode = resolveColdLaunchEntryMode(
                hasConsumedColdLaunch = hasConsumedColdLaunch,
                hasExternalViewIntentOnLaunch = hasExternalViewIntentOnLaunch,
                startupUserData = startupUserData,
            )
            if (resolvedColdLaunchMode != null) {
                hasConsumedColdLaunch = true
                postSplashEntryMode = resolvedColdLaunchMode
                chromeBridge.prepareColdLaunchSearchSheetIfNeeded(
                    shouldAutoOpen = resolvedColdLaunchMode == PostSplashEntryMode.AUTO_OPEN_SEARCH,
                )
            }
        }

        val isFullscreen by chromeBridge.isFullscreen.collectAsStateWithLifecycle(initialValue = false)
        val scrollToHideEnabled by chromeBridge.scrollToHideToolbarEnabled.collectAsStateWithLifecycle(initialValue = true)
        val isSearchCommitActive by chromeBridge.isSearchCommitActive.collectAsStateWithLifecycle(initialValue = false)
        val hasOpenTabs by chromeBridge.hasOpenTabs.collectAsStateWithLifecycle(
            initialValue = chromeBridge.hasOpenTabsNow,
        )
        val animationsEnabled = rememberAreAnimationsEnabled()
        val fluidBackdropController = rememberFluidBackdropController(reducedMotion = !animationsEnabled)
        val translucentBackdropState = rememberTranslucentBackdropState()
        val lifecycleOwner = LocalLifecycleOwner.current
        var isLifecycleResumed by remember(lifecycleOwner) {
            mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, _ ->
                isLifecycleResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        val currentKey = appState.navigationState.currentKey
        val isSettingsKey = currentKey is SettingsDestinationNavKey || currentKey is ExtensionsDestinationNavKey
        val nonSettingsCurrentKey = appState.navigationState.currentSubStack
            .lastOrNull { it !is SettingsDestinationNavKey && it !is ExtensionsDestinationNavKey }
            ?: appState.navigationState.startKey
        val isBrowserRoute = nonSettingsCurrentKey == BrowserNavKey
        val isTabSwitcherRoute = nonSettingsCurrentKey == TabsNavKey
        val isFluidBackdropVisible = !isOnboardingVisible &&
            (isTabSwitcherRoute || (!hasOpenTabs && isBrowserRoute)) &&
            !isSettingsKey &&
            isLifecycleResumed
        SideEffect {
            fluidBackdropController.setSimulationActive(isFluidBackdropVisible)
            val isPrivateVisible = !isOnboardingVisible &&
                !isSettingsKey &&
                (
                    (isBrowserRoute && (chromeBridge.isPrivateSheetOpenNow || chromeBridge.isActiveTabPrivateNow)) ||
                        (isTabSwitcherRoute && (chromeBridge.isPrivateSheetOpenNow || chromeBridge.hasPrivateTabsNow))
                    )
            onPrivateSurfaceVisibilityChanged(isPrivateVisible)
        }
        val exitScrollBehavior = BottomAppBarDefaults.exitAlwaysScrollBehavior()
        val bottomBarScrollBehavior = remember(scrollToHideEnabled, exitScrollBehavior) {
            if (scrollToHideEnabled) exitScrollBehavior else null
        }

        LaunchedEffect(scrollToHideEnabled, isBrowserRoute, isFullscreen, isSettingsKey) {
            if (!scrollToHideEnabled || !isBrowserRoute || isFullscreen) {
                exitScrollBehavior.state.heightOffset = 0f
            }
        }

        LaunchedEffect(postSplashEntryMode, chromeBridge) {
            if (postSplashEntryMode == PostSplashEntryMode.AUTO_OPEN_SEARCH) {
                chromeBridge.isSearchSheetOpen.collect { isSearchSheetOpen ->
                    if (!isSearchSheetOpen) {
                        postSplashEntryMode = PostSplashEntryMode.NONE
                    }
                }
            }
        }

        LaunchedEffect(externalLinkOpenedEvents, appState, chromeBridge) {
            externalLinkOpenedEvents.collect {
                chromeBridge.dismissSearchSheet()
                if (postSplashEntryMode == PostSplashEntryMode.AUTO_OPEN_SEARCH) {
                    postSplashEntryMode = PostSplashEntryMode.NONE
                }
                if (appState.navigationState.currentKey != BrowserNavKey) {
                    appState.navigator.navigateToBrowser()
                }
            }
        }

        LaunchedEffect(isOffline) {
            if (isOffline) {
                snackbarHostState.showSnackbar(
                    message = notConnectedMessage,
                    duration = Indefinite,
                )
            }
        }

        LaunchedEffect(privateScreenshotAttemptEvents, privateScreenshotBlockedMessage) {
            privateScreenshotAttemptEvents.collect {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = privateScreenshotBlockedMessage,
                    duration = SnackbarDuration.Short,
                )
            }
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                val bottomClearance = if ((isBrowserRoute || isTabSwitcherRoute) && !isSettingsKey && !isFullscreen) {
                    BROWSER_BOTTOM_BAR_HEIGHT_DP.dp
                } else {
                    0.dp
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .safeDrawingPadding()
                        .padding(bottom = bottomClearance),
                )
            },
        ) { padding ->
            SharedTransitionLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                CompositionLocalProvider(
                    LocalBrowserSharedTransitionScope provides this,
                    LocalSuppressBrowserSharedTransition provides isSearchCommitActive,
                    LocalFluidBackdropController provides fluidBackdropController,
                    LocalTranslucentBackdrop provides translucentBackdropState,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val showSnackbar: suspend (String, String?) -> Boolean = remember(snackbarHostState) {
                            { message, actionLabel ->
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    message = message,
                                    actionLabel = actionLabel,
                                    withDismissAction = actionLabel != null,
                                    duration = SnackbarDuration.Short,
                                ) == SnackbarResult.ActionPerformed
                            }
                        }
                        val isDirectLanding = postSplashEntryMode == PostSplashEntryMode.DIRECT_LANDING
                        val entryProvider = remember(
                            appState,
                            showSnackbar,
                            bottomBarScrollBehavior,
                            isDirectLanding,
                            chromeBridge,
                        ) {
                            entryProvider<NavKey> {
                                browserEntry(
                                    onOpenTabs = { appState.navigator.navigateToTabs() },
                                    onOpenHistory = { appState.navigator.navigateToHistory() },
                                    onOpenBookmarks = { appState.navigator.navigateToBookmarks() },
                                    onOpenSettings = { appState.navigator.navigateToSettings() },
                                    onShowSnackbar = showSnackbar,
                                    useExternalBottomChrome = true,
                                    bottomBarScrollBehavior = bottomBarScrollBehavior,
                                    postSplashEntryMode = if (isDirectLanding) {
                                        PostSplashEntryMode.DIRECT_LANDING
                                    } else {
                                        PostSplashEntryMode.NONE
                                    },
                                    onPostSplashEntryFinished = {
                                        if (postSplashEntryMode == PostSplashEntryMode.DIRECT_LANDING) {
                                            postSplashEntryMode = PostSplashEntryMode.NONE
                                        }
                                    },
                                    chromeBridge = chromeBridge,
                                )
                                tabsEntry(
                                    onOpenArchivedTabs = { appState.navigator.navigateToArchivedTabs() },
                                    onDismiss = {
                                        val current = appState.navigationState.currentKey
                                        if (current == TabsNavKey || current == ArchivedTabsNavKey) {
                                            appState.navigator.goBack()
                                        }
                                    },
                                    onDismissToActiveTab = {
                                        while (appState.navigationState.currentKey == ArchivedTabsNavKey ||
                                            appState.navigationState.currentKey == TabsNavKey
                                        ) {
                                            appState.navigator.goBack()
                                        }
                                    },
                                    onShowUndoSnackbar = { message, actionLabel ->
                                        showSnackbar(message, actionLabel)
                                    },
                                    shouldSkipPopTransition = {
                                        !chromeBridge.hasOpenTabsNow || chromeBridge.isSearchCommitActiveNow
                                    },
                                )
                                historyEntries(
                                    onNavigateBack = {
                                        if (appState.navigationState.currentKey == HistoryNavKey ||
                                            appState.navigationState.currentKey == BookmarksNavKey
                                        ) {
                                            appState.navigator.goBack()
                                        }
                                    },
                                    onOpenUrl = {
                                        if (appState.navigationState.currentKey != BrowserNavKey) {
                                            appState.navigator.goBack()
                                        }
                                    },
                                    onShowSnackbar = showSnackbar,
                                )
                                downloadsEntry(
                                    onNavigateBack = {
                                        if (appState.navigationState.currentKey == DownloadsNavKey) {
                                            appState.navigator.goBack()
                                        }
                                    },
                                    onShowSnackbar = showSnackbar,
                                )
                                settingsEntries(
                                    onNavigateTo = appState.navigator::navigate,
                                    onNavigateBack = {
                                        if (appState.navigationState.currentKey != BrowserNavKey) {
                                            appState.navigator.goBack()
                                        }
                                    },
                                    onOpenUrlInNewTab = { url ->
                                        chromeBridge.dismissSearchSheet()
                                        extensionHostViewModel.openUrlInNewTab(url)
                                        appState.navigator.navigateToBrowser()
                                    },
                                    aboutLibrariesResId = com.common.lore.R.raw.aboutlibraries,
                                    onShowSnackbar = showSnackbar,
                                )
                                extensionEntries(
                                    navigator = appState.navigator,
                                    onOpenUrlInNewTab = { url ->
                                        chromeBridge.dismissSearchSheet()
                                        extensionHostViewModel.openUrlInNewTab(url)
                                        appState.navigator.navigateToBrowser()
                                    },
                                    onShowSnackbar = showSnackbar,
                                )
                            }
                        }

                        val keyedEntries = appState.navigationState.toKeyedEntries(entryProvider)
                        val baseEntries = remember(keyedEntries) {
                            keyedEntries
                                .filterNot { (key, _) ->
                                    key is SettingsDestinationNavKey || key is ExtensionsDestinationNavKey
                                }
                                .map { it.second }
                                .toMutableStateList()
                        }
                        val settingsEntries = remember(keyedEntries) {
                            keyedEntries
                                .filter { (key, _) ->
                                    key is SettingsDestinationNavKey || key is ExtensionsDestinationNavKey
                                }
                                .map { it.second }
                                .toMutableStateList()
                        }
                        val isSettingsOpen = settingsEntries.isNotEmpty()
                        var exitSettingsEntries by remember {
                            mutableStateOf<List<NavEntry<NavKey>>>(emptyList())
                        }
                        SideEffect {
                            if (isSettingsOpen) {
                                exitSettingsEntries = settingsEntries.toList()
                            }
                        }
                        val displayedSettingsEntries = if (isSettingsOpen) {
                            settingsEntries
                        } else {
                            exitSettingsEntries
                        }

                        val shouldCaptureBackdrop = !isOnboardingVisible &&
                            (isBrowserRoute || isTabSwitcherRoute) &&
                            !isSettingsOpen &&
                            !isFullscreen
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .captureTranslucentBackdrop(
                                    state = translucentBackdropState,
                                    enabled = shouldCaptureBackdrop,
                                ),
                        ) {
                            NavDisplay(
                                entries = baseEntries,
                                onBack = {
                                    if (!isSettingsOpen && appState.navigationState.currentKey != BrowserNavKey) {
                                        appState.navigator.goBack()
                                    }
                                },
                            )
                        }

                        BrowserChromeOverlay(
                            chromeBridge = chromeBridge,
                            postSplashEntryMode = postSplashEntryMode,
                            isBrowserRoute = isBrowserRoute,
                            isTabSwitcherOpen = isTabSwitcherRoute,
                            scrollBehavior = bottomBarScrollBehavior,
                            onOpenTabs = { appState.navigator.navigateToTabs() },
                            onOpenSettings = { appState.navigator.navigateToSettings() },
                            onDismissTabSwitcherIfOpen = {
                                if (appState.navigationState.currentKey == TabsNavKey) {
                                    appState.navigator.goBack()
                                }
                            },
                            onOpenHistory = { appState.navigator.navigateToHistory() },
                            onOpenBookmarks = { appState.navigator.navigateToBookmarks() },
                            onOpenDownloads = { appState.navigator.navigateToDownloads() },
                            onOpenExtensions = { appState.navigator.navigateToExtensions() },
                            onOpenInstalledExtension = { appState.navigator.navigateToInstalledExtension(it) },
                            onOpenExtensionDetails = { appState.navigator.navigateToExtensionDetails(it) },
                            onOpenUrlInNewTab = { url ->
                                chromeBridge.dismissSearchSheet()
                                extensionHostViewModel.openUrlInNewTab(url)
                                appState.navigator.navigateToBrowser()
                            },
                            onShowSnackbar = { message -> showSnackbar(message, null) },
                        )

                        AnimatedVisibility(
                            visible = isSettingsOpen && displayedSettingsEntries.isNotEmpty(),
                            enter = fadeIn(
                                animationSpec = tween(
                                    durationMillis = 155,
                                    easing = BrowserStandardEasing,
                                ),
                            ) + slideInVertically(
                                animationSpec = tween(
                                    durationMillis = 170,
                                    easing = BrowserStandardEasing,
                                ),
                            ) { fullHeight -> fullHeight / 14 },
                            exit = fadeOut(
                                animationSpec = tween(
                                    durationMillis = 140,
                                    easing = BrowserExitEasing,
                                ),
                            ) + slideOutVertically(
                                animationSpec = tween(
                                    durationMillis = 150,
                                    easing = BrowserExitEasing,
                                ),
                            ) { fullHeight -> fullHeight / 14 },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (displayedSettingsEntries.isNotEmpty()) {
                                BackHandler(enabled = isSettingsOpen && settingsEntries.size == 1) {
                                    appState.navigator.goBack()
                                }
                                LoreBackground(modifier = Modifier.fillMaxSize()) {
                                    NavDisplay(
                                        entries = displayedSettingsEntries,
                                        onBack = {
                                            if (appState.navigationState.currentKey != BrowserNavKey) {
                                                appState.navigator.goBack()
                                            }
                                        },
                                        transitionSpec = {
                                            (
                                                slideInHorizontally(
                                                    tween(180, easing = BrowserStandardEasing),
                                                ) { it / 4 } +
                                                    fadeIn(tween(150, easing = BrowserStandardEasing))
                                                ) togetherWith (
                                                slideOutHorizontally(
                                                    tween(180, easing = BrowserExitEasing),
                                                ) { -it / 6 } +
                                                    fadeOut(tween(120, easing = BrowserExitEasing))
                                                )
                                        },
                                        popTransitionSpec = {
                                            (
                                                slideInHorizontally(
                                                    tween(180, easing = BrowserStandardEasing),
                                                ) { -it / 6 } +
                                                    fadeIn(tween(150, easing = BrowserStandardEasing))
                                                ) togetherWith (
                                                slideOutHorizontally(
                                                    tween(180, easing = BrowserExitEasing),
                                                ) { it / 4 } +
                                                    fadeOut(tween(140, easing = BrowserExitEasing))
                                                )
                                        },
                                        predictivePopTransitionSpec = { _ ->
                                            (
                                                slideInHorizontally(
                                                    tween(180, easing = BrowserStandardEasing),
                                                ) { -it / 6 } +
                                                    fadeIn(tween(150, easing = BrowserStandardEasing))
                                                ) togetherWith (
                                                slideOutHorizontally(
                                                    tween(180, easing = BrowserExitEasing),
                                                ) { it / 4 } +
                                                    fadeOut(tween(140, easing = BrowserExitEasing))
                                                )
                                        },
                                    )
                                }
                            }
                        }

                        ExtensionOverlayHost(
                            navigator = appState.navigator,
                            currentKey = currentKey,
                            onDismissSearchSheet = chromeBridge::dismissSearchSheet,
                            viewModel = extensionHostViewModel,
                        )

                        AnimatedVisibility(
                            visible = isOnboardingVisible,
                            enter = fadeIn(animationSpec = tween(durationMillis = 150, easing = BrowserStandardEasing)),
                            exit = fadeOut(animationSpec = tween(durationMillis = 240, easing = BrowserExitEasing)),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            OnboardingRoute(modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}
