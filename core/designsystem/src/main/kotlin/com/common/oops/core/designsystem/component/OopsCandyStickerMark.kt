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
package com.common.oops.core.designsystem.component

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.CandyLandSkyColors
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import android.graphics.Paint as AndroidPaint

// Exact Figma Option 3B — Pirata One 'o' Soft Pastel Sticker proportions:
// - White die-cut rim: rimRatioToH = 0.0809 * 228 = 18.44f
// - Subtle 16% black inner keyline: 1px / 146px * 228 = 1.56f
private const val STICKER_WHITE_RIM_SVG_WIDTH = 18.44f
private const val STICKER_BLACK_OUTLINE_SVG_WIDTH = 1.56f
private const val STICKER_KEYLINE_ALPHA = 0.16f
private const val STICKER_GRADIENT_A = 0.7660444f
private const val STICKER_GRADIENT_B = 0.6427876f
private const val STICKER_GRADIENT_TX = 0.04f

/**
 * Procedural vector rendering of **Option 3B — Pirata One 'o' Soft Pastel Sticker** built from the
 * canonical [OOPS_EMBLEM_PATH_DATA] silhouette (zero pre-rendered bitmaps/PNGs).
 *
 * Mirrors Figma `Option 3B — Pirata One 'o' Soft Pastel Sticker` (`195:150`) layer-for-layer:
 * 1. Dual elevation drop shadow beneath the die-cut rim (`#094366` on Light, `#040612` on Dark,
 *    responding smoothly to [elevationProvider]).
 * 2. Crisp `#FFFFFF` die-cut vinyl sticker rim (`StrokeJoin.Round`, keeping the inner counter open).
 * 3. Exact Figma Candy Land Sky linear gradient fill (`#84C4FF` → `#BDE0FE` → `#CDB4DB` → `#FFC8DD` → `#FF99BF`).
 * 4. Tempered 3D pillowy inner specular highlight (`#FFFFFF` 42%) & opposing occlusion (`#5D427A` 22%).
 * 5. Restrained dual radial specular glints (`Specular_TopShoulder` 34% & `Specular_RightHeel` 22%)
 *    clipped inside the glyph so Candy Land Sky pigments stay rich without bleaching white.
 * 6. Subtle `16%` `#000000` inner keyline defining the gothic `'o'` contour.
 */
