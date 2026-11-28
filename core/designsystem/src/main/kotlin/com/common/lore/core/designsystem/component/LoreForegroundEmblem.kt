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
package com.common.lore.core.designsystem.component

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

private const val LORE_EMBLEM_PATH_DATA =
    "M301.415 123.508C304.093 123.508 308.801 124.036 312.081 127.998C315.545 132.181 314.921 137.081 314.164 139.822C314.131 139.945 314.094 140.067 314.055 140.188L247.085 348.072C246.59 349.652 246.329 350.875 246.199 351.795C248.449 351.793 252.26 350.571 257.836 345.568L257.866 345.543C263.143 340.849 269.882 331.16 277.901 315.262C279.047 312.71 280.831 310.264 283.491 308.475C286.289 306.591 289.402 305.876 292.363 305.876L292.879 305.881C295.656 305.94 301.224 306.575 304.334 311.646C307.526 316.85 305.38 322.18 304.118 324.643C297.563 339.953 290.047 352.584 281.409 362.214L281.409 362.213C273.34 371.325 264.852 378.239 255.864 382.408C247.424 386.322 239.036 388.492 230.803 388.492C219.462 388.492 209.145 385.495 202.519 377.264C202.482 377.217 202.444 377.17 202.408 377.123C195.27 367.887 196.423 355.052 200.506 342.306L200.509 342.297L257.703 164.439L244.28 163.467C241.573 163.326 237.812 162.805 234.689 160.542C232.894 159.241 231.292 157.344 230.447 154.826C229.627 152.383 229.754 150.056 230.18 148.202L230.257 147.891C230.285 147.787 230.315 147.684 230.346 147.581C232.637 140.11 239.936 138.193 244.208 137.677C254.834 136.393 264.197 134.907 272.318 133.229C280.181 131.39 285.972 129.159 290.014 126.747L290.328 126.568C293.677 124.749 297.418 123.508 301.415 123.508Z"

private val AmbientShadowColor = Color(0xFF0A031A)
private val RoseGlowShadowColor = Color(0xFFFF389E)
private val InnerShadowRimColor = Color(0xFF330538)

/**
 * Renders Lore's Liquid Glass lowercase `l` foreground mark parsed from the canonical
 * `512x512` foreground vector path.
 *
 * The glyph scales proportionally inside the caller's layout bounds while preserving room
 * for its soft ambient + rose-pink drop shadow glow, frosted translucent fill, clipped
 * inner specular rim, and crisp white gradient outer stroke.
 */
