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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.feature.onboarding.impl.OnboardingStep
import com.common.oops.feature.onboarding.impl.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.lerp as lerpColor

private const val DOT_COUNT = 3
private val BottomBarWaveShape = SmoothWaveTopShape()
private val BottomBarTopHairlineColor = Color.White.copy(alpha = 0.72f)
private val BottomBarSoftLipTopColor = Color.Transparent
private val BottomBarSoftLipBottomColor = OnboardingTokens.InkCardPrimary.copy(alpha = 0.08f)

private fun resolveStepColor(
    colors: List<Color>,
    pageOffset: Float,
): Color {
    val barProgress = (pageOffset - 1f).coerceIn(0f, (colors.size - 1).toFloat())
    val baseIndex = floor(barProgress).toInt().coerceIn(0, colors.lastIndex)
    val nextIndex = (baseIndex + 1).coerceAtMost(colors.lastIndex)
    return lerpColor(colors[baseIndex], colors[nextIndex], barProgress - baseIndex)
}

private fun buildWaveTopPath(
    size: Size,
    ampPx: Float,
    waveCount: Int = OnboardingTokens.BottomBarWaveCount,
    samples: Int = 144,
): Path = Path().apply {
    moveTo(0f, ampPx)
    for (i in 0..samples) {
        val fraction = i.toFloat() / samples
        val x = size.width * fraction
        val y = ampPx * 0.5f * (1f + cos(fraction * waveCount * 2f * PI.toFloat()))
        lineTo(x, y)
    }
}

/**
 * Smooth, rounded sinusoidal wave top edge matching Figma Page 5 (`03`–`06`).
 */
