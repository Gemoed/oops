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

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val LUCENT_FROST_GRAIN_AGSL = """
float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
half4 main(float2 fragCoord) {
    float2 p1 = floor(fragCoord);
    float2 p2 = floor(fragCoord * 0.5);
    float n = mix(hash12(p1), hash12(p2 + 19.7), 0.42);
    float centered = n - 0.5;
    float shade = centered > 0.0 ? 1.0 : 0.0;
    float a = abs(centered) * 0.055;
    return half4(half3(shade * a), half(a));
}
"""

/**
 * Shared translucency, elevation, and hairline border tokens modeled after Nothing OS 5.0's
 * Lucent material: flat-planed true translucency with subtle frosted depth, uniform architectural
 * perimeter hairlines, and clean layered contrast without liquid-glass bevels or glossy sheens.
 */
internal object TranslucentSurfaceTokens {
    const val FLOATING_CONTROL_BLUR_DARK_ALPHA = 0.58f
    const val FLOATING_CONTROL_BLUR_LIGHT_ALPHA = 0.66f
    const val FLOATING_CONTROL_FALLBACK_DARK_ALPHA = 0.80f
    const val FLOATING_CONTROL_FALLBACK_LIGHT_ALPHA = 0.86f
    const val FLOATING_PRIMARY_CONTROL_BLUR_DARK_ALPHA = 0.76f
    const val FLOATING_PRIMARY_CONTROL_BLUR_LIGHT_ALPHA = 0.78f
    const val FLOATING_PRIMARY_CONTROL_FALLBACK_DARK_ALPHA = 0.88f
    const val FLOATING_PRIMARY_CONTROL_FALLBACK_LIGHT_ALPHA = 0.90f
    const val FLOATING_SHEET_BLUR_DARK_ALPHA = 0.68f
    const val FLOATING_SHEET_BLUR_LIGHT_ALPHA = 0.76f
    const val FLOATING_SHEET_FALLBACK_DARK_ALPHA = 0.84f
    const val FLOATING_SHEET_FALLBACK_LIGHT_ALPHA = 0.88f
    const val FLOATING_SHEET_ITEM_DARK_ALPHA = 0.74f
    const val FLOATING_SHEET_ITEM_LIGHT_ALPHA = 0.80f
    const val FLOATING_SHEET_SCRIM_ALPHA = 0.20f

    val BackdropBlurRadius = 24.dp
    val FloatingControlShadowElevation = 0.dp
    val FloatingSheetShadowElevation = 0.dp
    val HairlineBorderWidth = 0.9.dp

    fun floatingControlAlpha(
        isDarkSurface: Boolean,
        hasLiveBlur: Boolean = false,
    ): Float = when {
        hasLiveBlur && isDarkSurface -> FLOATING_CONTROL_BLUR_DARK_ALPHA
        hasLiveBlur -> FLOATING_CONTROL_BLUR_LIGHT_ALPHA
        isDarkSurface -> FLOATING_CONTROL_FALLBACK_DARK_ALPHA
        else -> FLOATING_CONTROL_FALLBACK_LIGHT_ALPHA
    }

    fun floatingPrimaryControlAlpha(
        isDarkSurface: Boolean,
        hasLiveBlur: Boolean = false,
    ): Float = when {
        hasLiveBlur && isDarkSurface -> FLOATING_PRIMARY_CONTROL_BLUR_DARK_ALPHA
        hasLiveBlur -> FLOATING_PRIMARY_CONTROL_BLUR_LIGHT_ALPHA
        isDarkSurface -> FLOATING_PRIMARY_CONTROL_FALLBACK_DARK_ALPHA
        else -> FLOATING_PRIMARY_CONTROL_FALLBACK_LIGHT_ALPHA
    }

    fun floatingSheetAlpha(
        isDarkSurface: Boolean,
        hasLiveBlur: Boolean = false,
    ): Float = when {
        hasLiveBlur && isDarkSurface -> FLOATING_SHEET_BLUR_DARK_ALPHA
        hasLiveBlur -> FLOATING_SHEET_BLUR_LIGHT_ALPHA
        isDarkSurface -> FLOATING_SHEET_FALLBACK_DARK_ALPHA
        else -> FLOATING_SHEET_FALLBACK_LIGHT_ALPHA
    }

    fun floatingSheetItemAlpha(isDarkSurface: Boolean): Float = if (isDarkSurface) FLOATING_SHEET_ITEM_DARK_ALPHA else FLOATING_SHEET_ITEM_LIGHT_ALPHA

