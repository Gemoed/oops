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
package com.common.oops.feature.browser.impl.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.ui.OopsMotion
import com.common.oops.core.ui.rememberAreAnimationsEnabled
import com.common.oops.feature.browser.api.PostSplashEntryMode
import kotlinx.coroutines.delay

/**
 * Post-splash atmospheric entry overlay rendered immediately after the system splash dismisses:
 * - [PostSplashEntryMode.DIRECT_LANDING]: Mode B luminous atmospheric dissolve directly into the
 *   active webpage or empty stage while keeping the bottom bar settled in place.
 * - [PostSplashEntryMode.AUTO_OPEN_SEARCH]: Mode A top radial atmospheric glow behind the
 *   auto-opened search sheet and keyboard.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PostSplashEntryOverlay(
    mode: PostSplashEntryMode,
    onDirectLandingFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val dissolveEffectsSpec = OopsMotion.expressive.slowEffectsSpec<Float>()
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
                    fadeOut(animationSpec = dissolveEffectsSpec)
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
    val baseTint = surfaceColor.copy(alpha = 0.72f)
    val midTint = surfaceColor.copy(alpha = 0.18f)
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val gradient = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to accentTint,
                        0.65f to midTint,
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.12f),
                    radius = maxOf(size.width, size.height).coerceAtLeast(1f) * 0.78f,
                )
                onDrawBehind {
                    drawRect(color = baseTint)
                    drawRect(brush = gradient)
                }
            },
    )
}

@Composable
internal fun TopAtmosphericGlowScrim(
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height
                val backdropScrim = Color.Black.copy(alpha = 0.48f)
                val radialGlow = if (width > 0f && height > 0f) {
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF2B245A).copy(alpha = 0.52f),
                            0.45f to Color(0xFF1A143A).copy(alpha = 0.28f),
                            1.0f to Color.Transparent,
                        ),
                        center = Offset(width * 0.5f, height * 0.04f),
                        radius = maxOf(width * 0.95f, height * 0.45f),
                    )
                } else {
                    null
                }
                onDrawBehind {
                    if (radialGlow == null) return@onDrawBehind
                    drawRect(color = backdropScrim)
                    drawRect(brush = radialGlow)
                }
            },
    )
}

private const val DIRECT_LANDING_DISSOLVE_MS = 240

@ThemePreviews
@Composable
private fun PostSplashDirectLandingVeilPreview() {
    OopsTheme {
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
    OopsTheme {
        TopAtmosphericGlowScrim()
    }
}
