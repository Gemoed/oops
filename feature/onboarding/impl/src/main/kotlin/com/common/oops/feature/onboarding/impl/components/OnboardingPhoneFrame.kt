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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PhoneFrameOuterShape = RoundedCornerShape(
    topStart = OnboardingTokens.PhoneFrameOuterCorner,
    topEnd = OnboardingTokens.PhoneFrameOuterCorner,
)
private val PhoneFrameInnerShape = RoundedCornerShape(
    topStart = OnboardingTokens.PhoneFrameInnerCorner,
    topEnd = OnboardingTokens.PhoneFrameInnerCorner,
)
private val PhoneFrameSoftShadowColor = OnboardingTokens.InkCardPrimary.copy(alpha = 0.08f)
private val SignalHeightsDp = listOf(4.dp, 6.dp, 8.dp, 10.dp)

/**
 * Reusable miniature phone bezel showcasing live interactive previews of Oops inside a sleek
 * device frame extending behind the bottom bar, with side hardware buttons and status bar glyphs
 * rendered in [Modifier.drawWithCache].
 */
@Composable
internal fun OnboardingPhoneFrame(
    darkStatusBar: Boolean,
    statusBarBackgroundColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val hardwareButtonColor = OnboardingTokens.PhoneFrameHardwareButtonColor

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                val btnWidthPx = 3.dp.toPx()
                val btnRadius = CornerRadius(btnWidthPx, btnWidthPx)
                val volHeightPx = 36.dp.toPx()
                val volGapPx = 12.dp.toPx()
                val powerHeightPx = 46.dp.toPx()
                val volStartY = (size.height - (volHeightPx * 2 + volGapPx)) * 0.34f
                val powerStartY = (size.height - powerHeightPx) * 0.36f
                val rightX = (size.width - btnWidthPx).coerceAtLeast(0f)

                val haloRadiusPx = OnboardingTokens.PhoneFrameOuterCorner.toPx() + 1.5.dp.toPx()
                val haloCorner = CornerRadius(haloRadiusPx, haloRadiusPx)
                val haloStroke = Stroke(width = 3.dp.toPx())
                val haloLeft = btnWidthPx - 0.5.dp.toPx()
                val haloWidth = (size.width - haloLeft * 2f).coerceAtLeast(0f)

                onDrawBehind {
                    // Left-side volume buttons
                    drawRoundRect(
                        color = hardwareButtonColor,
                        topLeft = Offset(0f, volStartY),
                        size = Size(btnWidthPx, volHeightPx),
                        cornerRadius = btnRadius,
                    )
                    drawRoundRect(
                        color = hardwareButtonColor,
                        topLeft = Offset(0f, volStartY + volHeightPx + volGapPx),
                        size = Size(btnWidthPx, volHeightPx),
                        cornerRadius = btnRadius,
                    )
                    // Right-side power button
                    drawRoundRect(
                        color = hardwareButtonColor,
                        topLeft = Offset(rightX, powerStartY),
                        size = Size(btnWidthPx, powerHeightPx),
                        cornerRadius = btnRadius,
                    )
                    // Soft halo replacing expensive 16dp non-flat hardware shadows during slides
                    drawRoundRect(
                        color = PhoneFrameSoftShadowColor,
                        topLeft = Offset(haloLeft, 1.dp.value),
                        size = Size(haloWidth, size.height),
                        cornerRadius = haloCorner,
                        style = haloStroke,
                    )
                }
            },
    ) {
        Surface(
            shape = PhoneFrameOuterShape,
            color = Color.White,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp)
                .border(
                    width = 1.dp,
                    color = OnboardingTokens.PhoneFrameBezelBorderColor,
                    shape = PhoneFrameOuterShape,
                ),
        ) {
            if (statusBarBackgroundColor == Color.Transparent) {
                Box(
                    modifier = Modifier
                        .padding(
                            start = OnboardingTokens.PhoneFrameBezelPadding,
                            end = OnboardingTokens.PhoneFrameBezelPadding,
                            top = OnboardingTokens.PhoneFrameBezelPadding,
                        )
                        .clip(PhoneFrameInnerShape),
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        content = content,
                    )
                    MiniDeviceStatusBar(
                        lightContent = darkStatusBar,
                        backgroundColor = Color.Transparent,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .padding(
                            start = OnboardingTokens.PhoneFrameBezelPadding,
                            end = OnboardingTokens.PhoneFrameBezelPadding,
                            top = OnboardingTokens.PhoneFrameBezelPadding,
                        )
                        .clip(PhoneFrameInnerShape)
                        .background(statusBarBackgroundColor),
                ) {
                    MiniDeviceStatusBar(
                        lightContent = darkStatusBar,
                        backgroundColor = statusBarBackgroundColor,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniDeviceStatusBar(
    lightContent: Boolean,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
) {
    val fg = if (lightContent) Color.White else OnboardingTokens.PhoneFrameDarkInk
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "9:41",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = fg,
        )
        // Signal bars (4) + gap (4dp) + battery (16x9dp) drawn in a single cached draw pass
        Spacer(
            modifier = Modifier
                .size(width = 32.5.dp, height = 10.dp)
                .drawWithCache {
                    val barW = 2.dp.toPx()
                    val barGap = 1.5.dp.toPx()
                    val barRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    val barHeights = FloatArray(SignalHeightsDp.size) { index ->
                        SignalHeightsDp[index].toPx()
                    }
                    val signalEndX = SignalHeightsDp.size * barW + (SignalHeightsDp.size - 1) * barGap
                    val batteryLeft = signalEndX + 4.dp.toPx()
                    val batteryW = 16.dp.toPx()
                    val batteryH = 9.dp.toPx()
                    val batteryTop = (size.height - batteryH) * 0.5f
                    val batteryStroke = Stroke(width = 1.dp.toPx())
                    val batteryOuterRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                    val batteryInset = 1.5.dp.toPx()
                    val batteryOutlineColor = fg.copy(alpha = 0.8f)

                    onDrawBehind {
                        var x = 0f
                        for (i in barHeights.indices) {
                            val h = barHeights[i]
                            drawRoundRect(
                                color = fg,
                                topLeft = Offset(x, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = barRadius,
                            )
                            x += barW + barGap
                        }
                        drawRoundRect(
                            color = batteryOutlineColor,
                            topLeft = Offset(batteryLeft, batteryTop),
                            size = Size(batteryW, batteryH),
                            cornerRadius = batteryOuterRadius,
                            style = batteryStroke,
                        )
                        drawRoundRect(
                            color = fg,
                            topLeft = Offset(batteryLeft + batteryInset, batteryTop + batteryInset),
                            size = Size(
                                (batteryW - batteryInset * 2f).coerceAtLeast(0f),
                                (batteryH - batteryInset * 2f).coerceAtLeast(0f),
                            ),
                            cornerRadius = barRadius,
                        )
                    }
                },
        )
    }
}
