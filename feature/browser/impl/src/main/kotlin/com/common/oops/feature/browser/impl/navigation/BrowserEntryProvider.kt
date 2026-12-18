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
package com.common.oops.feature.browser.impl.navigation

import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.common.oops.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.oops.feature.browser.api.BrowserChromeBridge
import com.common.oops.feature.browser.api.BrowserNavKey
import com.common.oops.feature.browser.api.PostSplashEntryMode
import com.common.oops.feature.browser.impl.BrowserRoute
import com.common.oops.feature.browser.impl.BrowserUiState
import com.common.oops.feature.browser.impl.BrowserViewModel
import com.common.oops.feature.browser.impl.components.BrowserPersistentChromeHost
import com.common.oops.feature.browser.impl.components.PostSplashEntryOverlay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Stable
private class ViewModelBrowserChromeBridge(
    internal val viewModel: BrowserViewModel,
) : BrowserChromeBridge {
    private val _isSearchCommitActive = MutableStateFlow(false)
    private var isSearchCommitActiveSnapshot by mutableStateOf(false)

    override val isFullscreen: Flow<Boolean> = viewModel.uiState
        .map { (it as? BrowserUiState.Active)?.session?.isFullscreen == true }
        .distinctUntilChanged()

    override val scrollToHideToolbarEnabled: Flow<Boolean> = viewModel.uiState
        .map { (it as? BrowserUiState.Active)?.scrollToHideToolbarEnabled == true }
        .distinctUntilChanged()

    override val isSearchSheetOpen: Flow<Boolean> = viewModel.uiState
        .map { (it as? BrowserUiState.Active)?.searchSheet != null }
        .distinctUntilChanged()

    override val isSearchCommitActive: Flow<Boolean> = _isSearchCommitActive.asStateFlow()

    override val hasOpenTabs: Flow<Boolean> = viewModel.uiState
        .map { (it as? BrowserUiState.Active)?.hasOpenTabs == true }
        .distinctUntilChanged()

    override val isPrivateSheetOpen: Flow<Boolean> = viewModel.uiState
        .map { (it as? BrowserUiState.Active)?.searchSheet?.isPrivate == true }
        .distinctUntilChanged()

    override val hasPrivateTabs: Flow<Boolean> = viewModel.uiState
        .map { state ->
            (state as? BrowserUiState.Active)?.tabPreviews?.any { it.isPrivate } == true
        }
        .distinctUntilChanged()

    override val isActiveTabPrivate: Flow<Boolean> = viewModel.uiState
        .map { (it as? BrowserUiState.Active)?.session?.isPrivate == true }
        .distinctUntilChanged()

    override val hasOpenTabsNow: Boolean
        get() = (viewModel.uiState.value as? BrowserUiState.Active)?.hasOpenTabs == true

    override val isSearchCommitActiveNow: Boolean
        get() = isSearchCommitActiveSnapshot

    override val isPrivateSheetOpenNow: Boolean
        get() = (viewModel.uiState.value as? BrowserUiState.Active)?.searchSheet?.isPrivate == true

    override val isActiveTabPrivateNow: Boolean
        get() = (viewModel.uiState.value as? BrowserUiState.Active)?.session?.isPrivate == true

    override val hasPrivateTabsNow: Boolean
        get() = (viewModel.uiState.value as? BrowserUiState.Active)
            ?.tabPreviews
            ?.any { it.isPrivate } == true

    internal fun setSearchCommitActive(active: Boolean) {
        isSearchCommitActiveSnapshot = active
        _isSearchCommitActive.value = active
    }

    override fun prepareColdLaunchSearchSheetIfNeeded(shouldAutoOpen: Boolean) {
        viewModel.prepareColdLaunchSearchSheetIfNeeded(shouldAutoOpen = shouldAutoOpen)
    }

    override fun dismissSearchSheet() {
        viewModel.onDismissSearchSheet()
    }
}

/**
 * Provides a scoped [BrowserChromeBridge] backed by `:feature:browser:impl`'s [BrowserViewModel]
 * without exposing ViewModel or UI-state types outside `:feature:browser:impl`.
 */
@Composable
fun rememberBrowserChromeBridge(): BrowserChromeBridge {
    val viewModel: BrowserViewModel = hiltViewModel()
    return remember(viewModel) { ViewModelBrowserChromeBridge(viewModel) }
}

