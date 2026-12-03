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
package com.common.lore.feature.browser.impl.components.chrome

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.collectSliceWithLifecycle
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

private const val GLOW_FADE_IN_MS = 180
private const val GLOW_FADE_OUT_MS = 380
private const val GLOW_SWEEP_PERIOD_MS = 2200

private val StandardLoadingGlowColors = intArrayOf(
    Color(0xFFFFB74D).toArgb(), // Warm amber-gold
    Color(0xFFF06292).toArgb(), // Soft rose
    Color(0xFF7C8BFF).toArgb(), // Periwinkle indigo
    Color(0xFF26C6DA).toArgb(), // Luminous cyan-teal
    Color(0xFF66BB6A).toArgb(), // Soft emerald
    Color(0xFFFFB74D).toArgb(), // Seamless loop wrap
)

private val PrivateLoadingGlowColors = intArrayOf(
    Color(0xFFCE93D8).toArgb(), // Soft orchid
    Color(0xFF7E57C2).toArgb(), // Deep violet
    Color(0xFF64B5F6).toArgb(), // Cool ice-blue
    Color(0xFFF48FB1).toArgb(), // Private rose
    Color(0xFFCE93D8).toArgb(), // Seamless loop wrap
)

/**
 * Leaf composable observing only [ActiveTabProgressState.isLoading] and rendering a moving
 * iridescent perimeter glow inside the search pill while a page is loading, fading away cleanly
 * once loading finishes.
 */
@Composable
internal fun SearchPillLoadingGlow(
    progressStateFlow: StateFlow<ActiveTabProgressState>?,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (progressStateFlow == null) return
    val isLoading by progressStateFlow.collectSliceWithLifecycle { it.isLoading }
    SearchPillLoadingGlowEffect(
        isLoading = enabled && isLoading,
        isPrivate = isPrivate,
        modifier = modifier,
    )
}

@Composable
internal fun SearchPillLoadingGlowEffect(
    isLoading: Boolean,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
    initialAlpha: Float = 0f,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val glowAlpha = remember { Animatable(if (isLoading) initialAlpha else 0f) }

    LaunchedEffect(isLoading, animationsEnabled) {
        val target = if (isLoading) 1f else 0f
        if (!animationsEnabled) {
            glowAlpha.snapTo(target)
        } else {
            glowAlpha.animateTo(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = if (isLoading) GLOW_FADE_IN_MS else GLOW_FADE_OUT_MS,
                    easing = BrowserStandardEasing,
                ),
            )
        }
    }

    if (!isLoading && glowAlpha.value <= 0.001f) return

    val sweepPhase = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "search_pill_loading_glow")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = GLOW_SWEEP_PERIOD_MS,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "search_pill_loading_glow_phase",
        )
        phase
    } else {
        0.15f
    }

    SearchPillPerimeterGlowCanvas(
        isPrivate = isPrivate,
        alphaProvider = { glowAlpha.value },
        phaseProvider = { sweepPhase },
        modifier = modifier,
    )
}

@Composable
private fun SearchPillPerimeterGlowCanvas(
    isPrivate: Boolean,
    alphaProvider: () -> Float,
    phaseProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val palette = if (isPrivate) PrivateLoadingGlowColors else StandardLoadingGlowColors
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(CircleShape)
            .drawWithCache {
                val width = size.width
                val height = size.height
                val cx = width * 0.5f
                val cy = height * 0.5f
                val cornerRadius = height * 0.5f

                val bloomStrokePx = 14.dp.toPx()
                val bloomBlurPx = 10.dp.toPx()
                val bloomInsetPx = 1.dp.toPx()

                val rimStrokePx = 1.75.dp.toPx()
                val rimBlurPx = 2.5.dp.toPx()
                val rimInsetPx = 0.75.dp.toPx()

                val shaderMatrix = Matrix()
                val sweepShader: Shader = SweepGradient(cx, cy, palette, null)

                val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = bloomStrokePx
                    shader = sweepShader
                    maskFilter = BlurMaskFilter(bloomBlurPx, BlurMaskFilter.Blur.NORMAL)
                }
                val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = rimStrokePx
                    shader = sweepShader
                    maskFilter = BlurMaskFilter(rimBlurPx, BlurMaskFilter.Blur.NORMAL)
                }

                onDrawBehind {
                    val alpha = alphaProvider().coerceIn(0f, 1f)
                    if (alpha <= 0.001f || width <= 0f || height <= 0f) return@onDrawBehind

                    val angle = phaseProvider() * 360f
                    shaderMatrix.setRotate(angle, cx, cy)
                    sweepShader.setLocalMatrix(shaderMatrix)

                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas

                        bloomPaint.alpha = (alpha * 0.52f * 255f).roundToInt().coerceIn(0, 255)
                        native.drawRoundRect(
                            bloomInsetPx,
                            bloomInsetPx,
                            width - bloomInsetPx,
                            height - bloomInsetPx,
                            cornerRadius,
                            cornerRadius,
                            bloomPaint,
                        )

                        rimPaint.alpha = (alpha * 0.76f * 255f).roundToInt().coerceIn(0, 255)
                        native.drawRoundRect(
                            rimInsetPx,
                            rimInsetPx,
                            width - rimInsetPx,
                            height - rimInsetPx,
                            cornerRadius,
                            cornerRadius,
                            rimPaint,
                        )
                    }
                }
            },
    )
}

@ThemePreviews
@Composable
private fun SearchPillLoadingGlowPreview() {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            SearchPillLoadingGlowEffect(
                isLoading = true,
                isPrivate = false,
                initialAlpha = 1f,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SearchPillLoadingGlowPrivatePreview() {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            SearchPillLoadingGlowEffect(
                isLoading = true,
                isPrivate = true,
                initialAlpha = 1f,
            )
        }
    }
}
