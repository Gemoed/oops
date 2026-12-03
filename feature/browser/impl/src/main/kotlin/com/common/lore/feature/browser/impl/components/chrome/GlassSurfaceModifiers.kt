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

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared surface alpha and elevation tokens providing a subtle frosted-glass finish while keeping
 * existing theme colors unchanged and preserving high foreground contrast for accessibility.
 */
internal object GlassSurfaceTokens {
    const val FLOATING_CONTROL_CONTAINER_ALPHA = 0.88f
    const val FLOATING_PRIMARY_CONTROL_CONTAINER_ALPHA = 0.92f
    const val FLOATING_SHEET_CONTAINER_ALPHA = 0.91f
    val FloatingControlGlassShadowElevation = 10.dp
    val FloatingSheetGlassShadowElevation = 18.dp
}

/**
 * Applies a subtle frosted top-edge sheen and directional specular bevel border matching [shape]
 * without altering the underlying container hue.
 */
internal fun Modifier.frostedGlassOverlay(
    shape: Shape,
    isDarkSurface: Boolean,
    borderBaseColor: Color,
    borderWidth: Dp = 1.dp,
    sheenAlphaScale: Float = 1f,
    overlayAlphaProvider: () -> Float = { 1f },
): Modifier = drawWithCache {
    val strokePx = borderWidth.toPx()
    val outline = shape.createOutline(size, layoutDirection, this)
    val clip = Path().apply {
        when (outline) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
    }
    val sheenBrush = buildGlassSheenBrush(
        height = size.height,
        isDarkSurface = isDarkSurface,
        sheenAlphaScale = sheenAlphaScale,
    )
    val bevelBrush = buildGlassBevelBrush(
        width = size.width,
        height = size.height,
        isDarkSurface = isDarkSurface,
        borderBaseColor = borderBaseColor,
    )

    onDrawWithContent {
        drawContent()
        val overlayAlpha = overlayAlphaProvider().coerceIn(0f, 1f)
        if (overlayAlpha <= 0.001f || size.width <= 0f || size.height <= 0f) return@onDrawWithContent

        clipPath(clip) {
            drawRect(brush = sheenBrush, alpha = overlayAlpha)
            when (outline) {
                is Outline.Rounded -> {
                    val rr = outline.roundRect
                    val inset = strokePx * 0.5f
                    drawRoundRect(
                        brush = bevelBrush,
                        topLeft = Offset(inset, inset),
                        size = Size(
                            width = (size.width - strokePx).coerceAtLeast(0f),
                            height = (size.height - strokePx).coerceAtLeast(0f),
                        ),
                        cornerRadius = CornerRadius(
                            x = (rr.topLeftCornerRadius.x - inset).coerceAtLeast(0f),
                            y = (rr.topLeftCornerRadius.y - inset).coerceAtLeast(0f),
                        ),
                        alpha = overlayAlpha,
                        style = Stroke(width = strokePx),
                    )
                }

                is Outline.Rectangle,
                is Outline.Generic,
                -> drawPath(
                    path = clip,
                    brush = bevelBrush,
                    alpha = overlayAlpha,
                    style = Stroke(width = strokePx * 2f),
                )
            }
        }
    }
}

/**
 * Dynamic corner-radius variant of [frostedGlassOverlay] for morphing rounded-rectangle sheets
 * where the corner radius animates per frame.
 */
internal fun Modifier.frostedGlassDynamicRoundedOverlay(
    cornerRadiusProvider: () -> Float,
    isDarkSurface: Boolean,
    borderBaseColor: Color,
    borderWidth: Dp = 1.dp,
    sheenAlphaScale: Float = 1f,
    overlayAlphaProvider: () -> Float = { 1f },
): Modifier = drawWithContent {
    drawContent()
    val overlayAlpha = overlayAlphaProvider().coerceIn(0f, 1f)
    if (overlayAlpha <= 0.001f || size.width <= 0f || size.height <= 0f) return@drawWithContent

    val strokePx = borderWidth.toPx()
    val maxRadius = minOf(size.width, size.height) * 0.5f
    val radiusPx = cornerRadiusProvider().coerceIn(0f, maxRadius)
    drawGlassRoundedBevelAndSheen(
        radiusPx = radiusPx,
        strokePx = strokePx,
        isDarkSurface = isDarkSurface,
        borderBaseColor = borderBaseColor,
        sheenAlphaScale = sheenAlphaScale,
        overlayAlpha = overlayAlpha,
    )
}

internal fun DrawScope.drawGlassRoundedBevelAndSheen(
    radiusPx: Float,
    strokePx: Float,
    isDarkSurface: Boolean,
    borderBaseColor: Color,
    sheenAlphaScale: Float = 1f,
    overlayAlpha: Float = 1f,
    borderAlpha: Float = overlayAlpha,
) {
    val sheenBrush = buildGlassSheenBrush(
        height = size.height,
        isDarkSurface = isDarkSurface,
        sheenAlphaScale = sheenAlphaScale,
    )
    drawRoundRect(
        brush = sheenBrush,
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        alpha = overlayAlpha,
    )

    if (borderAlpha > 0.001f) {
        val inset = strokePx * 0.5f
        val bevelBrush = buildGlassBevelBrush(
            width = size.width,
            height = size.height,
            isDarkSurface = isDarkSurface,
            borderBaseColor = borderBaseColor,
        )
        drawRoundRect(
            brush = bevelBrush,
            topLeft = Offset(inset, inset),
            size = Size(
                width = (size.width - strokePx).coerceAtLeast(0f),
                height = (size.height - strokePx).coerceAtLeast(0f),
            ),
            cornerRadius = CornerRadius(
                x = (radiusPx - inset).coerceAtLeast(0f),
                y = (radiusPx - inset).coerceAtLeast(0f),
            ),
            alpha = borderAlpha,
            style = Stroke(width = strokePx),
        )
    }
}

private fun buildGlassSheenBrush(
    height: Float,
    isDarkSurface: Boolean,
    sheenAlphaScale: Float,
): Brush {
    val topAlpha = (if (isDarkSurface) 0.09f else 0.28f) * sheenAlphaScale
    val bottomAlpha = (if (isDarkSurface) 0.02f else 0.08f) * sheenAlphaScale
    return Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to Color.White.copy(alpha = topAlpha),
            0.46f to Color.Transparent,
            0.88f to Color.Transparent,
            1.0f to Color.White.copy(alpha = bottomAlpha),
        ),
        startY = 0f,
        endY = height.coerceAtLeast(1f),
    )
}

private fun buildGlassBevelBrush(
    width: Float,
    height: Float,
    isDarkSurface: Boolean,
    borderBaseColor: Color,
): Brush {
    val topHighlight = Color.White.copy(alpha = if (isDarkSurface) 0.34f else 0.72f)
    val bottomReflection = Color.White.copy(alpha = if (isDarkSurface) 0.11f else 0.28f)
    return Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to topHighlight,
            0.45f to borderBaseColor,
            1.0f to bottomReflection,
        ),
        start = Offset.Zero,
        end = Offset(width.coerceAtLeast(1f) * 0.65f, height.coerceAtLeast(1f)),
    )
}