    fun hairlineBorderColor(
        isDarkSurface: Boolean,
        accentTint: Color? = null,
    ): Color {
        val neutral = if (isDarkSurface) {
            Color.White.copy(alpha = 0.16f)
        } else {
            Color.Black.copy(alpha = 0.10f)
        }
        return if (accentTint != null) {
            lerp(neutral, accentTint.copy(alpha = if (isDarkSurface) 0.30f else 0.22f), 0.55f)
        } else {
            neutral
        }
    }

    fun primaryControlBorderColor(contentColor: Color): Color = contentColor.copy(alpha = 0.22f)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33LucentFrostGrain {
    @DoNotInline
    fun createBrush(): ShaderBrush? = runCatching {
        ShaderBrush(RuntimeShader(LUCENT_FROST_GRAIN_AGSL))
    }.getOrNull()
}

/**
 * Remembers an API 33+ AGSL micro-frost grain [ShaderBrush] for subtle tactile diffusion on
 * translucent planes, returning `null` in inspection mode or on older platform levels.
 */
@Composable
internal fun rememberLucentFrostGrainBrush(): ShaderBrush? {
    val isInspectionMode = LocalInspectionMode.current
    return remember(isInspectionMode) {
        if (!isInspectionMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Api33LucentFrostGrain.createBrush()
        } else {
            null
        }
    }
}

/**
 * Applies a subtle Phase-2/3 tactile press scale to floating translucent controls.
 */
@Composable
internal fun Modifier.translucentPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessMediumLow * 1.75f,
        ),
        label = "TranslucentControlPressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Applies a Nothing OS 5.0 Lucent-style translucent surface finish matching [shape]:
 * a flat neutral frosted veil, optional micro-frost grain, and a crisp uniform architectural
 * hairline perimeter border.
 */
internal fun Modifier.translucentSurfaceOverlay(
    shape: Shape,
    isDarkSurface: Boolean,
    borderColor: Color,
    borderWidth: Dp = TranslucentSurfaceTokens.HairlineBorderWidth,
    frostVeilScale: Float = 1f,
    frostGrainBrush: ShaderBrush? = null,
    overlayAlphaProvider: () -> Float = { 1f },
): Modifier = drawWithCache {
    val strokePx = borderWidth.toPx()
    val innerStrokePx = 0.5.dp.toPx()
    val outline = shape.createOutline(size, layoutDirection, this)
    val clip = Path().apply {
        when (outline) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
    }
    val frostVeilColor = neutralFrostVeilColor(
        isDarkSurface = isDarkSurface,
        frostVeilScale = frostVeilScale,
    )
    val innerEdgeColor = innerHairlineColor(isDarkSurface)

    onDrawWithContent {
        drawContent()
        val overlayAlpha = overlayAlphaProvider().coerceIn(0f, 1f)
        if (overlayAlpha <= 0.001f || size.width <= 0f || size.height <= 0f) return@onDrawWithContent

        clipPath(clip) {
            if (frostVeilColor.alpha > 0f) {
                drawRect(color = frostVeilColor, alpha = overlayAlpha)
            }
            if (frostGrainBrush != null) {
                drawRect(brush = frostGrainBrush, alpha = overlayAlpha)
            }
            when (outline) {
                is Outline.Rounded -> {
                    val rr = outline.roundRect
                    drawRoundedHairlineFrame(
                        topLeftX = rr.topLeftCornerRadius.x,
                        topLeftY = rr.topLeftCornerRadius.y,
                        strokePx = strokePx,
                        innerStrokePx = innerStrokePx,
                        borderColor = borderColor,
                        innerEdgeColor = innerEdgeColor,
                        borderAlpha = overlayAlpha,
                    )
                }

                is Outline.Rectangle,
                is Outline.Generic,
                -> {
                    drawPath(
                        path = clip,
                        color = borderColor,
                        alpha = overlayAlpha,
                        style = Stroke(width = strokePx * 2f),
                    )
                }
            }
        }
    }
}

/**
 * Dynamic corner-radius variant of [translucentSurfaceOverlay] for morphing rounded-rectangle
 * sheets where the corner radius animates per frame with zero per-frame allocations.
 */
