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
package com.common.lore.feature.onboarding.impl.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private const val ONBOARDING_GRAIN_AGSL = """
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
    float a = abs(centered) * 0.12;
    return half4(half3(shade * a), half(a));
}
"""

private data class StepBackdropPalette(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val glow: Color,
    val frostAlpha: Float,
)

private val StepPalettes = listOf(
    // Step 1: Welcome (Deep blue -> rose gradient with frosted glass diffusion)
    StepBackdropPalette(
        top = Color(0xFF173BF2),
        middle = Color(0xFF5649DB),
        bottom = Color(0xFF1D3FF4),
        glow = Color(0xFFF36498),
        frostAlpha = 0.14f,
    ),
    // Step 2: Highlights (Curated coral-rose solid/textured backdrop matching Figma Page 5 #03)
    StepBackdropPalette(
        top = Color(0xFFE46A7A),
        middle = Color(0xFFE26676),
        bottom = Color(0xFFDD6172),
        glow = Color(0xFFF28A96),
        frostAlpha = 0.05f,
    ),
    // Step 3: !Bangs Showcase (Violet -> magenta matching Figma Page 4)
    StepBackdropPalette(
        top = Color(0xFF3E1DB3),
        middle = Color(0xFF963195),
        bottom = Color(0xFFE45189),
        glow = Color(0xFFFF7AA8),
        frostAlpha = 0.08f,
    ),
    // Step 4: Block Ads (Sky blue matching Figma Page 5 #04/#05)
    StepBackdropPalette(
        top = Color(0xFF6BB2E3),
        middle = Color(0xFF83C2EB),
        bottom = Color(0xFFABD8F4),
        glow = Color(0xFFDDF1FC),
        frostAlpha = 0.04f,
    ),
    // Step 5: Set Default (Blush pink -> soft white matching Figma Page 5 #06)
    StepBackdropPalette(
        top = Color(0xFFEE93AC),
        middle = Color(0xFFF7DCE8),
        bottom = Color(0xFFFFFAFC),
        glow = Color(0xFFFFFFFF),
        frostAlpha = 0.04f,
    ),
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33OnboardingGrain {
    @DoNotInline
    fun createBrush(): ShaderBrush? = runCatching {
        ShaderBrush(RuntimeShader(ONBOARDING_GRAIN_AGSL))
    }.getOrNull()
}

/**
 * Full-bleed onboarding backdrop interpolating curated Page 4/5 palettes with a frosted veil
 * and API 33+ AGSL micro-grain texture using Phase-3 [drawBehind] reads.
 */
@Composable
internal fun OnboardingBackdrop(
    pageOffsetProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val isInspectionMode = LocalInspectionMode.current
    val animationsEnabled = rememberAreAnimationsEnabled()
    val grainBrush = remember(isInspectionMode) {
        if (!isInspectionMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Api33OnboardingGrain.createBrush()
        } else {
            null
        }
    }

    val ambientPhase = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "OnboardingBackdropDrift")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 10_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "OnboardingBackdropPhase",
        )
        phase
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val clamped = pageOffsetProvider().coerceIn(0f, StepPalettes.lastIndex.toFloat())
                val baseIndex = floor(clamped).toInt().coerceIn(0, StepPalettes.lastIndex)
                val nextIndex = (baseIndex + 1).coerceAtMost(StepPalettes.lastIndex)
                val fraction = clamped - baseIndex

                val from = StepPalettes[baseIndex]
                val to = StepPalettes[nextIndex]
                val topColor = lerp(from.top, to.top, fraction)
                val midColor = lerp(from.middle, to.middle, fraction)
                val bottomColor = lerp(from.bottom, to.bottom, fraction)
                val glowColor = lerp(from.glow, to.glow, fraction)
                val frostAlpha = from.frostAlpha + (to.frostAlpha - from.frostAlpha) * fraction

                drawRect(
                    brush = Brush.verticalGradient(
                        0f to topColor,
                        0.48f to midColor,
                        1f to bottomColor,
                    ),
                )

                val driftX = size.width * (0.82f + 0.08f * cos(ambientPhase))
                val driftY = size.height * (0.34f + 0.08f * sin(ambientPhase))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = 0.72f),
                            glowColor.copy(alpha = 0.18f),
                            glowColor.copy(alpha = 0f),
                        ),
                        center = Offset(driftX, driftY),
                        radius = size.maxDimension * 0.62f,
                    ),
                    radius = size.maxDimension * 0.62f,
                    center = Offset(driftX, driftY),
                )

                if (frostAlpha > 0.005f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = frostAlpha),
                                Color.White.copy(alpha = frostAlpha * 0.35f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.45f, size.height * 0.50f),
                            radius = size.maxDimension * 0.75f,
                        ),
                    )
                }

                if (grainBrush != null) {
                    drawRect(brush = grainBrush)
                }
            },
    )
}

@ThemePreviews
@Composable
private fun OnboardingBackdropPreview() {
    LoreTheme {
        OnboardingBackdrop(pageOffsetProvider = { 0f })
    }
}
