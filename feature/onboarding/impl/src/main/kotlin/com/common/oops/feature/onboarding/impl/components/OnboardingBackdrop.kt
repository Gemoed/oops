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
package com.common.oops.feature.onboarding.impl.components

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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.ui.rememberAreAnimationsEnabled
import kotlinx.coroutines.delay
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

private data class RadialGlowSpec(
    val centerXFraction: Float,
    val centerYFraction: Float,
    val radiusMinDimFraction: Float,
    val color: Color,
    val peakAlpha: Float,
)

private data class StepBackdropPalette(
    val stop0: Color,
    val stop1: Color,
    val stop2: Color,
    val stop3: Color,
    val stop4: Color,
    val stop2Pos: Float,
    val gradientTransformA: Float,
    val gradientTransformB: Float,
    val gradientTransformTx: Float,
    val radialGlows: List<RadialGlowSpec> = emptyList(),
    val bottomScrimColor: Color,
    val bottomScrimAlpha: Float,
    val bottomScrimTopFraction: Float,
    val frostAlpha: Float,
    val grainStrength: Float,
)

private fun threeStopPalette(
    top: Color,
    middle: Color,
    bottom: Color,
    midStop: Float,
    gradientTransformA: Float,
    gradientTransformB: Float,
    gradientTransformTx: Float,
    radialGlows: List<RadialGlowSpec> = emptyList(),
    bottomScrimColor: Color,
    bottomScrimAlpha: Float,
    bottomScrimTopFraction: Float,
    frostAlpha: Float,
    grainStrength: Float,
): StepBackdropPalette = StepBackdropPalette(
    stop0 = top,
    stop1 = lerp(top, middle, 0.25f / midStop),
    stop2 = middle,
    stop3 = lerp(middle, bottom, (0.62f - midStop) / (1f - midStop)),
    stop4 = bottom,
    stop2Pos = midStop,
    gradientTransformA = gradientTransformA,
    gradientTransformB = gradientTransformB,
    gradientTransformTx = gradientTransformTx,
    radialGlows = radialGlows,
    bottomScrimColor = bottomScrimColor,
    bottomScrimAlpha = bottomScrimAlpha,
    bottomScrimTopFraction = bottomScrimTopFraction,
    frostAlpha = frostAlpha,
    grainStrength = grainStrength,
)

