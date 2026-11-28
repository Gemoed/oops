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

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.common.lore.R
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.navigation.toEntries
import com.common.lore.core.ui.LocalBrowserSharedTransitionScope
import com.common.lore.feature.browser.api.BrowserNavKey
import com.common.lore.feature.browser.impl.BrowserPersistentChromeHost
import com.common.lore.feature.browser.impl.BrowserUiState
import com.common.lore.feature.browser.impl.BrowserViewModel
import com.common.lore.feature.browser.impl.components.BrowserBottomBarHeight
import com.common.lore.feature.browser.impl.navigation.browserEntry
import com.common.lore.feature.history.api.BookmarksNavKey
import com.common.lore.feature.history.api.HistoryNavKey
import com.common.lore.feature.history.impl.navigation.historyEntries
import com.common.lore.feature.settings.api.SettingsNavKey
import com.common.lore.feature.settings.impl.navigation.settingsEntries
import com.common.lore.feature.tabs.api.TabsNavKey
import com.common.lore.feature.tabs.impl.navigation.tabsEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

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
) {
    LoreBackground(modifier = modifier) {
        val snackbarHostState = remember { SnackbarHostState() }
        val isOffline by appState.isOffline.collectAsStateWithLifecycle()
        val notConnectedMessage = stringResource(R.string.not_connected)
        val browserViewModel: BrowserViewModel = hiltViewModel()
        val browserUiState by browserViewModel.uiState.collectAsStateWithLifecycle()
        val browserActiveState = browserUiState as? BrowserUiState.Active
        val currentKey = appState.navigationState.currentKey
        val isBrowserRoute = currentKey == BrowserNavKey
        val isTabSwitcherRoute = currentKey == TabsNavKey
        val isFullscreen = browserActiveState?.session?.isFullscreen == true
        val scrollToHideEnabled = browserActiveState?.scrollToHideToolbarEnabled == true
        val bottomBarScrollBehavior = if (scrollToHideEnabled) {
            BottomAppBarDefaults.exitAlwaysScrollBehavior()
        } else {
            null
        }

        LaunchedEffect(externalLinkOpenedEvents, appState) {
            externalLinkOpenedEvents.collect {
                if (appState.navigationState.currentKey != BrowserNavKey) {
                    appState.navigator.navigate(BrowserNavKey)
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

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                val bottomClearance = if ((isBrowserRoute || isTabSwitcherRoute) && !isFullscreen) {
                    BrowserBottomBarHeight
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
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val showSnackbar: suspend (String, String?) -> Boolean = { message, actionLabel ->
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = message,
                                actionLabel = actionLabel,
                                withDismissAction = actionLabel != null,
                                duration = SnackbarDuration.Short,
                            ) == SnackbarResult.ActionPerformed
                        }
                        val entryProvider = entryProvider<NavKey> {
                            browserEntry(
                                onOpenTabs = { appState.navigator.navigate(TabsNavKey) },
                                onOpenHistory = { appState.navigator.navigate(HistoryNavKey) },
                                onOpenBookmarks = { appState.navigator.navigate(BookmarksNavKey) },
                                onOpenSettings = { appState.navigator.navigate(SettingsNavKey) },
                                onShowSnackbar = showSnackbar,
                                useExternalBottomChrome = true,
                                bottomBarScrollBehavior = bottomBarScrollBehavior,
                                sharedViewModel = browserViewModel,
                            )
                            tabsEntry(
                                onDismiss = {
                                    if (appState.navigationState.currentKey == TabsNavKey) {
                                        appState.navigator.goBack()
                                    }
                                },
                                onShowUndoSnackbar = { message, actionLabel ->
                                    showSnackbar(message, actionLabel)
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
                            settingsEntries(
                                onNavigateTo = appState.navigator::navigate,
                                onNavigateBack = {
                                    if (appState.navigationState.currentKey != BrowserNavKey) {
                                        appState.navigator.goBack()
                                    }
                                },
                                onShowSnackbar = showSnackbar,
                            )
                        }

                        NavDisplay(
                            entries = appState.navigationState.toEntries(entryProvider),
                            onBack = {
                                if (appState.navigationState.currentKey != BrowserNavKey) {
                                    appState.navigator.goBack()
                                }
                            },
                        )

                        BrowserPersistentChromeHost(
                            viewModel = browserViewModel,
                            isBrowserRoute = isBrowserRoute,
                            isTabSwitcherOpen = isTabSwitcherRoute,
                            scrollBehavior = bottomBarScrollBehavior,
                            onOpenTabs = { appState.navigator.navigate(TabsNavKey) },
                            onOpenSettings = { appState.navigator.navigate(SettingsNavKey) },
                            onDismissTabSwitcherIfOpen = {
                                if (appState.navigationState.currentKey == TabsNavKey) {
                                    appState.navigator.goBack()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
