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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Reusable miniature phone bezel matching Figma Pages 4 & 5 so Steps 3 and 4 showcase live,
 * interactive previews of Lore inside a sleek device frame extending behind the bottom bar.
 * Includes side hardware buttons (volume on the left, power on the right).
 */
@Composable
internal fun OnboardingPhoneFrame(
    darkStatusBar: Boolean,
    statusBarBackgroundColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val outerShape = RoundedCornerShape(
        topStart = OnboardingTokens.PhoneFrameOuterCorner,
        topEnd = OnboardingTokens.PhoneFrameOuterCorner,
    )
    val innerShape = RoundedCornerShape(
        topStart = OnboardingTokens.PhoneFrameInnerCorner,
        topEnd = OnboardingTokens.PhoneFrameInnerCorner,
    )
    val hardwareButtonColor = OnboardingTokens.PhoneFrameHardwareButtonColor

    Box(modifier = modifier.fillMaxWidth()) {
        // Left-side volume buttons (~35% height)
        Column(
            modifier = Modifier
                .align(BiasAlignment(horizontalBias = -1f, verticalBias = -0.32f)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 36.dp)
                    .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp))
                    .background(hardwareButtonColor),
            )
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 36.dp)
                    .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp))
                    .background(hardwareButtonColor),
            )
        }

        // Right-side power button (~35% height)
        Box(
            modifier = Modifier
                .align(BiasAlignment(horizontalBias = 1f, verticalBias = -0.28f))
                .size(width = 3.dp, height = 46.dp)
                .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                .background(hardwareButtonColor),
        )

        Surface(
            shape = outerShape,
            color = Color.White,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp)
                .border(width = 1.dp, color = OnboardingTokens.PhoneFrameBezelBorderColor, shape = outerShape),
        ) {
            if (statusBarBackgroundColor == Color.Transparent) {
                Box(
                    modifier = Modifier
                        .padding(
                            start = OnboardingTokens.PhoneFrameBezelPadding,
                            end = OnboardingTokens.PhoneFrameBezelPadding,
                            top = OnboardingTokens.PhoneFrameBezelPadding,
                        )
                        .clip(innerShape),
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
                        .clip(innerShape)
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
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                listOf(4.dp, 6.dp, 8.dp, 10.dp).forEach { barHeight ->
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(barHeight)
                            .clip(RoundedCornerShape(1.dp))
                            .background(fg),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(width = 16.dp, height = 9.dp)
                    .border(1.dp, fg.copy(alpha = 0.8f), RoundedCornerShape(2.5.dp))
                    .padding(1.5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(1.dp))
                        .background(fg),
                )
            }
        }
    }
}
