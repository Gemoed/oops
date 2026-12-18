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
package com.common.oops.feature.downloads.impl.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.material3.MotionScheme
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import com.common.oops.core.designsystem.theme.OopsStandardMotionScheme
import com.common.oops.core.ui.OopsMotion
import com.common.oops.feature.downloads.api.DownloadsNavKey
import com.common.oops.feature.downloads.impl.DownloadsRoute

/**
 * Registers the Downloads destination in Navigation 3's [EntryProviderScope].
 */
fun EntryProviderScope<NavKey>.downloadsEntry(
    onNavigateBack: () -> Unit,
    onOpenSourcePage: (String) -> Unit = {},
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
    motionScheme: MotionScheme = OopsStandardMotionScheme,
) {
    val popSpec: () -> ContentTransform = {
        OopsMotion.horizontalPopTransitionSpec(motionScheme)
    }
    val pushSpec: () -> ContentTransform = {
        OopsMotion.horizontalPushTransitionSpec(motionScheme)
    }
    entry<DownloadsNavKey>(
        metadata = NavDisplay.transitionSpec { pushSpec() } +
            NavDisplay.popTransitionSpec { popSpec() } +
            NavDisplay.predictivePopTransitionSpec { _ -> popSpec() },
    ) {
        DownloadsRoute(
            onNavigateBack = onNavigateBack,
            onOpenSourcePage = onOpenSourcePage,
            onShowSnackbar = onShowSnackbar,
        )
    }
}
