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

import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import android.graphics.Color as AndroidColor

private const val ONBOARDING_GRAIN_AGSL = """
float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
half4 main(float2 fragCoord) {
    float2 p1 = floor(fragCoord);
    float2 p2 = floor(fragCoord * 0.5);
    float n = mix(hash12(p1), hash12(p2 + 19.7), 0.44);
    float centered = n - 0.5;
    float shade = centered > 0.0 ? 1.0 : 0.0;
    float a = abs(centered) * 0.24;
    return half4(half3(shade * a), half(a));
}
"""

private data class StepBackdropPalette(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val glow: Color,
    val glowAlpha: Float,
    val frostAlpha: Float,
    val grainStrength: Float,
)

private val StepPalettes = listOf(
    // Step 1: Welcome (Deep royal indigo -> electric blue with rose-pink & lavender mesh wash)
    StepBackdropPalette(
        top = Color(0xFF230CD0),
        middle = Color(0xFF2E1AE2),
        bottom = Color(0xFF0A24FF),
        glow = Color(0xFFF3317B),
        glowAlpha = 0.72f,
        frostAlpha = 0.08f,
        grainStrength = 0.45f,
    ),
    // Step 2: Highlights (Editorial coral-rose -> warm rose-blush with soft peach glow)
    StepBackdropPalette(
        top = Color(0xFFD6546A),
        middle = Color(0xFFE36E7E),
        bottom = Color(0xFFF09199),
        glow = Color(0xFFFFB5AE),
        glowAlpha = 0.40f,
        frostAlpha = 0.05f,
        grainStrength = 0.78f,
    ),
    // Step 3: !Bangs Showcase (Soft dusk-periwinkle -> iris-lavender with rose-lavender glow)
    StepBackdropPalette(
        top = Color(0xFF5C56C9),
        middle = Color(0xFF7A6FE0),
        bottom = Color(0xFFA392F2),
        glow = Color(0xFFF0A6D8),
        glowAlpha = 0.38f,
        frostAlpha = 0.05f,
        grainStrength = 0.78f,
    ),
    // Step 4: Block Ads (Crisp azure -> vibrant sky -> airy ice-blue with cyan-sky glow)
    StepBackdropPalette(
        top = Color(0xFF2574E8),
        middle = Color(0xFF479CEE),
        bottom = Color(0xFF88CCF5),
        glow = Color(0xFFB3E8FF),
        glowAlpha = 0.42f,
        frostAlpha = 0.06f,
        grainStrength = 0.78f,
    ),
    // Step 5: Set Default (Blush pink -> soft white)
    StepBackdropPalette(
        top = Color(0xFFEE93AC),
        middle = Color(0xFFF7DCE8),
        bottom = Color(0xFFFFFAFC),
        glow = Color.White,
        glowAlpha = 0.72f,
        frostAlpha = 0.04f,
        grainStrength = 0.45f,
    ),
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33OnboardingGrain {
    @DoNotInline
    fun createBrush(): ShaderBrush? = runCatching {
        ShaderBrush(RuntimeShader(ONBOARDING_GRAIN_AGSL))
    }.getOrNull()
}

private fun createFallbackPaperGrainBrush(tileSize: Int = 128): ShaderBrush {
    val pixels = IntArray(tileSize * tileSize)
    for (y in 0 until tileSize) {
        for (x in 0 until tileSize) {
            val n1 = tileHash(x, y)
            val n2 = tileHash((x / 2) + 19, (y / 2) + 37)
            val n = n1 * 0.56f + n2 * 0.44f
            val centered = n - 0.5f
            val shade = if (centered > 0f) 255 else 0
            val alpha = (abs(centered) * 0.24f * 255f).toInt().coerceIn(0, 255)
            pixels[y * tileSize + x] = AndroidColor.argb(alpha, shade, shade, shade)
        }
    }
    val bitmap = Bitmap.createBitmap(pixels, tileSize, tileSize, Bitmap.Config.ARGB_8888)
    return ShaderBrush(
        ImageShader(
            image = bitmap.asImageBitmap(),
            tileModeX = TileMode.Repeated,
            tileModeY = TileMode.Repeated,
        ),
    )
}

private fun tileHash(x: Int, y: Int): Float {
    var h = (x * 374761393) xor (y * 668265263)
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h ushr 8).toFloat() / 16777216f
}

private val WelcomeLavenderBloom = Color(0xFF7B6CF8)
private val WelcomeCobaltPool = Color(0xFF0014FF)
private val WelcomeSweepEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Full-bleed onboarding backdrop interpolating Step 1's animated mesh gradient, solid matte
 * paper-textured backdrops on Steps 2–4, and Step 5's soft blush gradient using Phase-3
 * [drawBehind] reads.
 */
