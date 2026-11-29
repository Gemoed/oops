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

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.BrowserStandardEasing
import kotlinx.coroutines.delay

enum class PostSplashEntryMode {
    NONE,
    AUTO_OPEN_SEARCH,
    DIRECT_LANDING,
}

@Composable
internal fun rememberAreAnimationsEnabled(): Boolean {
    val isInspectionMode = LocalInspectionMode.current
    return remember(isInspectionMode) {
        if (isInspectionMode) {
            false
        } else {
            runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
        }
    }
}

/**
 * Post-splash atmospheric entry overlay rendered immediately after the system splash dismisses:
 * - [PostSplashEntryMode.DIRECT_LANDING]: Mode B luminous atmospheric dissolve directly into the
 *   active webpage or empty stage while keeping the bottom bar settled in place.
 * - [PostSplashEntryMode.AUTO_OPEN_SEARCH]: Mode A top radial atmospheric glow behind the
 *   auto-opened search sheet and keyboard.
 */
@Composable
fun PostSplashEntryOverlay(
    mode: PostSplashEntryMode,
    onDirectLandingFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkSurface = surfaceColor.red < 0.5f && surfaceColor.green < 0.5f && surfaceColor.blue < 0.5f

    when (mode) {
        PostSplashEntryMode.NONE -> Unit

        PostSplashEntryMode.DIRECT_LANDING -> {
            var visible by remember { mutableStateOf(true) }
            LaunchedEffect(animationsEnabled) {
                if (!animationsEnabled) {
                    visible = false
                    onDirectLandingFinished()
                } else {
                    visible = false
                    delay(DIRECT_LANDING_DISSOLVE_MS.toLong())
                    onDirectLandingFinished()
                }
            }
            AnimatedVisibility(
                visible = visible,
                enter = EnterTransition.None,
                exit = if (animationsEnabled) {
                    fadeOut(
                        animationSpec = tween(
                            durationMillis = DIRECT_LANDING_DISSOLVE_MS,
                            easing = BrowserStandardEasing,
                        ),
                    )
                } else {
                    ExitTransition.None
                },
                modifier = modifier.fillMaxSize(),
            ) {
                DirectLandingAtmosphericVeil(
                    surfaceColor = surfaceColor,
                    isDarkSurface = isDarkSurface,
                )
            }
        }

        PostSplashEntryMode.AUTO_OPEN_SEARCH -> {
            TopAtmosphericGlowScrim(modifier = modifier.fillMaxSize())
        }
    }
}

@Composable
private fun DirectLandingAtmosphericVeil(
    surfaceColor: Color,
    isDarkSurface: Boolean,
    modifier: Modifier = Modifier,
) {
    val accentTint = if (isDarkSurface) {
        Color(0xFF2B245A).copy(alpha = 0.38f)
    } else {
        Color(0xFFDCD8F8).copy(alpha = 0.45f)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceColor.copy(alpha = 0.72f)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to accentTint,
                        0.65f to surfaceColor.copy(alpha = 0.18f),
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.12f),
                    radius = maxOf(size.width, size.height) * 0.78f,
                ),
            )
        }
    }
}

@Composable
internal fun TopAtmosphericGlowScrim(
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        drawRect(color = Color.Black.copy(alpha = 0.48f))
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF2B245A).copy(alpha = 0.52f),
                    0.45f to Color(0xFF1A143A).copy(alpha = 0.28f),
                    1.0f to Color.Transparent,
                ),
                center = Offset(width * 0.5f, height * 0.04f),
                radius = maxOf(width * 0.95f, height * 0.45f),
            ),
        )
    }
}

private const val DIRECT_LANDING_DISSOLVE_MS = 280

@ThemePreviews
@Composable
private fun PostSplashDirectLandingVeilPreview() {
    LoreTheme {
        val surfaceColor = MaterialTheme.colorScheme.surface
        val isDark = surfaceColor.red < 0.5f && surfaceColor.green < 0.5f && surfaceColor.blue < 0.5f
        DirectLandingAtmosphericVeil(
            surfaceColor = surfaceColor,
            isDarkSurface = isDark,
        )
    }
}

@ThemePreviews
@Composable
private fun PostSplashAutoOpenGlowPreview() {
    LoreTheme {
        TopAtmosphericGlowScrim()
    }
}
