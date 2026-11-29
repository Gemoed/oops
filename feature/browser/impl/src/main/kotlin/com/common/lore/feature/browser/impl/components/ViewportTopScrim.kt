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
package com.common.lore.feature.browser.impl.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

/**
 * Subtle non-interactive gradient scrim spanning the system status bar plus a soft feather edge so
 * web content scrolling behind the status bar remains legible across light and dark pages.
 */
@Composable
internal fun ViewportTopScrim(
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
    statusBarHeight: Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
) {
    val baseColor = if (isPrivate) {
        Color.Black
    } else {
        MaterialTheme.colorScheme.surface
    }
    val featherHeight = 18.dp
    val totalHeight = statusBarHeight + featherHeight
    if (totalHeight <= 0.dp) return

    val statusBarStop = if (totalHeight.value > 0f) {
        (statusBarHeight.value / totalHeight.value).coerceIn(0f, 0.92f)
    } else {
        0.5f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .background(
                brush = Brush.verticalGradient(
                    0f to baseColor.copy(alpha = 0.86f),
                    statusBarStop to baseColor.copy(alpha = 0.56f),
                    1f to Color.Transparent,
                ),
            ),
    )
}

@ThemePreviews
@Composable
private fun ViewportTopScrimNormalPreview() {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .background(Color(0xFF4A90E2)),
        ) {
            ViewportTopScrim(
                isPrivate = false,
                statusBarHeight = 28.dp,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun ViewportTopScrimPrivatePreview() {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .background(Color(0xFFEAEAEA)),
        ) {
            ViewportTopScrim(
                isPrivate = true,
                statusBarHeight = 28.dp,
            )
        }
    }
}
