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
package com.common.lore.feature.browser.impl.navigation

import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.common.lore.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.lore.feature.browser.api.BrowserNavKey
import com.common.lore.feature.browser.impl.BrowserRoute
import com.common.lore.feature.browser.impl.BrowserViewModel
import com.common.lore.feature.browser.impl.components.PostSplashEntryMode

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
    sharedViewModel: BrowserViewModel? = null,
) {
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
