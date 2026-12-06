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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.onboarding.impl.OnboardingStep
import com.common.lore.feature.onboarding.impl.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import androidx.compose.ui.graphics.lerp as lerpColor

private const val DOT_COUNT = 4
private val PrimaryActionBlue = Color(0xFF0C4BF2)
private val StepIndicatorColors = listOf(
    Color(0xFFD6546A), // Step 2: Editorial coral-rose
    Color(0xFF6B62D6), // Step 3: Dusk periwinkle
    Color(0xFF2F84EB), // Step 4: Azure sky
    Color(0xFF0C4BF2), // Step 5: Set default cobalt
)

/**
 * Smooth, rounded sinusoidal wave top edge matching Figma Page 5 (`03`–`06`).
 */
internal class SmoothWaveTopShape(
    private val waveHeight: Dp = 5.dp,
    private val waveCount: Int = 11,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val ampPx = with(density) { waveHeight.toPx() }.coerceAtMost(size.height * 0.22f)
        val samples = 144
        val path = Path().apply {
            moveTo(0f, ampPx)
            for (i in 0..samples) {
                val fraction = i.toFloat() / samples
                val x = size.width * fraction
                val y = ampPx * 0.5f * (1f + cos(fraction * waveCount * 2f * PI.toFloat()))
                lineTo(x, y)
            }
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Shared onboarding bottom bar hosting bottom actions across Steps 2–5 with uniform default
 * paddings, medium button height, zero button icons, and an opaque smooth wavy container.
 * Smoothly reveals as the user advances past Step 1.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OnboardingBottomBar(
    currentStep: OnboardingStep,
    isPrimaryCtaEnabled: Boolean,
    pageOffsetProvider: () -> Float,
    onPrimaryAction: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonHeight = ButtonDefaults.MediumContainerHeight
    val buttonPadding = ButtonDefaults.contentPaddingFor(buttonHeight)
    val buttonTextStyle = ButtonDefaults.textStyleFor(buttonHeight)

    val ctaText = stringResource(
        when (currentStep) {
            OnboardingStep.WELCOME,
            OnboardingStep.HIGHLIGHTS,
            -> R.string.feature_onboarding_impl_lets_go

            OnboardingStep.BANGS_SHOWCASE,
            OnboardingStep.BLOCK_ADS,
            -> R.string.feature_onboarding_impl_next

            OnboardingStep.SET_DEFAULT -> R.string.feature_onboarding_impl_set_default
        },
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val reveal = pageOffsetProvider().coerceIn(0f, 1f)
                alpha = reveal
                translationY = size.height * (1f - reveal)
            },
    ) {
        Surface(
            shape = SmoothWaveTopShape(),
            color = Color.White,
            shadowElevation = 14.dp,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    shadowElevation = 14.dp.toPx()
                    shape = SmoothWaveTopShape()
                    ambientShadowColor = Color(0xFF161336)
                    spotShadowColor = Color(0xFF161336)
                },
        ) {}

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            if (currentStep == OnboardingStep.SET_DEFAULT) {
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .heightIn(min = buttonHeight),
                    contentPadding = buttonPadding,
                ) {
                    Text(
                        text = stringResource(R.string.feature_onboarding_impl_skip),
                        style = buttonTextStyle,
                        color = PrimaryActionBlue,
                        maxLines = 1,
                    )
                }
            }

            OnboardingDotIndicator(
                pageOffsetProvider = pageOffsetProvider,
                modifier = Modifier.align(Alignment.Center),
            )

            Button(
                onClick = onPrimaryAction,
                enabled = isPrimaryCtaEnabled,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryActionBlue,
                    contentColor = Color.White,
                    disabledContainerColor = PrimaryActionBlue.copy(alpha = 0.38f),
                    disabledContentColor = Color.White.copy(alpha = 0.72f),
                ),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .heightIn(min = buttonHeight),
                contentPadding = buttonPadding,
            ) {
                Text(
                    text = ctaText,
                    style = buttonTextStyle,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun OnboardingDotIndicator(
    pageOffsetProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val dotDiameter = 6.dp
    val activePillWidth = 14.dp
    val gap = 6.dp
    val totalWidth = activePillWidth + dotDiameter * (DOT_COUNT - 1) + gap * (DOT_COUNT - 1)

    Canvas(
        modifier = modifier
            .width(totalWidth)
            .height(dotDiameter),
    ) {
        val dotPx = dotDiameter.toPx()
        val activePx = activePillWidth.toPx()
        val gapPx = gap.toPx()
        val radiusPx = dotPx / 2f
        val barProgress = (pageOffsetProvider() - 1f).coerceIn(0f, (DOT_COUNT - 1).toFloat())
        val baseIndex = floor(barProgress).toInt().coerceIn(0, StepIndicatorColors.lastIndex)
        val nextIndex = (baseIndex + 1).coerceAtMost(StepIndicatorColors.lastIndex)
        val colorFraction = barProgress - baseIndex
        val activePageColor = lerpColor(
            StepIndicatorColors[baseIndex],
            StepIndicatorColors[nextIndex],
            colorFraction,
        )
        val inactivePageColor = activePageColor.copy(alpha = 0.24f)

        var cursorX = 0f
        for (dotIndex in 0 until DOT_COUNT) {
            val activeWeight = (1f - abs(barProgress - dotIndex)).coerceIn(0f, 1f)
            val widthPx = dotPx + (activePx - dotPx) * activeWeight
            val color = lerpColor(inactivePageColor, activePageColor, activeWeight)
            drawRoundRect(
                color = color,
                topLeft = Offset(cursorX, 0f),
                size = Size(widthPx, dotPx),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
            )
            cursorX += widthPx + gapPx
        }
    }
}

@ThemePreviews
@Composable
private fun OnboardingBottomBarStep5Preview() {
    LoreTheme {
        OnboardingBottomBar(
            currentStep = OnboardingStep.SET_DEFAULT,
            isPrimaryCtaEnabled = true,
            pageOffsetProvider = { 4f },
            onPrimaryAction = {},
            onSkip = {},
        )
    }
}
