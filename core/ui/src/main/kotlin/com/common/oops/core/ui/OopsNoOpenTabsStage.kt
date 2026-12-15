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
package com.common.oops.core.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.common.oops.core.designsystem.component.OopsAtmosphericBackdrop
import com.common.oops.core.designsystem.component.fluid.LocalFluidBackdropController
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews

/**
 * Shared full-bleed atmospheric No Open Tabs stage hosting [OopsAtmosphericBackdrop] and the
 * centered [InteractiveOopsEmblem], reusable across both the Browser start state and Tab Switcher.
 */
@Composable
fun OopsNoOpenTabsStage(
    animateLogoEntry: Boolean,
    emblemContentDescription: String,
    modifier: Modifier = Modifier,
    bottomChromeClearance: Dp = 32.dp,
    renderBackdrop: Boolean = true,
    applySystemBarsEffect: Boolean = true,
    onEmblemEntryConsumed: () -> Unit = {},
) {
    val isInspectionMode = LocalInspectionMode.current
    if (applySystemBarsEffect && !isInspectionMode) {
        AtmosphericSystemBarsEffect()
    }

    val fluidController = LocalFluidBackdropController.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val systemReducedMotion = remember(context, isInspectionMode) {
        if (isInspectionMode) false else context.isReducedMotionEnabled()
    }
    val reducedMotion = systemReducedMotion || (fluidController?.isReducedMotion == true)
    val emblemHaptics = rememberOopsEmblemHaptics(reducedMotion = reducedMotion)
    val navBottomInsets = WindowInsets.navigationBars
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    val navBottomPx = navBottomInsets.getBottom(density).toFloat()
    val bottomExclusionPx = navBottomPx + with(density) { (bottomChromeClearance * 2.2f).toPx() }

    val windowSize = LocalWindowInfo.current.containerSize
    val containerWidthDp = with(density) { windowSize.width.toDp() }
    val containerHeightDp = with(density) { windowSize.height.toDp() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(fluidController, emblemHaptics, bottomExclusionPx) {
                if (fluidController == null) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    if (down.position.y >= size.height - bottomExclusionPx) {
                        return@awaitEachGesture
                    }
                    down.consume()
                    emblemHaptics.onBackdropStirStart(down.uptimeMillis)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) break
                            val delta = change.positionChange()
                            if (delta.x != 0f || delta.y != 0f) {
                                fluidController.emitImpulse(
                                    centerX = change.position.x,
                                    centerY = change.position.y,
                                    deltaX = delta.x,
                                    deltaY = delta.y,
                                    viewportWidthPx = size.width.toFloat(),
                                    viewportHeightPx = size.height.toFloat(),
                                    radiusScale = 1.0f,
                                    powerScale = 1.0f,
                                )
                                emblemHaptics.onBackdropStirStep(
                                    deltaXPx = delta.x,
                                    deltaYPx = delta.y,
                                    density = density.density,
                                    nowMs = change.uptimeMillis,
                                )
                            }
                            change.consume()
                        }
                    } finally {
                        emblemHaptics.onBackdropStirEnd()
                    }
                }
            },
    ) {
        if (renderBackdrop) {
            OopsAtmosphericBackdrop(modifier = Modifier.fillMaxSize())
        }

        val shorterDimension = minOf(containerWidthDp, containerHeightDp)
        val emblemSize = (shorterDimension * 0.46f).coerceIn(168.dp, 248.dp)
        val entranceOffsetPx = with(density) { (containerHeightDp * 0.35f).toPx() }
        val initialEntryOffsetPx = if (animateLogoEntry) {
            resolveEmblemEntryOffsetPx(
                entryOffsetPx = entranceOffsetPx,
                reducedMotion = reducedMotion,
            )
        } else {
            0f
        }
        val emblemState = rememberInteractiveOopsEmblemState(
            initialEntryOffsetPx = initialEntryOffsetPx,
        )

        InteractiveOopsEmblem(
            emblemSize = emblemSize,
            animateLogoEntry = animateLogoEntry,
            entryOffsetPx = entranceOffsetPx,
            contentDescriptionText = emblemContentDescription,
            state = emblemState,
            fluidController = fluidController,
            onEmblemEntryConsumed = onEmblemEntryConsumed,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(navBottomInsets)
                .padding(bottom = bottomChromeClearance),
        )
    }
}

/**
 * Forces light status and navigation bar icons while an always-dark atmospheric screen is visible,
 * restoring the previous icon appearance when leaving the screen.
 */
@Composable
fun AtmosphericSystemBarsEffect() {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(view) {
        val window = context.findActivityOrNull()?.window
        if (window == null) {
            onDispose {}
        } else {
            val insetsController = WindowCompat.getInsetsController(window, view)
            val originalLightStatusBars = insetsController.isAppearanceLightStatusBars
            val originalLightNavBars = insetsController.isAppearanceLightNavigationBars
            insetsController.isAppearanceLightStatusBars = false
            insetsController.isAppearanceLightNavigationBars = false

            onDispose {
                insetsController.isAppearanceLightStatusBars = originalLightStatusBars
                insetsController.isAppearanceLightNavigationBars = originalLightNavBars
            }
        }
    }
}

@ThemePreviews
@Composable
private fun OopsNoOpenTabsStagePreview() {
    OopsTheme {
        OopsNoOpenTabsStage(
            animateLogoEntry = false,
            emblemContentDescription = "Oops logo",
        )
    }
}