@Composable
fun LoreForegroundEmblem(
    modifier: Modifier = Modifier,
) {
    val isInspectionMode = LocalInspectionMode.current
    val useNativeBlur = !isInspectionMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    Spacer(
        modifier = modifier.drawWithCache {
            val minDim = minOf(size.width, size.height)
            val basePath = PathParser().parsePathString(LORE_EMBLEM_PATH_DATA).toPath()
            val rawBounds = basePath.getBounds()
            val glyphHeight = rawBounds.height.coerceAtLeast(1f)

            // Fit the glyph height to ~80% of the canvas so soft glow & shadow never clip.
            val scale = (minDim * 0.80f) / glyphHeight
            val scaledCenterX = rawBounds.center.x * scale
            val scaledCenterY = rawBounds.center.y * scale
            val translateX = (size.width / 2f) - scaledCenterX
            val translateY = (size.height / 2f) - scaledCenterY

            fun buildTransformedPath(offsetXSvg: Float = 0f, offsetYSvg: Float = 0f): Path {
                val matrix = Matrix()
                matrix.translate(
                    x = translateX + offsetXSvg * scale,
                    y = translateY + offsetYSvg * scale,
                )
                matrix.scale(x = scale, y = scale)
                return Path().apply {
                    addPath(basePath)
                    transform(matrix)
                }
            }

            val glyphPath = buildTransformedPath()
            val glyphBounds = glyphPath.getBounds()
            val ambientShadowPath = buildTransformedPath(offsetXSvg = 0f, offsetYSvg = 11f)
            val roseGlowPath = buildTransformedPath(offsetXSvg = 0f, offsetYSvg = 7f)
            val innerHighlightPath = buildTransformedPath(offsetXSvg = 3.5f, offsetYSvg = 4.5f)
            val innerShadowPath = buildTransformedPath(offsetXSvg = -3.5f, offsetYSvg = -4.5f)

            val ambientBlurPaint = if (useNativeBlur) {
                AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    style = AndroidPaint.Style.FILL
                    color = AmbientShadowColor.copy(alpha = 0.42f).toArgb()
                    maskFilter = BlurMaskFilter((14f * scale).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                }
            } else {
                null
            }

            val roseBlurPaint = if (useNativeBlur) {
                AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    style = AndroidPaint.Style.FILL
                    color = RoseGlowShadowColor.copy(alpha = 0.22f).toArgb()
                    maskFilter = BlurMaskFilter((16f * scale).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                }
            } else {
                null
            }

            val primaryFillBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.46f),
                    0.52f to Color(0xFFFFF0FA).copy(alpha = 0.28f),
                    1.00f to Color(0xFFFFFAFF).copy(alpha = 0.40f),
                ),
                start = glyphBounds.topLeft,
                end = glyphBounds.bottomRight,
            )

            val sheenFillBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.36f),
                    0.35f to Color.White.copy(alpha = 0.04f),
                    0.68f to Color(0xFFFFE0F5).copy(alpha = 0.06f),
                    1.00f to Color.White.copy(alpha = 0.26f),
                ),
                start = Offset(glyphBounds.right, glyphBounds.top),
                end = Offset(glyphBounds.left, glyphBounds.bottom),
            )

            val outerStrokeBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.White,
                    0.48f to Color.White.copy(alpha = 0.42f),
                    1.00f to Color(0xFFFFF2FC).copy(alpha = 0.88f),
                ),
                start = glyphBounds.topLeft,
                end = glyphBounds.bottomRight,
            )

            val outerStroke = Stroke(
                width = (2.4f * scale).coerceAtLeast(1.2f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val innerRimStroke = Stroke(
                width = (3.2f * scale).coerceAtLeast(1.4f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val softShadowStroke = Stroke(
                width = (12f * scale).coerceAtLeast(2f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.cornerPathEffect(4f * scale),
            )

            onDrawBehind {
                if (minDim <= 0f) return@onDrawBehind

                // 1. Soft ambient + rose-pink drop shadow glow beneath the glyph.
                if (ambientBlurPaint != null && roseBlurPaint != null) {
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawPath(ambientShadowPath.asAndroidPath(), ambientBlurPaint)
                        canvas.nativeCanvas.drawPath(roseGlowPath.asAndroidPath(), roseBlurPaint)
                    }
                } else {
                    drawPath(path = ambientShadowPath, color = AmbientShadowColor.copy(alpha = 0.20f))
                    drawPath(
                        path = ambientShadowPath,
                        color = AmbientShadowColor.copy(alpha = 0.14f),
                        style = softShadowStroke,
                    )
                    drawPath(
                        path = roseGlowPath,
                        color = RoseGlowShadowColor.copy(alpha = 0.14f),
                        style = softShadowStroke,
                    )
                }

                // 2. Frosted translucent Liquid Glass interior + secondary sheen.
                drawPath(path = glyphPath, brush = primaryFillBrush)
                drawPath(path = glyphPath, brush = sheenFillBrush)

                // 3. Clipped inner specular highlight & opposing shadow rim.
                clipPath(glyphPath) {
                    drawPath(
                        path = innerHighlightPath,
                        color = Color.White.copy(alpha = 0.72f),
                        style = innerRimStroke,
                    )
                    drawPath(
                        path = innerShadowPath,
                        color = InnerShadowRimColor.copy(alpha = 0.24f),
                        style = innerRimStroke,
                    )
                }

                // 4. Crisp white gradient outer stroke defining the emblem silhouette.
                drawPath(
                    path = glyphPath,
                    brush = outerStrokeBrush,
                    style = outerStroke,
                )
            }
        },
    )
}

@ThemePreviews
@Composable
private fun LoreForegroundEmblemPreview() {
    LoreTheme {
        Box(
            modifier = Modifier.size(220.dp),
            contentAlignment = Alignment.Center,
        ) {
            LoreAtmosphericBackdrop(modifier = Modifier.fillMaxSize())
            LoreForegroundEmblem(modifier = Modifier.size(160.dp))
        }
    }
}
