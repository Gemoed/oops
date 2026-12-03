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

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.lore.feature.tabs.api.ArchivedTabsNavKey
import com.common.lore.feature.tabs.api.TabsNavKey
import com.common.lore.feature.tabs.impl.ArchivedTabsRoute
import com.common.lore.feature.tabs.impl.TabsRoute

/**
 * Registers the multi-tab switcher sheet and archived tabs manager in Navigation 3's
 * [EntryProviderScope] with spatial crossfade transitions synchronized with `BrowserScreen`.
 */
fun EntryProviderScope<NavKey>.tabsEntry(
    onOpenArchivedTabs: () -> Unit,
    onDismiss: () -> Unit,
    onDismissToActiveTab: () -> Unit,
    onShowUndoSnackbar: suspend (message: String, actionLabel: String) -> Boolean,
    shouldSkipPopTransition: () -> Boolean = { false },
) {
    val popSpec: () -> ContentTransform = {
        if (shouldSkipPopTransition()) {
            EnterTransition.None togetherWith ExitTransition.None
        } else {
            ContentTransform(
                targetContentEnter = EnterTransition.None,
                initialContentExit = fadeOut(
                    animationSpec = tween(
                        durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                        easing = BrowserStandardEasing,
                    ),
                ),
                targetContentZIndex = -1f,
            )
        }
    }
    entry<TabsNavKey>(
        metadata = NavDisplay.transitionSpec {
            ContentTransform(
                targetContentEnter = fadeIn(
                    animationSpec = tween(
                        durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                        easing = BrowserStandardEasing,
                    ),
                ),
                initialContentExit = fadeOut(
                    animationSpec = tween(
                        durationMillis = 1,
                        delayMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS - 1,
                    ),
                ),
                targetContentZIndex = 1f,
            )
        } + NavDisplay.popTransitionSpec {
            popSpec()
        } + NavDisplay.predictivePopTransitionSpec { _ ->
            popSpec()
        },
    ) {
        CompositionLocalProvider(
            LocalBrowserNavAnimatedVisibilityScope provides LocalNavAnimatedContentScope.current,
        ) {
            TabsRoute(
                onOpenArchivedTabs = onOpenArchivedTabs,
                onDismiss = onDismiss,
                onShowUndoSnackbar = onShowUndoSnackbar,
            )
        }
    }

    entry<ArchivedTabsNavKey> {
        ArchivedTabsRoute(
            onNavigateBack = onDismiss,
            onTabRestored = onDismissToActiveTab,
        )
    }
}
