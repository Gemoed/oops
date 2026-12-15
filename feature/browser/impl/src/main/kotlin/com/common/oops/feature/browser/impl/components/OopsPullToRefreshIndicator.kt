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

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.ui.OopsMotion
import com.common.oops.feature.browser.impl.R
import kotlinx.coroutines.flow.first

/**
 * Floating elevated circular pull-to-refresh badge emerging from the top-center edge with
 * progressive scale, fade, and downward translation on entry and symmetrical reverse exit.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OopsPullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isPrivate) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val indicatorColor = if (isPrivate) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }

    // Keep showing the spinner during post-refresh retraction (when distanceFraction animates 1 -> 0)
    // so the exit animation is the exact reverse of the expanded pill without flashing back to arrow.
    var retainSpinnerDuringExit by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing, state) {
        if (isRefreshing) {
            retainSpinnerDuringExit = true
        } else if (retainSpinnerDuringExit) {
            snapshotFlow { state.distanceFraction <= 0.02f }.first { it }
            retainSpinnerDuringExit = false
        }
    }

    val density = LocalDensity.current
    val pillSize = 40.dp
    val pillSizePx = with(density) { pillSize.toPx() }
    val targetTopOffsetPx = with(density) { 16.dp.toPx() }
    val maxOvershootPx = with(density) { 14.dp.toPx() }

    Surface(
        modifier = modifier
            .size(pillSize)
            .graphicsLayer {
                val rawFraction = if (isRefreshing) {
                    maxOf(state.distanceFraction, 1f)
                } else {
                    state.distanceFraction
                }.coerceIn(0f, 1.25f)
                val progress = rawFraction.coerceIn(0f, 1f)
                val overshoot = (rawFraction - 1f).coerceAtLeast(0f)

                val entryAlpha = ((progress - 0.05f) / 0.65f).coerceIn(0f, 1f)
                val entryScale = lerp(0.45f, 1f, progress)
                val baseTranslationY = lerp(-pillSizePx, targetTopOffsetPx, progress)
                val extraTranslationY = overshoot * maxOvershootPx * 4f

                alpha = entryAlpha
                scaleX = entryScale
                scaleY = entryScale
                translationY = baseTranslationY + extraTranslationY
                shadowElevation = if (progress > 0.1f) 4.dp.toPx() * progress else 0f
                shape = CircleShape
                clip = true
            },
        shape = CircleShape,
        color = containerColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Crossfade(
                targetState = isRefreshing || retainSpinnerDuringExit,
                animationSpec = OopsMotion.standard.fastEffectsSpec(),
                label = "OopsPullToRefreshIndicatorCrossfade",
            ) { showSpinner ->
                if (showSpinner) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = indicatorColor,
                        strokeWidth = 2.2.dp,
                    )
                } else {
                    Icon(
                        painter = painterResource(OopsIcons.Refresh),
                        contentDescription = stringResource(R.string.feature_browser_impl_reload),
                        tint = indicatorColor,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer {
                                rotationZ = state.distanceFraction.coerceIn(0f, 1f) * 300f
                            },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private class PreviewPullToRefreshState(
    override val distanceFraction: Float,
) : PullToRefreshState {
    override val isAnimating: Boolean = false
    override suspend fun animateToThreshold() = Unit
    override suspend fun animateToHidden() = Unit
    override suspend fun snapTo(targetValue: Float) = Unit
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun OopsPullToRefreshIndicatorDraggingPreview() {
    OopsTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            OopsPullToRefreshIndicator(
                state = PreviewPullToRefreshState(distanceFraction = 0.75f),
                isRefreshing = false,
                isPrivate = false,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun OopsPullToRefreshIndicatorRefreshingPreview() {
    OopsTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            OopsPullToRefreshIndicator(
                state = PreviewPullToRefreshState(distanceFraction = 1f),
                isRefreshing = true,
                isPrivate = true,
            )
        }
    }
}
