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
package com.common.lore.feature.tabs.impl.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.common.lore.core.ui.BROWSER_SPATIAL_TRANSITION_DURATION_MS
import com.common.lore.core.ui.BrowserSpatialEaseOut
import com.common.lore.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.lore.feature.tabs.api.TabsNavKey
import com.common.lore.feature.tabs.impl.TabsRoute

/**
 * Registers the multi-tab switcher sheet in Navigation 3's [EntryProviderScope] with spatial
 * crossfade transitions synchronized with `BrowserScreen`'s shared viewport bounds.
 */
fun EntryProviderScope<NavKey>.tabsEntry(
    onDismiss: () -> Unit,
    onShowUndoSnackbar: suspend (message: String, actionLabel: String) -> Boolean,
) {
    entry<TabsNavKey>(
        metadata = NavDisplay.transitionSpec {
            fadeIn(
                animationSpec = tween(
                    durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                    easing = BrowserSpatialEaseOut,
                ),
            ) togetherWith fadeOut(
                animationSpec = tween(
                    durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                    easing = BrowserSpatialEaseOut,
                ),
            )
        } + NavDisplay.popTransitionSpec {
            fadeIn(
                animationSpec = tween(
                    durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                    easing = BrowserSpatialEaseOut,
                ),
            ) togetherWith fadeOut(
                animationSpec = tween(
                    durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                    easing = BrowserSpatialEaseOut,
                ),
            )
        } + NavDisplay.predictivePopTransitionSpec {
            fadeIn(
                animationSpec = tween(
                    durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                    easing = BrowserSpatialEaseOut,
                ),
            ) togetherWith fadeOut(
                animationSpec = tween(
                    durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                    easing = BrowserSpatialEaseOut,
                ),
            )
        },
    ) {
        CompositionLocalProvider(
            LocalBrowserNavAnimatedVisibilityScope provides LocalNavAnimatedContentScope.current,
        ) {
            TabsRoute(
                onDismiss = onDismiss,
                onShowUndoSnackbar = onShowUndoSnackbar,
            )
        }
    }
}
