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

import android.content.Context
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
import androidx.compose.ui.Alignment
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
import com.common.oops.core.designsystem.component.LocalAtmosphereFlowController
import com.common.oops.core.designsystem.component.OopsAtmosphericBackdrop
import com.common.oops.core.designsystem.component.rememberIsDarkThemeSurface
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews

/**
 * Shared full-bleed atmospheric No Open Tabs stage hosting the surface-adaptive Candy Land Sky
 * [OopsAtmosphericBackdrop] and the centered interactive 2-lobe Candy Sticker
 * ([EccentricCandyStickerEmblem]), reusable across both the Browser start state and Tab Switcher.
 */
@Composable
fun OopsNoOpenTabsStage(
    animateLogoEntry: Boolean,
    emblemContentDescription: String,
    modifier: Modifier = Modifier,
    bottomChromeClearance: Dp = 32.dp,
    renderBackdrop: Boolean = true,
    applySystemBarsEffect: Boolean = true,
    isPrivateTintActive: Boolean = false,
    onEmblemEntryConsumed: () -> Unit = {},
) {
    val isInspectionMode = LocalInspectionMode.current
    val isDarkSurface = rememberIsDarkThemeSurface()
    val useDarkBackdrop = isDarkSurface || isPrivateTintActive
    if (applySystemBarsEffect && !isInspectionMode) {
        AtmosphericSystemBarsEffect(useDarkBackdrop = useDarkBackdrop)
    }

    val flowController = LocalAtmosphereFlowController.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val systemReducedMotion = remember(context, isInspectionMode) {
        if (isInspectionMode) false else context.isReducedMotionEnabled()
    }
    val reducedMotion = systemReducedMotion || (flowController?.isReducedMotion == true)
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
            .pointerInput(flowController, emblemHaptics, bottomExclusionPx) {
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
                                flowController?.addImpulse(
                                    deltaX = delta.x,
                                    deltaY = delta.y,
                                    viewportWidthPx = size.width.toFloat(),
                                    viewportHeightPx = size.height.toFloat(),
                                    strength = 1.0f,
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
            OopsAtmosphericBackdrop(
                isPrivateTintActive = isPrivateTintActive,
                isDarkSurface = isDarkSurface,
                reducedMotion = reducedMotion,
                modifier = Modifier.fillMaxSize(),
            )
        }

        val shorterDimension = minOf(containerWidthDp, containerHeightDp)
        val emblemSize = (shorterDimension * 0.48f).coerceIn(176.dp, 232.dp)
        // Start just below the bottom edge so the sticker glides smoothly up into rest.
        val entranceOffsetPx = with(density) { (containerHeightDp * 0.52f).toPx() }

        EccentricCandyStickerEmblem(
            contentDescriptionText = emblemContentDescription,
            emblemSize = emblemSize,
            animateLogoEntry = animateLogoEntry,
            entryOffsetPx = entranceOffsetPx,
            reducedMotion = reducedMotion,
            isDarkSurface = useDarkBackdrop,
            flowController = flowController,
            onEmblemEntryConsumed = onEmblemEntryConsumed,
            onGrab = emblemHaptics::onEmblemGrab,
            onDragStep = { deltaX, deltaY, offsetX, offsetY, uptimeMs ->
                emblemHaptics.onEmblemDragStep(
                    deltaXPx = deltaX,
                    deltaYPx = deltaY,
                    offsetXPx = offsetX,
                    offsetYPx = offsetY,
                    density = density.density,
                    nowMs = uptimeMs,
                )
            },
            onTwistDetent = emblemHaptics::onEmblemTwistDetent,
            onRelease = { offsetX, offsetY, rotationDeg, velX, velY ->
                emblemHaptics.onEmblemRelease(
                    offsetXPx = offsetX,
                    offsetYPx = offsetY,
                    rotationDeg = rotationDeg,
                    velocityXPx = velX,
                    velocityYPx = velY,
                    density = density.density,
                )
            },
            modifier = Modifier
                .align(Alignment.Center)
                .windowInsetsPadding(navBottomInsets)
                .padding(bottom = bottomChromeClearance),
        )
    }
}

/**
 * Adapts status and navigation bar icon appearance to match the active Light or Dark
 * Candy Land Sky backdrop, restoring the previous icon appearance when leaving the screen.
 */
@Composable
fun AtmosphericSystemBarsEffect(
    useDarkBackdrop: Boolean = rememberIsDarkThemeSurface(),
) {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(view, useDarkBackdrop) {
        val window = context.findActivityOrNull()?.window
        if (window == null) {
            onDispose {}
        } else {
            val insetsController = WindowCompat.getInsetsController(window, view)
            val originalLightStatusBars = insetsController.isAppearanceLightStatusBars
            val originalLightNavBars = insetsController.isAppearanceLightNavigationBars
            val useDarkSystemIcons = !useDarkBackdrop
            insetsController.isAppearanceLightStatusBars = useDarkSystemIcons
            insetsController.isAppearanceLightNavigationBars = useDarkSystemIcons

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
