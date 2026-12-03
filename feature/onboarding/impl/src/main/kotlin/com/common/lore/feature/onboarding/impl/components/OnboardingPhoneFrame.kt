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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Reusable miniature phone bezel matching Figma Pages 4 & 5 so Steps 3 and 4 showcase live,
 * interactive previews of Lore inside a sleek device frame extending behind the bottom bar.
 */
@Composable
internal fun OnboardingPhoneFrame(
    darkStatusBar: Boolean,
    statusBarBackgroundColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val outerShape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)
    val innerShape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)

    Surface(
        shape = outerShape,
        color = Color(0xFFF5F6FA),
        shadowElevation = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 1.5.dp, color = Color.White.copy(alpha = 0.90f), shape = outerShape),
    ) {
        Column(
            modifier = Modifier
                .padding(start = 6.dp, end = 6.dp, top = 6.dp)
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

@Composable
private fun MiniDeviceStatusBar(
    lightContent: Boolean,
    backgroundColor: Color,
) {
    val fg = if (lightContent) Color.White else Color(0xFF151824)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .padding(horizontal = 20.dp, vertical = 9.dp),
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
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 14.dp)
                .clip(CircleShape)
                .background(
                    if (lightContent) Color.Black.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.85f),
                ),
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
