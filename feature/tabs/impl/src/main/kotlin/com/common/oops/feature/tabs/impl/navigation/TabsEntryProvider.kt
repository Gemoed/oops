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
package com.common.oops.feature.tabs.impl.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.common.oops.core.designsystem.theme.OopsExpressiveMotionScheme
import com.common.oops.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.oops.feature.tabs.api.TabsNavKey
import com.common.oops.feature.tabs.impl.TabsRoute

/**
 * Registers the multi-tab switcher sheet in Navigation 3's [EntryProviderScope] with spatial
 * crossfade transitions synchronized with `BrowserScreen`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun EntryProviderScope<NavKey>.tabsEntry(
    onOpenArchivedTabs: () -> Unit,
    onDismiss: () -> Unit,
    onShowUndoSnackbar: suspend (message: String, actionLabel: String) -> Boolean,
    shouldSkipPopTransition: () -> Boolean = { false },
    motionScheme: MotionScheme = OopsExpressiveMotionScheme,
) {
    val popSpec: () -> ContentTransform = {
        if (shouldSkipPopTransition()) {
            ContentTransform(
                targetContentEnter = EnterTransition.None,
                initialContentExit = ExitTransition.None,
                targetContentZIndex = 1f,
            )
        } else {
            ContentTransform(
                targetContentEnter = EnterTransition.None,
                initialContentExit = fadeOut(
                    animationSpec = motionScheme.fastEffectsSpec(),
                ),
                targetContentZIndex = -1f,
            )
        }
    }
    entry<TabsNavKey>(
        metadata = NavDisplay.transitionSpec {
            ContentTransform(
                targetContentEnter = fadeIn(
                    animationSpec = motionScheme.fastEffectsSpec(),
                ),
                initialContentExit = ExitTransition.KeepUntilTransitionsFinished,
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
}
