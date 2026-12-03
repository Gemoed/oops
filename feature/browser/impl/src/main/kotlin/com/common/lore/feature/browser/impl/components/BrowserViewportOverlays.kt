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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.BrowserSurface
import com.common.lore.core.ui.collectSliceWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val COLD_START_COVER_FADE_MS = 220

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DynamicClipBrowserSurface(
    controller: BrowserController,
    isContentVisible: Boolean,
    coverColor: Color,
    cornerRadiusPx: Float,
    useDynamicToolbarClipping: Boolean,
    baseBottomBarPx: Int,
    bottomBarScrollBehavior: BottomAppBarScrollBehavior?,
    modifier: Modifier = Modifier,
    isBackdropSamplingEnabled: Boolean = false,
) {
    val verticalClippingPx by remember(
        useDynamicToolbarClipping,
        bottomBarScrollBehavior,
        baseBottomBarPx,
    ) {
        derivedStateOf {
            if (!useDynamicToolbarClipping) {
                0
            } else {
                val offsetPx = (bottomBarScrollBehavior?.state?.heightOffset ?: 0f)
                    .roundToInt()
                    .coerceIn(-baseBottomBarPx, 0)
                if (abs(baseBottomBarPx + offsetPx) in 0..2) {
                    -baseBottomBarPx
                } else {
                    offsetPx
                }
            }
        }
    }

    ControllerBrowserSurface(
        controller = controller,
        modifier = modifier,
        isContentVisible = isContentVisible,
        coverColor = coverColor,
        cornerRadiusPx = cornerRadiusPx,
        isBackdropSamplingEnabled = isBackdropSamplingEnabled,
        dynamicToolbarMaxHeightPx = if (useDynamicToolbarClipping) baseBottomBarPx else 0,
        verticalClippingPx = verticalClippingPx,
    )
}

@Composable
internal fun ControllerBrowserSurface(
    controller: BrowserController,
    modifier: Modifier = Modifier,
    isContentVisible: Boolean = true,
    coverColor: Color = Color.Black,
    cornerRadiusPx: Float = 0f,
    isBackdropSamplingEnabled: Boolean = false,
    dynamicToolbarMaxHeightPx: Int = 0,
    verticalClippingPx: Int = 0,
) {
    val selectedTabId by controller.tabsState.collectSliceWithLifecycle { it.selectedTabId }
    val hasPaintedFirstFrame by controller.activeProgressState.collectSliceWithLifecycle { it.hasPaintedFirstFrame }
    val surfaceHost = controller.surfaceHost

    BrowserSurface(
        selectedTabId = selectedTabId,
        hasPaintedFirstFrame = hasPaintedFirstFrame,
        createSurfaceView = surfaceHost::createView,
        applyFirstPaintCover = surfaceHost::applyFirstPaintCover,
        attachView = surfaceHost::attachView,
        releaseView = surfaceHost::releaseView,
        modifier = modifier,
        isContentVisible = isContentVisible,
        coverColor = coverColor,
        cornerRadiusPx = cornerRadiusPx,
        onUpdateCornerRadiusPx = surfaceHost::setCornerRadiusPx,
        isBackdropSamplingEnabled = isBackdropSamplingEnabled,
        onUpdateBackdropSampling = surfaceHost::setBackdropSamplingEnabled,
        dynamicToolbarMaxHeightPx = dynamicToolbarMaxHeightPx,
        onUpdateDynamicToolbarMaxHeight = surfaceHost::setDynamicToolbarMaxHeightPx,
        verticalClippingPx = verticalClippingPx,
        onUpdateVerticalClipping = surfaceHost::setVerticalClippingPx,
    )
}

@Composable
internal fun ViewportBrowserLoadingBar(
    progressStateFlow: StateFlow<ActiveTabProgressState>,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
) {
    val progressState by progressStateFlow.collectAsStateWithLifecycle()
    BrowserLoadingBar(
        isLoading = progressState.isLoading,
        progress = progressState.progress,
        isPrivate = isPrivate,
        modifier = modifier,
    )
}

@Composable
internal fun ActiveTabColdStartCover(
    visible: Boolean,
    transitionBitmap: ImageBitmap?,
    isPrivate: Boolean,
    fallbackSurfaceColor: Color,
    fadeOutDurationMs: Int = COLD_START_COVER_FADE_MS,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = EnterTransition.None,
        exit = if (fadeOutDurationMs > 0) {
            fadeOut(
                animationSpec = tween(
                    durationMillis = fadeOutDurationMs,
                    easing = BrowserStandardEasing,
                ),
            )
        } else {
            ExitTransition.None
        },
        modifier = modifier,
    ) {
        when {
            transitionBitmap != null && !isPrivate -> {
                Image(
                    bitmap = transitionBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            isPrivate -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(LoreIcons.AnonymousFilled),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(48.dp),
                    )
                }
            }

            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fallbackSurfaceColor),
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun ActiveTabColdStartCoverSurfacePreview() {
    LoreTheme {
        ActiveTabColdStartCover(
            visible = true,
            transitionBitmap = null,
            isPrivate = false,
            fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@ThemePreviews
@Composable
private fun ActiveTabColdStartCoverPrivatePreview() {
    LoreTheme {
        ActiveTabColdStartCover(
            visible = true,
            transitionBitmap = null,
            isPrivate = true,
            fallbackSurfaceColor = Color.Black,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
