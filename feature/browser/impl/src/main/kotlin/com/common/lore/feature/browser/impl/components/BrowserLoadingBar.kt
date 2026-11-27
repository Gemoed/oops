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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

/**
 * Animated loading progress indicator displayed on top of [BrowserBottomBar] while a page loads.
 * Smoothly interpolates discrete GeckoView progress updates via [animateFloatAsState] with
 * [ProgressIndicatorDefaults.ProgressAnimationSpec], and falls back to an indeterminate
 * indicator before the first progress tick arrives.
 */
@Composable
internal fun BrowserLoadingBar(
    isLoading: Boolean,
    progress: Int,
    isPrivate: Boolean = false,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = isLoading,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val indicatorColor = if (isPrivate) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.primary
        }

        if (progress in 1..99) {
            val animatedProgress by animateFloatAsState(
                targetValue = progress / 100f,
                animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                label = "browser_loading_progress",
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = indicatorColor,
                trackColor = Color.Transparent,
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = indicatorColor,
                trackColor = Color.Transparent,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun BrowserLoadingBarPreview() {
    LoreTheme {
        BrowserLoadingBar(
            isLoading = true,
            progress = 55,
            isPrivate = false,
        )
    }
}

@ThemePreviews
@Composable
private fun BrowserLoadingBarPrivatePreview() {
    LoreTheme {
        BrowserLoadingBar(
            isLoading = true,
            progress = 0,
            isPrivate = true,
        )
    }
}