@Composable
internal fun OnboardingBackdrop(
    pageOffsetProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val isInspectionMode = LocalInspectionMode.current
    val animationsEnabled = rememberAreAnimationsEnabled()
    val grainBrush = remember(isInspectionMode) {
        val agslBrush = if (!isInspectionMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Api33OnboardingGrain.createBrush()
        } else {
            null
        }
        agslBrush ?: createFallbackPaperGrainBrush()
    }

    val shouldAnimateIntro = animationsEnabled && !isInspectionMode
    val step1IntroProgress = remember(shouldAnimateIntro) {
        Animatable(if (shouldAnimateIntro) 0f else 1f)
    }
    LaunchedEffect(shouldAnimateIntro) {
        if (shouldAnimateIntro) {
            step1IntroProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 950, easing = WelcomeSweepEasing),
            )
        } else {
            step1IntroProgress.snapTo(1f)
        }
    }

    val ambientPhaseState: State<Float> = if (shouldAnimateIntro) {
        val transition = rememberInfiniteTransition(label = "OnboardingBackdropDrift")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 10_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "OnboardingBackdropPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val clamped = pageOffsetProvider().coerceIn(0f, StepPalettes.lastIndex.toFloat())
                val baseIndex = floor(clamped).toInt().coerceIn(0, StepPalettes.lastIndex)
                val nextIndex = (baseIndex + 1).coerceAtMost(StepPalettes.lastIndex)
                val fraction = clamped - baseIndex
                val welcomeWeight = (1f - clamped).coerceIn(0f, 1f)
                val intro = step1IntroProgress.value
                val ambientPhase = ambientPhaseState.value

                val from = StepPalettes[baseIndex]
                val to = StepPalettes[nextIndex]
                val topColor = lerp(from.top, to.top, fraction)
                val midColor = lerp(from.middle, to.middle, fraction)
                val bottomColor = lerp(from.bottom, to.bottom, fraction)
                val glowColor = lerp(from.glow, to.glow, fraction)
                val baseGlowAlpha = from.glowAlpha + (to.glowAlpha - from.glowAlpha) * fraction
                val frostAlpha = from.frostAlpha + (to.frostAlpha - from.frostAlpha) * fraction
                val grainStrength = from.grainStrength + (to.grainStrength - from.grainStrength) * fraction

                if (topColor == midColor && midColor == bottomColor) {
                    drawRect(color = topColor)
                } else {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to topColor,
                            0.48f to midColor,
                            1f to bottomColor,
                        ),
                    )
                }

                // Mid-left periwinkle-lavender light bloom for Step 1 mesh depth.
                if (welcomeWeight > 0.005f && intro > 0.005f) {
                    val lavenderCenter = Offset(
                        x = size.width * (0.22f + 0.05f * sin(ambientPhase)),
                        y = size.height * (0.58f + 0.05f * cos(ambientPhase)),
                    )
                    val lavenderRadius = size.maxDimension * 0.58f
                    val lavenderAlpha = 0.56f * intro * welcomeWeight
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                WelcomeLavenderBloom.copy(alpha = lavenderAlpha),
                                WelcomeLavenderBloom.copy(alpha = lavenderAlpha * 0.28f),
                                WelcomeLavenderBloom.copy(alpha = 0f),
                            ),
                            center = lavenderCenter,
                            radius = lavenderRadius,
                        ),
                        radius = lavenderRadius,
                        center = lavenderCenter,
                    )

                    val cobaltCenter = Offset(
                        x = size.width * (0.36f + 0.06f * cos(ambientPhase + 1.2f)),
                        y = size.height * (0.90f + 0.04f * sin(ambientPhase)),
                    )
                    val cobaltRadius = size.maxDimension * 0.52f
                    val cobaltAlpha = 0.68f * intro * welcomeWeight
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                WelcomeCobaltPool.copy(alpha = cobaltAlpha),
                                WelcomeCobaltPool.copy(alpha = cobaltAlpha * 0.25f),
                                WelcomeCobaltPool.copy(alpha = 0f),
                            ),
                            center = cobaltCenter,
                            radius = cobaltRadius,
                        ),
                        radius = cobaltRadius,
                        center = cobaltCenter,
                    )
                }

                // Step 1 rose-pink glow sweeps up from bottom-right during intro; other steps drift gently.
                val startGlowX = size.width * 0.90f
                val startGlowY = size.height * 1.04f
                val settledGlowX = size.width * (0.90f + 0.06f * cos(ambientPhase))
                val settledGlowY = size.height * (0.40f + 0.06f * sin(ambientPhase))
                val welcomeGlowX = startGlowX + (settledGlowX - startGlowX) * intro
                val welcomeGlowY = startGlowY + (settledGlowY - startGlowY) * intro

                val otherGlowX = size.width * (0.82f + 0.08f * cos(ambientPhase))
                val otherGlowY = size.height * (0.34f + 0.08f * sin(ambientPhase))

                val driftX = otherGlowX + (welcomeGlowX - otherGlowX) * welcomeWeight
                val driftY = otherGlowY + (welcomeGlowY - otherGlowY) * welcomeWeight
                val glowPeakAlpha = baseGlowAlpha + 0.14f * welcomeWeight * intro
                val glowRadius = size.maxDimension * (0.62f + 0.08f * welcomeWeight * intro)

                if (glowPeakAlpha > 0.005f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = glowPeakAlpha),
                                glowColor.copy(alpha = glowPeakAlpha * 0.30f),
                                glowColor.copy(alpha = 0f),
                            ),
                            center = Offset(driftX, driftY),
                            radius = glowRadius,
                        ),
                        radius = glowRadius,
                        center = Offset(driftX, driftY),
                    )
                }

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

                if (grainStrength > 0.005f) {
                    drawRect(brush = grainBrush, alpha = grainStrength)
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
