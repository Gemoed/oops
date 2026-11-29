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

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.browser.impl.R

/**
 * Floating elevated circular pull-to-refresh badge combining DuckDuckGo Android's progressive
 * scale/fade/rotation pull animation with Lore's [LoreIcons.ArrowRotateClockwise] icon before
 * crossfading into a [CircularProgressIndicator] on release.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LorePullToRefreshIndicator(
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

    PullToRefreshDefaults.IndicatorBox(
        state = state,
        isRefreshing = isRefreshing,
        modifier = modifier,
        shape = CircleShape,
        containerColor = containerColor,
        elevation = 4.dp,
    ) {
        Crossfade(
            targetState = isRefreshing,
            animationSpec = tween(durationMillis = 160),
            label = "LorePullToRefreshIndicatorCrossfade",
        ) { refreshing ->
            if (refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = indicatorColor,
                    strokeWidth = 2.2.dp,
                )
            } else {
                val fraction = state.distanceFraction.coerceIn(0f, 1.25f)
                val progress = fraction.coerceIn(0f, 1f)
                val iconAlpha = ((progress - 0.1f) / 0.9f).coerceIn(0f, 1f)
                val iconScale = 0.65f + (0.35f * progress)
                val rotationDegrees = fraction * 300f

                Icon(
                    painter = painterResource(LoreIcons.ArrowRotateClockwise),
                    contentDescription = stringResource(R.string.feature_browser_impl_reload),
                    tint = indicatorColor,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            alpha = iconAlpha
                            scaleX = iconScale
                            scaleY = iconScale
                            rotationZ = rotationDegrees
                        },
                )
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
private fun LorePullToRefreshIndicatorDraggingPreview() {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            contentAlignment = Alignment.Center,
        ) {
            LorePullToRefreshIndicator(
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
private fun LorePullToRefreshIndicatorRefreshingPreview() {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            contentAlignment = Alignment.Center,
        ) {
            LorePullToRefreshIndicator(
                state = PreviewPullToRefreshState(distanceFraction = 1f),
                isRefreshing = true,
                isPrivate = true,
            )
        }
    }
}
