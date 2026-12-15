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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.common.oops.core.ui.OopsMotion
import com.common.oops.core.ui.collectSliceWithLifecycle
import kotlinx.coroutines.flow.StateFlow

private val LoadingBarHeight = 3.dp

@Immutable
private data class LoadingBarSlice(
    val isLoading: Boolean,
    val progress: Int,
)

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
    val slice by progressStateFlow.collectSliceWithLifecycle { state ->
        LoadingBarSlice(
            isLoading = enabled && state.isLoading,
            progress = state.progress,
        )
    }
    BrowserLoadingBar(
        isLoading = slice.isLoading,
        progress = slice.progress,
        isPrivate = isPrivate,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowserLoadingBar(
    isLoading: Boolean,
    progress: Int,
    isPrivate: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val effectsSpec = OopsMotion.standard.fastEffectsSpec<Float>()
    AnimatedVisibility(
        visible = isLoading,
        enter = fadeIn(animationSpec = effectsSpec),
        exit = fadeOut(animationSpec = effectsSpec),
        modifier = modifier,
    ) {
        val colorScheme = MaterialTheme.colorScheme
        val gradientColors = remember(isPrivate, colorScheme) {
            if (isPrivate) {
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