@Composable
fun OopsCandyStickerMark(
    modifier: Modifier = Modifier,
    elevationProvider: () -> Float = { 0f },
    isDarkSurface: Boolean = rememberIsDarkThemeSurface(),
) {
    val isInspectionMode = LocalInspectionMode.current
    val useNativeBlur = !isInspectionMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    Spacer(
        modifier = modifier.drawWithCache {
            val minDim = minOf(size.width, size.height)
            if (minDim <= 0f) {
                return@drawWithCache onDrawBehind {}
            }

            val basePath = PathParser().parsePathString(OOPS_EMBLEM_PATH_DATA).toPath()
            val rawBounds = basePath.getBounds()
            val glyphExtent = maxOf(rawBounds.width, rawBounds.height).coerceAtLeast(1f)

            // Match Figma Option 3 preview proportion (~146dp tall inside ~187dp container) with room for rim & shadow.
            val scale = (minDim * 0.78f) / glyphExtent
            val translateX = (size.width / 2f) - rawBounds.center.x * scale
            val translateY = (size.height / 2f) - rawBounds.center.y * scale

            fun buildPath(offsetXSvg: Float = 0f, offsetYSvg: Float = 0f): Path {
                val matrix = Matrix().apply {
                    translate(
                        x = translateX + offsetXSvg * scale,
                        y = translateY + offsetYSvg * scale,
                    )
                    scale(x = scale, y = scale)
                }
                return Path().apply {
                    addPath(basePath)
                    transform(matrix)
                }
            }

            val glyphPath = buildPath()
            val glyphBounds = glyphPath.getBounds()
            val restShadowPath = buildPath(offsetXSvg = 0f, offsetYSvg = 8.55f)
            val elevatedShadowPath = buildPath(offsetXSvg = 0f, offsetYSvg = 15.2f)
            val tightShadowPath = buildPath(offsetXSvg = 0f, offsetYSvg = 2.85f)
            val innerHighlightPath = buildPath(offsetXSvg = 0f, offsetYSvg = 2.51f)
            val innerOcclusionPath = buildPath(offsetXSvg = 0f, offsetYSvg = -5.48f)

            val paddedRectPath = Path().apply {
                addRect(glyphBounds.inflate(48f * scale))
            }
            val outsideGlyphPath = Path().apply {
                op(paddedRectPath, glyphPath, PathOperation.Difference)
            }
            val topInnerOutsidePath = Path().apply {
                addPath(outsideGlyphPath, Offset(0f, 2.51f * scale))
            }
            val bottomInnerOutsidePath = Path().apply {
                addPath(outsideGlyphPath, Offset(0f, -5.48f * scale))
            }

            val rimStrokeWidthPx = (STICKER_WHITE_RIM_SVG_WIDTH * scale).coerceAtLeast(3f)
            val rimStroke = Stroke(
                width = rimStrokeWidthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val blackOutlineStroke = Stroke(
                width = (STICKER_BLACK_OUTLINE_SVG_WIDTH * scale).coerceAtLeast(1.0f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val innerHighlightStroke = Stroke(
                width = (6f * scale).coerceAtLeast(1.5f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val innerOcclusionStroke = Stroke(
                width = (10f * scale).coerceAtLeast(2.5f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )

            // Exact Figma `gradientTransform` mapping for `Pirata_Candy_Body`:
            // gx(u, v) = 0.7660444 * u + 0.6427876 * v + 0.04
            val gx = STICKER_GRADIENT_A / glyphBounds.width.coerceAtLeast(1f)
            val gy = STICKER_GRADIENT_B / glyphBounds.height.coerceAtLeast(1f)
            val lenSq = (gx * gx + gy * gy).coerceAtLeast(1e-6f)
            val gradientStart = Offset(
                x = glyphBounds.left + (-STICKER_GRADIENT_TX * gx) / lenSq,
                y = glyphBounds.top + (-STICKER_GRADIENT_TX * gy) / lenSq,
            )
            val gradientEnd = Offset(
                x = glyphBounds.left + ((1f - STICKER_GRADIENT_TX) * gx) / lenSq,
                y = glyphBounds.top + ((1f - STICKER_GRADIENT_TX) * gy) / lenSq,
            )
            val candyBodyBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to CandyLandSkyColors.StickerSkyStart,
                    0.25f to CandyLandSkyColors.PastelIceBlue,
                    0.54f to CandyLandSkyColors.PastelLavender,
                    0.80f to CandyLandSkyColors.PastelBlushPink,
                    1.00f to CandyLandSkyColors.StickerRoseEnd,
                ),
                start = gradientStart,
                end = gradientEnd,
            )

            // Restrained Figma Option 3B masked specular gloss highlights (keeps Candy Land Sky rich)
            val topSpecBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.34f),
                    0.55f to Color.White.copy(alpha = 0.12f),
                    1.00f to Color.Transparent,
                ),
                center = Offset.Zero,
                radius = 1f,
            )
            val heelSpecBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.22f),
                    0.55f to Color.White.copy(alpha = 0.08f),
                    1.00f to Color.Transparent,
                ),
                center = Offset.Zero,
                radius = 1f,
            )

            val topSpecCenter = Offset(
                x = glyphBounds.left + glyphBounds.width * 0.34f,
                y = glyphBounds.top + glyphBounds.height * 0.16f,
            )
            val topSpecRx = glyphBounds.width * 0.28f
            val topSpecRy = glyphBounds.height * 0.10f

            val heelSpecCenter = Offset(
                x = glyphBounds.left + glyphBounds.width * 0.81f,
                y = glyphBounds.top + glyphBounds.height * 0.58f,
            )
            val heelSpecRx = glyphBounds.width * 0.13f
            val heelSpecRy = glyphBounds.height * 0.16f

            val shadowBaseColor = if (isDarkSurface) {
                CandyLandSkyColors.StickerDarkShadow
            } else {
                CandyLandSkyColors.InkOceanNavy
            }
            val restShadowAlpha = if (isDarkSurface) 0.34f else 0.15f
            val tightShadowAlpha = if (isDarkSurface) 0.16f else 0.08f
            val elevatedShadowAlpha = if (isDarkSurface) 0.42f else 0.22f

            val restBlurPaint = if (useNativeBlur) {
                AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    style = AndroidPaint.Style.FILL_AND_STROKE
                    strokeWidth = rimStrokeWidthPx
                    strokeCap = AndroidPaint.Cap.ROUND
                    strokeJoin = AndroidPaint.Join.ROUND
                    color = shadowBaseColor.copy(alpha = restShadowAlpha).toArgb()
                    maskFilter = BlurMaskFilter((8.9f * scale).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
                }
            } else {
                null
            }
            val tightBlurPaint = if (useNativeBlur) {
                AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    style = AndroidPaint.Style.FILL_AND_STROKE
                    strokeWidth = rimStrokeWidthPx
                    strokeCap = AndroidPaint.Cap.ROUND
                    strokeJoin = AndroidPaint.Join.ROUND
                    color = shadowBaseColor.copy(alpha = tightShadowAlpha).toArgb()
                    maskFilter = BlurMaskFilter((3.1f * scale).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                }
            } else {
                null
            }
            val elevatedBlurPaint = if (useNativeBlur) {
                AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    style = AndroidPaint.Style.FILL_AND_STROKE
                    strokeWidth = rimStrokeWidthPx
                    strokeCap = AndroidPaint.Cap.ROUND
                    strokeJoin = AndroidPaint.Join.ROUND
                    color = shadowBaseColor.copy(alpha = elevatedShadowAlpha).toArgb()
                    maskFilter = BlurMaskFilter((14f * scale).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
                }
            } else {
                null
            }
            val topInnerBlurPaint = if (useNativeBlur) {
                AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    style = AndroidPaint.Style.FILL
                    color = Color.White.copy(alpha = 0.42f).toArgb()
                    maskFilter = BlurMaskFilter((3.2f * scale).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                }
            } else {
                null
            }
            val bottomInnerBlurPaint = if (useNativeBlur) {
                AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    style = AndroidPaint.Style.FILL
                    color = CandyLandSkyColors.StickerInnerOcclusion.copy(alpha = 0.22f).toArgb()
                    maskFilter = BlurMaskFilter((6.4f * scale).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                }
            } else {
                null
            }

            val restAndroidPath = restShadowPath.asAndroidPath()
            val tightAndroidPath = tightShadowPath.asAndroidPath()
            val elevatedAndroidPath = elevatedShadowPath.asAndroidPath()
            val topInnerAndroidPath = topInnerOutsidePath.asAndroidPath()
            val bottomInnerAndroidPath = bottomInnerOutsidePath.asAndroidPath()

            onDrawBehind {
                val lift = elevationProvider().coerceIn(0f, 1f)

                // 1. Soft sticker drop shadows
                if (restBlurPaint != null && tightBlurPaint != null && elevatedBlurPaint != null) {
                    drawIntoCanvas { canvas ->
                        val nativeCanvas = canvas.nativeCanvas
                        nativeCanvas.drawPath(tightAndroidPath, tightBlurPaint)
                        if (lift > 0.02f) {
                            restBlurPaint.alpha = ((1f - lift) * restShadowAlpha * 255f).toInt().coerceIn(0, 255)
                            elevatedBlurPaint.alpha = (lift * elevatedShadowAlpha * 255f).toInt().coerceIn(0, 255)
                            if (restBlurPaint.alpha > 0) {
                                nativeCanvas.drawPath(restAndroidPath, restBlurPaint)
                            }
                            nativeCanvas.drawPath(elevatedAndroidPath, elevatedBlurPaint)
                        } else {
                            restBlurPaint.alpha = (restShadowAlpha * 255f).toInt()
                            nativeCanvas.drawPath(restAndroidPath, restBlurPaint)
                        }
                    }
                } else {
                    val activeShadowPath = if (lift > 0.5f) elevatedShadowPath else restShadowPath
                    drawPath(
                        path = activeShadowPath,
                        color = shadowBaseColor.copy(alpha = restShadowAlpha + lift * 0.06f),
                        style = rimStroke,
                    )
                    drawPath(
                        path = activeShadowPath,
                        color = shadowBaseColor.copy(alpha = restShadowAlpha + lift * 0.06f),
                    )
                }

                // 2. Crisp #FFFFFF die-cut sticker rim (preserves open gothic counter hole)
                drawPath(path = glyphPath, color = Color.White, style = rimStroke)
                drawPath(path = glyphPath, color = Color.White)

                // 3. 3D Candy Land Sky body gradient
                drawPath(path = glyphPath, brush = candyBodyBrush)

                // 4. Clipped pillowy inner shading & masked specular gloss
                clipPath(glyphPath) {
                    if (topInnerBlurPaint != null && bottomInnerBlurPaint != null) {
                        drawIntoCanvas { canvas ->
                            val nativeCanvas = canvas.nativeCanvas
                            nativeCanvas.drawPath(bottomInnerAndroidPath, bottomInnerBlurPaint)
                            nativeCanvas.drawPath(topInnerAndroidPath, topInnerBlurPaint)
                        }
                    } else {
                        drawPath(
                            path = innerOcclusionPath,
                            color = CandyLandSkyColors.StickerInnerOcclusion.copy(alpha = 0.11f),
                            style = innerOcclusionStroke,
                        )
                        drawPath(
                            path = innerHighlightPath,
                            color = Color.White.copy(alpha = 0.21f),
                            style = innerHighlightStroke,
                        )
                    }

                    // Dual specular highlights clipped tightly inside Pirata One 'o'
                    withTransform({
                        translate(left = topSpecCenter.x, top = topSpecCenter.y)
                        rotate(degrees = -18f, pivot = Offset.Zero)
                        scale(scaleX = topSpecRx, scaleY = topSpecRy, pivot = Offset.Zero)
                    }) {
                        drawCircle(brush = topSpecBrush, radius = 1f, center = Offset.Zero)
                    }
                    withTransform({
                        translate(left = heelSpecCenter.x, top = heelSpecCenter.y)
                        scale(scaleX = heelSpecRx, scaleY = heelSpecRy, pivot = Offset.Zero)
                    }) {
                        drawCircle(brush = heelSpecBrush, radius = 1f, center = Offset.Zero)
                    }
                }

                // 5. Subtle 16% #000000 inner keyline matching Figma Option 3B `Pirata_Candy_Body` stroke
                drawPath(
                    path = glyphPath,
                    color = Color.Black.copy(alpha = STICKER_KEYLINE_ALPHA),
                    style = blackOutlineStroke,
                )
            }
        },
    )
}

@ThemePreviews
@Composable
private fun OopsCandyStickerMarkPreview() {
    OopsTheme {
        Box(
            modifier = Modifier.size(220.dp),
            contentAlignment = Alignment.Center,
        ) {
            OopsAtmosphericBackdrop(modifier = Modifier.fillMaxSize(), isActive = false)
            OopsCandyStickerMark(modifier = Modifier.size(187.dp))
        }
    }
}
