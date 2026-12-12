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
package com.common.oops.core.ui.search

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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.ui.collectSliceWithLifecycle
import kotlinx.coroutines.flow.StateFlow

private val LoadingBarHeight = 3.dp

/**
 * Leaf composable observing only [ActiveTabProgressState.isLoading] and
 * [ActiveTabProgressState.progress] so parent chrome never recomposes on progress ticks.
 */
@Composable
fun BrowserLoadingBar(
    progressStateFlow: StateFlow<ActiveTabProgressState>?,
    isPrivate: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    if (progressStateFlow == null) return
    val isLoading by progressStateFlow.collectSliceWithLifecycle { it.isLoading }
    val progress by progressStateFlow.collectSliceWithLifecycle { it.progress }
    BrowserLoadingBar(
        isLoading = enabled && isLoading,
        progress = progress,
        isPrivate = isPrivate,
        modifier = modifier,
    )
}

@Composable
fun BrowserLoadingBar(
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
        val colorScheme = MaterialTheme.colorScheme
        val gradientColors = if (isPrivate) {
            listOf(
                colorScheme.tertiary.copy(alpha = 0.85f),
                colorScheme.tertiary,
                colorScheme.secondary,
            )
        } else {
            listOf(
                colorScheme.primary.copy(alpha = 0.85f),
                colorScheme.primary,
                colorScheme.tertiary,
            )
        }
        val indicatorModifier = Modifier
            .fillMaxWidth()
            .height(LoadingBarHeight)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithCache {
                val brush = Brush.horizontalGradient(colors = gradientColors)
                onDrawWithContent {
                    drawContent()
                    drawRect(
                        brush = brush,
                        blendMode = BlendMode.SrcIn,
                    )
                }
            }

        if (progress in 1..99) {
            val animatedProgress by animateFloatAsState(
                targetValue = progress / 100f,
                animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                label = "browser_loading_progress",
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = indicatorModifier,
                color = Color.White,
                trackColor = Color.Transparent,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        } else {
            LinearProgressIndicator(
                modifier = indicatorModifier,
                color = Color.White,
                trackColor = Color.Transparent,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun BrowserLoadingBarPreview() {
    OopsTheme {
        BrowserLoadingBar(
            isLoading = true,
            progress = 55,
            isPrivate = false,
        )
    }
}