/**
 * Renders the post-splash search glow overlay (when active) and persistent browser chrome
 * coordinates inside `:app` via [chromeBridge].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserChromeOverlay(
    chromeBridge: BrowserChromeBridge,
    postSplashEntryMode: PostSplashEntryMode,
    isBrowserRoute: Boolean,
    isTabSwitcherOpen: Boolean,
    scrollBehavior: BottomAppBarScrollBehavior?,
    onOpenTabs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenArchivedTabs: () -> Unit,
    onDismissTabSwitcherIfOpen: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenUrlInNewTab: (String) -> Unit = {},
    onShowSnackbar: suspend (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val bridgeImpl = chromeBridge as? ViewModelBrowserChromeBridge ?: return
    val viewModel = bridgeImpl.viewModel
    if (postSplashEntryMode == PostSplashEntryMode.AUTO_OPEN_SEARCH) {
        PostSplashEntryOverlay(
            mode = PostSplashEntryMode.AUTO_OPEN_SEARCH,
            onDirectLandingFinished = {},
        )
    }
    BrowserPersistentChromeHost(
        viewModel = viewModel,
        isBrowserRoute = isBrowserRoute,
        isTabSwitcherOpen = isTabSwitcherOpen,
        scrollBehavior = scrollBehavior,
        onOpenTabs = onOpenTabs,
        onOpenSettings = onOpenSettings,
        onOpenArchivedTabs = onOpenArchivedTabs,
        onDismissTabSwitcherIfOpen = onDismissTabSwitcherIfOpen,
        onSearchCommitActiveChanged = bridgeImpl::setSearchCommitActive,
        onOpenHistory = onOpenHistory,
        onOpenBookmarks = onOpenBookmarks,
        onOpenDownloads = onOpenDownloads,
        onOpenUrlInNewTab = onOpenUrlInNewTab,
        onShowSnackbar = onShowSnackbar,
        isColdLaunchSearchGlowActive = postSplashEntryMode == PostSplashEntryMode.AUTO_OPEN_SEARCH,
        modifier = modifier,
    )
}

/**
 * Registers the single-session browser screen in Navigation 3's [EntryProviderScope].
 */
@OptIn(ExperimentalMaterial3Api::class)
fun EntryProviderScope<NavKey>.browserEntry(
    onOpenTabs: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
    useExternalBottomChrome: Boolean = false,
    bottomBarScrollBehavior: BottomAppBarScrollBehavior? = null,
    postSplashEntryMode: PostSplashEntryMode = PostSplashEntryMode.NONE,
    onPostSplashEntryFinished: () -> Unit = {},
    chromeBridge: BrowserChromeBridge? = null,
) {
    val sharedViewModel = (chromeBridge as? ViewModelBrowserChromeBridge)?.viewModel
    entry<BrowserNavKey> {
        CompositionLocalProvider(
            LocalBrowserNavAnimatedVisibilityScope provides LocalNavAnimatedContentScope.current,
        ) {
            if (sharedViewModel != null) {
                BrowserRoute(
                    onOpenTabs = onOpenTabs,
                    onOpenHistory = onOpenHistory,
                    onOpenBookmarks = onOpenBookmarks,
                    onOpenSettings = onOpenSettings,
                    onShowSnackbar = { message -> onShowSnackbar(message, null) },
                    useExternalBottomChrome = useExternalBottomChrome,
                    bottomBarScrollBehavior = bottomBarScrollBehavior,
                    postSplashEntryMode = postSplashEntryMode,
                    onPostSplashEntryFinished = onPostSplashEntryFinished,
                    viewModel = sharedViewModel,
                )
            } else {
                BrowserRoute(
                    onOpenTabs = onOpenTabs,
                    onOpenHistory = onOpenHistory,
                    onOpenBookmarks = onOpenBookmarks,
                    onOpenSettings = onOpenSettings,
                    onShowSnackbar = { message -> onShowSnackbar(message, null) },
                    useExternalBottomChrome = useExternalBottomChrome,
                    bottomBarScrollBehavior = bottomBarScrollBehavior,
                    postSplashEntryMode = postSplashEntryMode,
                    onPostSplashEntryFinished = onPostSplashEntryFinished,
                )
            }
        }
    }
}