internal class SmoothWaveTopShape(
    private val waveHeight: Dp = OnboardingTokens.BottomBarWaveHeight,
    private val waveCount: Int = OnboardingTokens.BottomBarWaveCount,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val ampPx = with(density) { waveHeight.toPx() }.coerceAtMost(size.height * 0.22f)
        val path = buildWaveTopPath(size = size, ampPx = ampPx, waveCount = waveCount).apply {
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Shared onboarding bottom bar hosting bottom actions across Steps 2–4 with uniform default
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
            OnboardingStep.WELCOME, OnboardingStep.HIGHLIGHTS -> R.string.feature_onboarding_impl_highlights_cta
            OnboardingStep.BLOCK_ADS -> R.string.feature_onboarding_impl_next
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
            }
            .drawWithCache {
                val ampPx = OnboardingTokens.BottomBarWaveHeight
                    .toPx()
                    .coerceAtMost(size.height * 0.22f)
                val topWavePath = buildWaveTopPath(
                    size = size,
                    ampPx = ampPx,
                    waveCount = OnboardingTokens.BottomBarWaveCount,
                )
                val fillPath = Path().apply {
                    addPath(topWavePath)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                val hairlineStroke = Stroke(width = 1.dp.toPx())
                val lipHeight = (ampPx * 2.2f).coerceAtLeast(10.dp.toPx())
                val softLipBrush = Brush.verticalGradient(
                    0f to BottomBarSoftLipTopColor,
                    1f to BottomBarSoftLipBottomColor,
                    startY = 0f,
                    endY = lipHeight,
                )
                onDrawBehind {
                    drawPath(
                        path = fillPath,
                        color = resolveStepColor(
                            OnboardingTokens.BottomBarContainerColors,
                            pageOffsetProvider(),
                        ),
                    )
                    drawRect(
                        brush = softLipBrush,
                        topLeft = Offset.Zero,
                        size = Size(size.width, lipHeight),
                        alpha = 0.28f,
                    )
                    drawPath(
                        path = topWavePath,
                        color = BottomBarTopHairlineColor,
                        style = hairlineStroke,
                    )
                }
            },
    ) {
        OnboardingBottomBarRow(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    horizontal = OnboardingTokens.BottomBarHorizontalPadding,
                    vertical = OnboardingTokens.BottomBarVerticalPadding,
                ),
            startAction = {
                if (currentStep == OnboardingStep.SET_DEFAULT) {
                    TextButton(
                        onClick = onSkip,
                        shape = CircleShape,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = OnboardingTokens.ActionCobalt,
                        ),
                        modifier = Modifier.heightIn(min = buttonHeight),
                        contentPadding = buttonPadding,
                    ) {
                        Text(
                            text = stringResource(R.string.feature_onboarding_impl_skip),
                            style = buttonTextStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier)
                }
            },
            centerIndicator = {
                OnboardingDotIndicator(pageOffsetProvider = pageOffsetProvider)
            },
            endAction = {
                Button(
                    onClick = onPrimaryAction,
                    enabled = isPrimaryCtaEnabled,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OnboardingTokens.ActionCobalt,
                        contentColor = Color.White,
                        disabledContainerColor = OnboardingTokens.ActionCobalt.copy(alpha = 0.38f),
                        disabledContentColor = Color.White.copy(alpha = 0.72f),
                    ),
                    modifier = Modifier.heightIn(min = buttonHeight),
                    contentPadding = buttonPadding,
                ) {
                    Text(
                        text = ctaText,
                        style = buttonTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        )
    }
}

@Composable
private fun OnboardingBottomBarRow(
    startAction: @Composable () -> Unit,
    centerIndicator: @Composable () -> Unit,
    endAction: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier,
        content = {
            startAction()
            centerIndicator()
            endAction()
        },
    ) { measurables, constraints ->
        val slotGapPx = OnboardingTokens.BottomBarSlotClearance.roundToPx()
        val maxWidth = constraints.maxWidth
        val looseConstraints = Constraints(maxWidth = maxWidth, maxHeight = constraints.maxHeight)

        val indicatorPlaceable = measurables[1].measure(looseConstraints)
        val remainingForButtons = (maxWidth - indicatorPlaceable.width - slotGapPx * 2).coerceAtLeast(0)
        val startPlaceable = measurables[0].measure(
            Constraints(maxWidth = remainingForButtons, maxHeight = constraints.maxHeight),
        )
        val endMaxWidth = (remainingForButtons - startPlaceable.width).coerceAtLeast(0)
        val endPlaceable = measurables[2].measure(
            Constraints(maxWidth = endMaxWidth, maxHeight = constraints.maxHeight),
        )

        val layoutHeight = max(
            indicatorPlaceable.height,
            max(startPlaceable.height, endPlaceable.height),
        ).coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(width = maxWidth, height = layoutHeight) {
            val startX = 0
            val endX = maxWidth - endPlaceable.width

            val minIndicatorX = if (startPlaceable.width > 0) startPlaceable.width + slotGapPx else 0
            val maxIndicatorX = (endX - slotGapPx - indicatorPlaceable.width).coerceAtLeast(minIndicatorX)
            val centeredIndicatorX = ((maxWidth - indicatorPlaceable.width) / 2f).roundToInt()
            val indicatorX = centeredIndicatorX.coerceIn(minIndicatorX, maxIndicatorX)

            if (startPlaceable.width > 0) {
                startPlaceable.placeRelative(
                    x = startX,
                    y = (layoutHeight - startPlaceable.height) / 2,
                )
            }
            indicatorPlaceable.placeRelative(
                x = indicatorX,
                y = (layoutHeight - indicatorPlaceable.height) / 2,
            )
            endPlaceable.placeRelative(
                x = endX,
                y = (layoutHeight - endPlaceable.height) / 2,
            )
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

    Spacer(
        modifier = modifier
            .width(totalWidth)
            .height(dotDiameter)
            .drawWithCache {
                val dotPx = dotDiameter.toPx()
                val activePx = activePillWidth.toPx()
                val gapPx = gap.toPx()
                val cornerRadius = CornerRadius(dotPx / 2f, dotPx / 2f)

                onDrawBehind {
                    val pageOffset = pageOffsetProvider()
                    val barProgress = (pageOffset - 1f).coerceIn(0f, (DOT_COUNT - 1).toFloat())
                    val activePageColor = resolveStepColor(OnboardingTokens.StepIndicatorColors, pageOffset)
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
                            cornerRadius = cornerRadius,
                        )
                        cursorX += widthPx + gapPx
                    }
                }
            },
    )
}

@ThemePreviews
@Composable
private fun OnboardingBottomBarStep2Preview() {
    OopsTheme {
        OnboardingBottomBar(
            currentStep = OnboardingStep.HIGHLIGHTS,
            isPrimaryCtaEnabled = true,
            pageOffsetProvider = { 1f },
            onPrimaryAction = {},
            onSkip = {},
        )
    }
}

@ThemePreviews
@Composable
private fun OnboardingBottomBarStep3Preview() {
    OopsTheme {
        OnboardingBottomBar(
            currentStep = OnboardingStep.BLOCK_ADS,
            isPrimaryCtaEnabled = true,
            pageOffsetProvider = { 2f },
            onPrimaryAction = {},
            onSkip = {},
        )
    }
}

@ThemePreviews
@Composable
private fun OnboardingBottomBarStep4Preview() {
    OopsTheme {
        OnboardingBottomBar(
            currentStep = OnboardingStep.SET_DEFAULT,
            isPrimaryCtaEnabled = true,
            pageOffsetProvider = { 3f },
            onPrimaryAction = {},
            onSkip = {},
        )
    }
}