private val StepPalettes = listOf(
    // Step 1: Welcome (pastel lavender -> ice blue -> blush pink + balanced sky/rose/blush blooms)
    threeStopPalette(
        top = OnboardingTokens.PastelLavender,
        middle = OnboardingTokens.PastelIceBlue,
        bottom = OnboardingTokens.PastelBlushPink,
        midStop = 0.52f,
        gradientTransformA = 0.85f,
        gradientTransformB = 0.52f,
        gradientTransformTx = 0.05f,
        radialGlows = listOf(
            RadialGlowSpec(
                centerXFraction = 0.20f,
                centerYFraction = 0.28f,
                radiusMinDimFraction = 0.42f,
                color = OnboardingTokens.PastelSkyBlue,
                peakAlpha = 0.55f,
            ),
            RadialGlowSpec(
                centerXFraction = 0.85f,
                centerYFraction = 0.46f,
                radiusMinDimFraction = 0.42f,
                color = OnboardingTokens.PastelRosePink,
                peakAlpha = 0.48f,
            ),
            RadialGlowSpec(
                centerXFraction = 0.30f,
                centerYFraction = 1.00f,
                radiusMinDimFraction = 0.58f,
                color = OnboardingTokens.PastelSkyBlue,
                peakAlpha = 0.62f,
            ),
            RadialGlowSpec(
                centerXFraction = 0.50f,
                centerYFraction = 0.17f,
                radiusMinDimFraction = 0.44f,
                color = OnboardingTokens.PastelSurfaceBase,
                peakAlpha = 0.34f,
            ),
            RadialGlowSpec(
                centerXFraction = 0.74f,
                centerYFraction = 0.98f,
                radiusMinDimFraction = 0.46f,
                color = OnboardingTokens.PastelBlushPink,
                peakAlpha = 0.58f,
            ),
        ),
        frostAlpha = 0f,
        bottomScrimColor = OnboardingTokens.BackdropDepthWelcome,
        bottomScrimAlpha = 0.18f,
        bottomScrimTopFraction = 0.48f,
        grainStrength = 0.78f,
    ),
    // Step 2: Built to get out of your way (pastel lavender -> rose -> blush + sky blooms)
    threeStopPalette(
        top = OnboardingTokens.PastelLavender,
        middle = OnboardingTokens.PastelRosePink,
        bottom = OnboardingTokens.PastelBlushPink,
        midStop = 0.52f,
        gradientTransformA = 0.85f,
        gradientTransformB = 0.52f,
        gradientTransformTx = 0.05f,
        radialGlows = listOf(
            RadialGlowSpec(
                centerXFraction = 0.78f,
                centerYFraction = 0.32f,
                radiusMinDimFraction = 0.40f,
                color = OnboardingTokens.PastelIceBlue,
                peakAlpha = 0.52f,
            ),
            RadialGlowSpec(
                centerXFraction = 0.26f,
                centerYFraction = 0.74f,
                radiusMinDimFraction = 0.42f,
                color = OnboardingTokens.PastelSkyBlue,
                peakAlpha = 0.46f,
            ),
        ),
        bottomScrimColor = OnboardingTokens.BackdropDepthHighlights,
        bottomScrimAlpha = 0.44f,
        bottomScrimTopFraction = 0.32f,
        frostAlpha = 0f,
        grainStrength = 0.78f,
    ),
    // Step 3: Browse without the noise / Block Ads (pastel sky -> ice -> lavender + lavender/blush blooms)
    threeStopPalette(
        top = OnboardingTokens.PastelSkyBlue,
        middle = OnboardingTokens.PastelIceBlue,
        bottom = OnboardingTokens.PastelLavender,
        midStop = 0.52f,
        gradientTransformA = 0.85f,
        gradientTransformB = 0.52f,
        gradientTransformTx = 0.05f,
        radialGlows = listOf(
            RadialGlowSpec(
                centerXFraction = 0.82f,
                centerYFraction = 0.32f,
                radiusMinDimFraction = 0.42f,
                color = OnboardingTokens.PastelLavender,
                peakAlpha = 0.55f,
            ),
            RadialGlowSpec(
                centerXFraction = 0.20f,
                centerYFraction = 0.74f,
                radiusMinDimFraction = 0.40f,
                color = OnboardingTokens.PastelBlushPink,
                peakAlpha = 0.44f,
            ),
        ),
        bottomScrimColor = OnboardingTokens.BackdropDepthBlockAds,
        bottomScrimAlpha = 0.48f,
        bottomScrimTopFraction = 0.30f,
        frostAlpha = 0f,
        grainStrength = 0.78f,
    ),
    // Step 4: Browse without the noise (pastel ice -> blush -> rose + sky/lavender blooms)
    threeStopPalette(
        top = OnboardingTokens.PastelIceBlue,
        middle = OnboardingTokens.PastelBlushPink,
        bottom = OnboardingTokens.PastelRosePink,
        midStop = 0.52f,
        gradientTransformA = 0.85f,
        gradientTransformB = 0.52f,
        gradientTransformTx = 0.05f,
        radialGlows = listOf(
            RadialGlowSpec(
                centerXFraction = 0.24f,
                centerYFraction = 0.34f,
                radiusMinDimFraction = 0.40f,
                color = OnboardingTokens.PastelSkyBlue,
                peakAlpha = 0.55f,
            ),
            RadialGlowSpec(
                centerXFraction = 0.86f,
                centerYFraction = 0.70f,
                radiusMinDimFraction = 0.42f,
                color = OnboardingTokens.PastelLavender,
                peakAlpha = 0.46f,
            ),
        ),
        bottomScrimColor = OnboardingTokens.BackdropDepthSetDefault,
        bottomScrimAlpha = 0.32f,
        bottomScrimTopFraction = 0.38f,
        frostAlpha = 0f,
        grainStrength = 0.78f,
    ),
    // Step 5: Set Default (sky -> softened lavender -> softened blush -> crisp white + top blooms)
    StepBackdropPalette(
        stop0 = OnboardingTokens.PastelSkyBlue,
        stop1 = lerp(OnboardingTokens.PastelLavender, Color.White, 0.28f),
        stop2 = lerp(OnboardingTokens.PastelBlushPink, Color.White, 0.45f),
        stop3 = OnboardingTokens.PastelSurfaceBase,
        stop4 = Color.White,
        stop2Pos = 0.45f,
        gradientTransformA = 0.15f,
        gradientTransformB = 0.98f,
        gradientTransformTx = 0f,
        radialGlows = listOf(
            RadialGlowSpec(
                centerXFraction = 0.18f,
                centerYFraction = 0.12f,
                radiusMinDimFraction = 0.36f,
                color = OnboardingTokens.PastelSkyBlue,
                peakAlpha = 0.62f,
            ),
            RadialGlowSpec(
                centerXFraction = 0.86f,
                centerYFraction = 0.14f,
                radiusMinDimFraction = 0.38f,
                color = OnboardingTokens.PastelRosePink,
                peakAlpha = 0.60f,
            ),
        ),
        bottomScrimColor = OnboardingTokens.PastelSkyBlue,
        bottomScrimAlpha = 0f,
        bottomScrimTopFraction = 0.50f,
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

private val WelcomeSweepEasing = CubicBezierEasing(0.20f, 0.82f, 0.26f, 1.0f)
private val SplashHarmonizedSky = Color(0xFF87C4FF)
private val SplashHarmonizedBottom = lerp(OnboardingTokens.PastelSkyBlue, OnboardingTokens.PastelBlushPink, 0.22f)

/**
 * Full-bleed onboarding backdrop interpolating Figma pastel gradients with radial color blooms
 * and paper-grain texture across Steps 1–5 using Phase-3 [drawBehind] reads.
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
    val step1IntroProgress = remember {
        Animatable(if (shouldAnimateIntro) 0f else 1f)
    }
    LaunchedEffect(shouldAnimateIntro) {
        if (shouldAnimateIntro) {
            delay(50L)
            step1IntroProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1320, easing = WelcomeSweepEasing),
            )
        } else {
            step1IntroProgress.snapTo(1f)
        }
    }

    val ambientDriftPhase: () -> Float = if (shouldAnimateIntro) {
        val infiniteTransition = rememberInfiniteTransition(label = "welcome_backdrop_drift")
        val phaseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "welcome_backdrop_phase",
        )
        remember(phaseState) { { phaseState.value } }
    } else {
        { 0f }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (size.width <= 0f || size.height <= 0f) return@drawBehind
                val clamped = pageOffsetProvider().coerceIn(0f, StepPalettes.lastIndex.toFloat())
                val baseIndex = floor(clamped).toInt().coerceIn(0, StepPalettes.lastIndex)
                val nextIndex = (baseIndex + 1).coerceAtMost(StepPalettes.lastIndex)
                val fraction = clamped - baseIndex
                val intro = step1IntroProgress.value
                val step1Weight = (1f - clamped).coerceIn(0f, 1f)
                val driftPhase = if (step1Weight > 0.005f) ambientDriftPhase() else 0f

                val from = StepPalettes[baseIndex]
                val to = StepPalettes[nextIndex]
                val rawStop0 = lerp(from.stop0, to.stop0, fraction)
                val rawStop1 = lerp(from.stop1, to.stop1, fraction)
                val rawStop2 = lerp(from.stop2, to.stop2, fraction)
                val rawStop3 = lerp(from.stop3, to.stop3, fraction)
                val rawStop4 = lerp(from.stop4, to.stop4, fraction)
                val splashBlend = (1f - intro) * step1Weight
                val stop0Color = lerp(rawStop0, SplashHarmonizedSky, splashBlend)
                val stop1Color = lerp(rawStop1, SplashHarmonizedSky, splashBlend * 0.92f)
                val stop2Color = lerp(rawStop2, OnboardingTokens.PastelSkyBlue, splashBlend * 0.85f)
                val stop3Color = lerp(rawStop3, OnboardingTokens.PastelIceBlue, splashBlend * 0.72f)
                val stop4Color = lerp(rawStop4, SplashHarmonizedBottom, splashBlend * 0.80f)
                val stop2Pos = from.stop2Pos + (to.stop2Pos - from.stop2Pos) * fraction
                val transformA =
                    from.gradientTransformA + (to.gradientTransformA - from.gradientTransformA) * fraction
                val transformB =
                    from.gradientTransformB + (to.gradientTransformB - from.gradientTransformB) * fraction
                val transformTx =
                    from.gradientTransformTx + (to.gradientTransformTx - from.gradientTransformTx) * fraction
                val bottomScrimColor = lerp(from.bottomScrimColor, to.bottomScrimColor, fraction)
                val bottomScrimAlpha =
                    (from.bottomScrimAlpha + (to.bottomScrimAlpha - from.bottomScrimAlpha) * fraction) *
                        (if (baseIndex == 0) 0.25f + 0.75f * intro else 1f)
                val bottomScrimTop =
                    from.bottomScrimTopFraction + (to.bottomScrimTopFraction - from.bottomScrimTopFraction) * fraction
                val frostAlpha = from.frostAlpha + (to.frostAlpha - from.frostAlpha) * fraction
                val grainStrength =
                    (from.grainStrength + (to.grainStrength - from.grainStrength) * fraction) *
                        (1f - 0.55f * splashBlend)

                if (stop0Color == stop2Color && stop2Color == stop4Color) {
                    drawRect(color = stop0Color)
                } else if (transformA == 0f && transformB == 1f && transformTx == 0f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to stop0Color,
                            0.25f to stop1Color,
                            stop2Pos to stop2Color,
                            0.62f to stop3Color,
                            1f to stop4Color,
                        ),
                    )
                } else {
                    val gx = transformA / size.width
                    val gy = transformB / size.height
                    val lenSq = gx * gx + gy * gy
                    if (lenSq > 0f) {
                        drawRect(
                            brush = Brush.linearGradient(
                                0f to stop0Color,
                                0.25f to stop1Color,
                                stop2Pos to stop2Color,
                                0.62f to stop3Color,
                                1f to stop4Color,
                                start = Offset(
                                    x = (-transformTx * gx) / lenSq,
                                    y = (-transformTx * gy) / lenSq,
                                ),
                                end = Offset(
                                    x = ((1f - transformTx) * gx) / lenSq,
                                    y = ((1f - transformTx) * gy) / lenSq,
                                ),
                            ),
                        )
                    }
                }

                val fromGlowWeight = if (baseIndex == nextIndex) 1f else 1f - fraction
                if (fromGlowWeight > 0.005f) {
                    from.radialGlows.forEachIndexed { index, spec ->
                        if (baseIndex == 0) {
                            val driftX = 0.024f * cos(driftPhase + index * 1.3f) * intro * step1Weight
                            val driftY = 0.024f * sin(driftPhase + index * 1.1f) * intro * step1Weight
                            val isRightPinkSweep = index == 1 || index == 4
                            val sweepOffsetX = if (isRightPinkSweep) 0.10f * (1f - intro) else 0f
                            val sweepOffsetY = if (isRightPinkSweep) 0.24f * (1f - intro) else 0.06f * (1f - intro)
                            val introAlphaScale = if (isRightPinkSweep) 0.24f + 0.76f * intro else 0.16f + 0.84f * intro
                            drawRadialGlow(
                                spec = spec,
                                weight = fromGlowWeight * introAlphaScale,
                                offsetX = driftX + sweepOffsetX,
                                offsetY = driftY + sweepOffsetY,
                            )
                        } else {
                            drawRadialGlow(spec = spec, weight = fromGlowWeight)
                        }
                    }
                }
                if (baseIndex != nextIndex && fraction > 0.005f) {
                    to.radialGlows.forEach { spec ->
                        drawRadialGlow(spec = spec, weight = fraction)
                    }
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

                if (bottomScrimAlpha > 0.005f) {
                    val topStop = bottomScrimTop.coerceIn(0f, 0.95f)
                    val midLowStop = topStop + (1f - topStop) * 0.42f
                    val midHighStop = topStop + (1f - topStop) * 0.74f
                    drawRect(
                        brush = Brush.verticalGradient(
                            topStop to Color.Transparent,
                            midLowStop to bottomScrimColor.copy(alpha = bottomScrimAlpha * 0.28f),
                            midHighStop to bottomScrimColor.copy(alpha = bottomScrimAlpha * 0.72f),
                            1f to bottomScrimColor.copy(alpha = bottomScrimAlpha),
                        ),
                    )
                }

                if (grainStrength > 0.005f) {
                    drawRect(brush = grainBrush, alpha = grainStrength)
                }
            },
    )
}

private fun DrawScope.drawRadialGlow(
    spec: RadialGlowSpec,
    weight: Float,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
) {
    val peakAlpha = spec.peakAlpha * weight
    if (peakAlpha <= 0.005f) return
    val center = Offset(
        x = size.width * (spec.centerXFraction + offsetX),
        y = size.height * (spec.centerYFraction + offsetY),
    )
    val radius = size.minDimension * spec.radiusMinDimFraction
    if (radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            0f to spec.color.copy(alpha = peakAlpha),
            0.55f to spec.color.copy(alpha = peakAlpha * 0.35f),
            1f to spec.color.copy(alpha = 0f),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

@ThemePreviews
@Composable
private fun OnboardingBackdropPreview() {
    OopsTheme {
        OnboardingBackdrop(pageOffsetProvider = { 0f })
    }
}

@ThemePreviews
@Composable
private fun OnboardingBackdropHighlightsPreview() {
    OopsTheme {
        OnboardingBackdrop(pageOffsetProvider = { 1f })
    }
}

@ThemePreviews
@Composable
private fun OnboardingBackdropBangsPreview() {
    OopsTheme {
        OnboardingBackdrop(pageOffsetProvider = { 2f })
    }
}

@ThemePreviews
@Composable
private fun OnboardingBackdropBlockAdsPreview() {
    OopsTheme {
        OnboardingBackdrop(pageOffsetProvider = { 3f })
    }
}

@ThemePreviews
@Composable
private fun OnboardingBackdropSetDefaultPreview() {
    OopsTheme {
        OnboardingBackdrop(pageOffsetProvider = { 4f })
    }
}
