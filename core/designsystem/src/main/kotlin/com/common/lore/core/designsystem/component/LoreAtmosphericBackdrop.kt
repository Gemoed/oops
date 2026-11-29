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

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

private val DeepMidnightIndigo = Color(0xFF1A133A)
private val UpperLeftIndigoAnchor = Color(0xFF161036)
private val MidTwilightViolet = Color(0xFF2B264E)
private val LowerSlateBlue = Color(0xFF3A4665)
private val UpperRightWarmBurgundy = Color(0xFF5E2F3B)
private val UpperRightPlumCore = Color(0xFF520C36)
private val FrostedVeilTint = Color(0xFFEDEAF8)

private const val ATMOSPHERIC_GRAIN_AGSL = """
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
    float a = abs(centered) * 0.14;
    return half4(half3(shade * a), half(a));
}
"""

/**
 * Full-bleed curated dark atmospheric backdrop for Lore's No Open Tabs surface.
 *
 * Combines a deep midnight indigo upper-left field, warm burgundy-plum upper-right glow,
 * twilight violet mid diffusion, cool slate-blue lower third, soft frosted veil, and
 * subtle API 33+ micro-grain across both Light and Dark app themes.
 */
@Composable
fun LoreAtmosphericBackdrop(
    modifier: Modifier = Modifier,
) {
    val isInspectionMode = LocalInspectionMode.current
    val grainBrush = remember(isInspectionMode) {
        if (!isInspectionMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                ShaderBrush(RuntimeShader(ATMOSPHERIC_GRAIN_AGSL))
            }.getOrNull()
        } else {
            null
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        // 1. Base vertical-diagonal gradient from deep midnight indigo to cool slate-blue.
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to DeepMidnightIndigo,
                    0.34f to Color(0xFF211B42),
                    0.58f to MidTwilightViolet,
                    0.82f to Color(0xFF303857),
                    1.00f to LowerSlateBlue,
                ),
                start = Offset(width * 0.15f, 0f),
                end = Offset(width * 0.85f, height),
            ),
        )

        // 2. Upper-left deep indigo anchor reinforcing diagonal depth.
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to UpperLeftIndigoAnchor.copy(alpha = 0.88f),
                    0.48f to DeepMidnightIndigo.copy(alpha = 0.42f),
                    1.00f to Color.Transparent,
                ),
                center = Offset(width * 0.08f, height * 0.07f),
                radius = maxOf(width * 0.92f, height * 0.52f),
            ),
        )

        // 3. Upper-right warm burgundy-rose / plum ambient glow.
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to UpperRightWarmBurgundy.copy(alpha = 0.78f),
                    0.34f to UpperRightPlumCore.copy(alpha = 0.42f),
                    0.72f to UpperRightWarmBurgundy.copy(alpha = 0.14f),
                    1.00f to Color.Transparent,
                ),
                center = Offset(width * 0.94f, height * 0.16f),
                radius = maxOf(width * 1.15f, height * 0.68f),
            ),
        )

        // 4. Frosted milky glass haze + subtle center diffusion softening gradient transitions.
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to FrostedVeilTint.copy(alpha = 0.12f),
                    0.55f to FrostedVeilTint.copy(alpha = 0.07f),
                    1.00f to Color.Transparent,
                ),
                center = Offset(width * 0.48f, height * 0.62f),
                radius = maxOf(width, height) * 0.78f,
            ),
        )
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to FrostedVeilTint.copy(alpha = 0.09f),
                    0.48f to FrostedVeilTint.copy(alpha = 0.07f),
                    0.82f to FrostedVeilTint.copy(alpha = 0.10f),
                    1.00f to FrostedVeilTint.copy(alpha = 0.06f),
                ),
            ),
        )

        // 5. Optional API 33+ frosted micro-grain overlay to give tactile frosted glass depth.
        if (grainBrush != null) {
            drawRect(brush = grainBrush)
        }
    }
}

@ThemePreviews
@Composable
private fun LoreAtmosphericBackdropPreview() {
    LoreTheme {
        Box(modifier = Modifier.size(width = 200.dp, height = 380.dp)) {
            LoreAtmosphericBackdrop()
        }
    }
}
