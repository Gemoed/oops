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
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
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
        val feedback = state.feedback
        val hasFeedbackLifecycle = feedback.phase != com.common.oops.core.model.browser.NavigationPhase.Idle
        val visible = if (hasFeedbackLifecycle) {
            feedback.showLoadingIndicator && !feedback.suppressIndicatorForSubFrame
        } else {
            state.isLoading
        }
        LoadingBarSlice(
            isLoading = enabled && visible,
            progress = if (hasFeedbackLifecycle) feedback.progress else state.progress,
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
        val isDeterminate = progress in 1..99
        val animatedProgressState = if (isDeterminate) {
            animateFloatAsState(
                targetValue = progress / 100f,
                animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                label = "browser_loading_progress",
            )
        } else {
            null
        }
        val indeterminatePhaseState = if (!isDeterminate) {
            val transition = rememberInfiniteTransition(label = "browser_loading_indeterminate")
            transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = INDETERMINATE_DURATION_MS,
                        easing = LinearEasing,
                    ),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "browser_loading_indeterminate_phase",
            )
        } else {
            null
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(LoadingBarHeight)
                .clipToBounds()
                .drawWithCache {
                    val brush = Brush.horizontalGradient(colors = gradientColors)
                    val strokePx = size.height
                    val halfStroke = strokePx * 0.5f
                    val cy = size.height * 0.5f
                    onDrawBehind {
                        val width = size.width
                        if (width <= 0f || strokePx <= 0f) return@onDrawBehind
                        if (animatedProgressState != null) {
                            val fraction = animatedProgressState.value.coerceIn(0f, 1f)
                            if (fraction > 0f) {
                                val startX = halfStroke
                                val endX = (width * fraction - halfStroke).coerceAtLeast(startX)
                                drawLine(
                                    brush = brush,
                                    start = Offset(startX, cy),
                                    end = Offset(endX, cy),
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round,
                                )
                            }
                        } else if (indeterminatePhaseState != null) {
                            val t = indeterminatePhaseState.value
                            drawGradientIndicatorSegment(
                                brush = brush,
                                width = width,
                                cy = cy,
                                strokePx = strokePx,
                                startFraction = FirstLineTailEasing.transform(
                                    ((t - 0.185f) / 0.47f).coerceIn(0f, 1f),
                                ),
                                endFraction = FirstLineHeadEasing.transform(
                                    (t / 0.417f).coerceIn(0f, 1f),
                                ),
                            )
                            drawGradientIndicatorSegment(
                                brush = brush,
                                width = width,
                                cy = cy,
                                strokePx = strokePx,
                                startFraction = SecondLineTailEasing.transform(
                                    ((t - 0.704f) / 0.296f).coerceIn(0f, 1f),
                                ),
                                endFraction = SecondLineHeadEasing.transform(
                                    ((t - 0.556f) / 0.296f).coerceIn(0f, 1f),
                                ),
                            )
                        }
                    }
                },
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGradientIndicatorSegment(
    brush: Brush,
    width: Float,
    cy: Float,
    strokePx: Float,
    startFraction: Float,
    endFraction: Float,
) {
    if (endFraction - startFraction <= 0.001f) return
    val halfStroke = strokePx * 0.5f
    val rawStart = width * startFraction + halfStroke
    val rawEnd = (width * endFraction - halfStroke).coerceAtLeast(rawStart)
    drawLine(
        brush = brush,
        start = Offset(rawStart, cy),
        end = Offset(rawEnd, cy),
        strokeWidth = strokePx,
        cap = StrokeCap.Round,
    )
}

private const val INDETERMINATE_DURATION_MS = 1800
private val FirstLineHeadEasing = CubicBezierEasing(0.2f, 0f, 0.8f, 1f)
private val FirstLineTailEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
private val SecondLineHeadEasing = CubicBezierEasing(0f, 0f, 0.65f, 1f)
private val SecondLineTailEasing = CubicBezierEasing(0.1f, 0f, 0.45f, 1f)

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
