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

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.LruCache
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.ui.OopsMotion
import com.common.oops.core.ui.collectSliceWithLifecycle
import com.common.oops.core.ui.rememberAreAnimationsEnabled
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

private const val GLOW_SWEEP_PERIOD_MS = 2200

private val StandardLoadingGlowColors = intArrayOf(
    Color(0xFFFFB74D).toArgb(),
    Color(0xFFF06292).toArgb(),
    Color(0xFF7C8BFF).toArgb(),
    Color(0xFF26C6DA).toArgb(),
    Color(0xFF66BB6A).toArgb(),
    Color(0xFFFFB74D).toArgb(),
)

private val PrivateLoadingGlowColors = intArrayOf(
    Color(0xFFCE93D8).toArgb(),
    Color(0xFF7E57C2).toArgb(),
    Color(0xFF64B5F6).toArgb(),
    Color(0xFFF48FB1).toArgb(),
    Color(0xFFCE93D8).toArgb(),
)

/**
 * Leaf composable observing only [ActiveTabProgressState.isLoading] and rendering a moving
 * iridescent perimeter glow inside the search pill while a page is loading, fading away cleanly
 * once loading finishes.
 */
@Composable
fun SearchPillLoadingGlow(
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchPillLoadingGlowEffect(
    isLoading: Boolean,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
    initialAlpha: Float = 0f,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val glowAlpha = remember { Animatable(if (isLoading) initialAlpha else 0f) }
    val glowFadeInSpec = OopsMotion.expressive.fastEffectsSpec<Float>()
    val glowFadeOutSpec = OopsMotion.expressive.slowEffectsSpec<Float>()

    LaunchedEffect(isLoading, animationsEnabled) {
        val target = if (isLoading) 1f else 0f
        if (!animationsEnabled) {
            glowAlpha.snapTo(target)
        } else {
            glowAlpha.animateTo(
                targetValue = target,
                animationSpec = if (isLoading) glowFadeInSpec else glowFadeOutSpec,
            )
        }
    }

    val latestIsLoading by rememberUpdatedState(isLoading)
    val shouldRenderGlow by remember {
        derivedStateOf { latestIsLoading || glowAlpha.value > 0.001f }
    }
    if (!shouldRenderGlow) return

    val phaseState = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "search_pill_loading_glow")
        transition.animateFloat(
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
    } else {
        remember { mutableFloatStateOf(0.15f) }
    }

    SearchPillPerimeterGlowCanvas(
        isPrivate = isPrivate,
        alphaProvider = { glowAlpha.value },
        phaseProvider = { phaseState.value },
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
                val bitmapWidth = width.roundToInt()
                val bitmapHeight = height.roundToInt()

                val bloomMaskBitmap = if (bitmapWidth > 0 && bitmapHeight > 0) {
                    getOrRenderBlurredPillAlphaMask(
                        width = bitmapWidth,
                        height = bitmapHeight,
                        insetPx = bloomInsetPx,
                        cornerRadius = cornerRadius,
                        strokeWidthPx = bloomStrokePx,
                        blurRadiusPx = bloomBlurPx,
                    )
                } else {
                    null
                }
                val rimMaskBitmap = if (bitmapWidth > 0 && bitmapHeight > 0) {
                    getOrRenderBlurredPillAlphaMask(
                        width = bitmapWidth,
                        height = bitmapHeight,
                        insetPx = rimInsetPx,
                        cornerRadius = cornerRadius,
                        strokeWidthPx = rimStrokePx,
                        blurRadiusPx = rimBlurPx,
                    )
                } else {
                    null
                }

                val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = bloomStrokePx
                    shader = sweepShader
                    if (bloomMaskBitmap == null) {
                        maskFilter = BlurMaskFilter(bloomBlurPx, BlurMaskFilter.Blur.NORMAL)
                    }
                }
                val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = rimStrokePx
                    shader = sweepShader
                    if (rimMaskBitmap == null) {
                        maskFilter = BlurMaskFilter(rimBlurPx, BlurMaskFilter.Blur.NORMAL)
                    }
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
                        if (bloomMaskBitmap != null) {
                            native.drawBitmap(bloomMaskBitmap, 0f, 0f, bloomPaint)
                        } else {
                            native.drawRoundRect(
                                bloomInsetPx,
                                bloomInsetPx,
                                width - bloomInsetPx,
                                height - bloomInsetPx,
                                cornerRadius,
                                cornerRadius,
                                bloomPaint,
                            )
                        }

                        rimPaint.alpha = (alpha * 0.76f * 255f).roundToInt().coerceIn(0, 255)
                        if (rimMaskBitmap != null) {
                            native.drawBitmap(rimMaskBitmap, 0f, 0f, rimPaint)
                        } else {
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
                }
            },
    )
}

private data class PillMaskKey(
    val width: Int,
    val height: Int,
    val insetBits: Int,
    val cornerRadiusBits: Int,
    val strokeWidthBits: Int,
    val blurRadiusBits: Int,
)

private val PillAlphaMaskCache = object : LruCache<PillMaskKey, Bitmap>(6) {}

private fun getOrRenderBlurredPillAlphaMask(
    width: Int,
    height: Int,
    insetPx: Float,
    cornerRadius: Float,
    strokeWidthPx: Float,
    blurRadiusPx: Float,
): Bitmap? {
    val key = PillMaskKey(
        width = width,
        height = height,
        insetBits = insetPx.toRawBits(),
        cornerRadiusBits = cornerRadius.toRawBits(),
        strokeWidthBits = strokeWidthPx.toRawBits(),
        blurRadiusBits = blurRadiusPx.toRawBits(),
    )
    PillAlphaMaskCache.get(key)?.let { cached ->
        if (!cached.isRecycled) return cached
    }
    val created = renderBlurredPillAlphaMask(
        width = width,
        height = height,
        insetPx = insetPx,
        cornerRadius = cornerRadius,
        strokeWidthPx = strokeWidthPx,
        blurRadiusPx = blurRadiusPx,
    ) ?: return null
    PillAlphaMaskCache.put(key, created)
    return created
}

private fun renderBlurredPillAlphaMask(
    width: Int,
    height: Int,
    insetPx: Float,
    cornerRadius: Float,
    strokeWidthPx: Float,
    blurRadiusPx: Float,
): Bitmap? = runCatching {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
        maskFilter = BlurMaskFilter(blurRadiusPx, BlurMaskFilter.Blur.NORMAL)
    }
    Canvas(bitmap).drawRoundRect(
        insetPx,
        insetPx,
        width.toFloat() - insetPx,
        height.toFloat() - insetPx,
        cornerRadius,
        cornerRadius,
        maskPaint,
    )
    bitmap.prepareToDraw()
    bitmap
}.getOrNull()

@ThemePreviews
@Composable
private fun SearchPillLoadingGlowPreview() {
    OopsTheme {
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