internal fun Modifier.translucentDynamicRoundedOverlay(
    cornerRadiusProvider: () -> Float,
    isDarkSurface: Boolean,
    borderColor: Color,
    borderWidth: Dp = TranslucentSurfaceTokens.HairlineBorderWidth,
    frostVeilScale: Float = 1f,
    frostGrainBrush: ShaderBrush? = null,
    overlayAlphaProvider: () -> Float = { 1f },
): Modifier = drawWithContent {
    drawContent()
    val overlayAlpha = overlayAlphaProvider().coerceIn(0f, 1f)
    if (overlayAlpha <= 0.001f || size.width <= 0f || size.height <= 0f) return@drawWithContent

    val maxRadius = minOf(size.width, size.height) * 0.5f
    val radiusPx = cornerRadiusProvider().coerceIn(0f, maxRadius)
    drawTranslucentRoundedOverlay(
        radiusPx = radiusPx,
        strokePx = borderWidth.toPx(),
        isDarkSurface = isDarkSurface,
        borderColor = borderColor,
        frostVeilScale = frostVeilScale,
        frostGrainBrush = frostGrainBrush,
        overlayAlpha = overlayAlpha,
    )
}

internal fun DrawScope.drawTranslucentRoundedOverlay(
    radiusPx: Float,
    strokePx: Float,
    isDarkSurface: Boolean,
    borderColor: Color,
    frostVeilScale: Float = 1f,
    frostGrainBrush: ShaderBrush? = null,
    overlayAlpha: Float = 1f,
    borderAlpha: Float = overlayAlpha,
) {
    val corner = CornerRadius(radiusPx, radiusPx)
    val frostVeilColor = neutralFrostVeilColor(
        isDarkSurface = isDarkSurface,
        frostVeilScale = frostVeilScale,
    )
    if (frostVeilColor.alpha > 0f && overlayAlpha > 0.001f) {
        drawRoundRect(
            color = frostVeilColor,
            cornerRadius = corner,
            alpha = overlayAlpha,
        )
    }
    if (frostGrainBrush != null && overlayAlpha > 0.001f) {
        drawRoundRect(
            brush = frostGrainBrush,
            cornerRadius = corner,
            alpha = overlayAlpha,
        )
    }

    if (borderAlpha > 0.001f) {
        drawRoundedHairlineFrame(
            topLeftX = radiusPx,
            topLeftY = radiusPx,
            strokePx = strokePx,
            innerStrokePx = 0.5.dp.toPx(),
            borderColor = borderColor,
            innerEdgeColor = innerHairlineColor(isDarkSurface),
            borderAlpha = borderAlpha,
        )
    }
}

private fun DrawScope.drawRoundedHairlineFrame(
    topLeftX: Float,
    topLeftY: Float,
    strokePx: Float,
    innerStrokePx: Float,
    borderColor: Color,
    innerEdgeColor: Color,
    borderAlpha: Float,
) {
    val outerInset = strokePx * 0.5f
    if (size.width > strokePx && size.height > strokePx) {
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(outerInset, outerInset),
            size = Size(
                width = (size.width - strokePx).coerceAtLeast(0f),
                height = (size.height - strokePx).coerceAtLeast(0f),
            ),
            cornerRadius = CornerRadius(
                x = (topLeftX - outerInset).coerceAtLeast(0f),
                y = (topLeftY - outerInset).coerceAtLeast(0f),
            ),
            alpha = borderAlpha,
            style = Stroke(width = strokePx),
        )
    }

    val innerInset = strokePx + innerStrokePx * 0.5f
    if (innerEdgeColor.alpha > 0f && size.width > innerInset * 2f && size.height > innerInset * 2f) {
        drawRoundRect(
            color = innerEdgeColor,
            topLeft = Offset(innerInset, innerInset),
            size = Size(
                width = (size.width - innerInset * 2f).coerceAtLeast(0f),
                height = (size.height - innerInset * 2f).coerceAtLeast(0f),
            ),
            cornerRadius = CornerRadius(
                x = (topLeftX - innerInset).coerceAtLeast(0f),
                y = (topLeftY - innerInset).coerceAtLeast(0f),
            ),
            alpha = borderAlpha,
            style = Stroke(width = innerStrokePx),
        )
    }
}

private fun neutralFrostVeilColor(
    isDarkSurface: Boolean,
    frostVeilScale: Float,
): Color {
    val baseAlpha = if (isDarkSurface) 0.035f else 0.055f
    return Color.White.copy(alpha = (baseAlpha * frostVeilScale).coerceIn(0f, 0.2f))
}

private fun innerHairlineColor(isDarkSurface: Boolean): Color = if (isDarkSurface) {
    Color.White.copy(alpha = 0.055f)
} else {
    Color.White.copy(alpha = 0.24f)
}
