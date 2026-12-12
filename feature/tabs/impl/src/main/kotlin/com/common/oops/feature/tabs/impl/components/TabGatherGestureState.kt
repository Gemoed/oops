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
package com.common.oops.feature.tabs.impl.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.common.oops.core.ui.BROWSER_SPATIAL_TRANSITION_DURATION_MS
import com.common.oops.core.ui.BrowserStandardEasing
import com.common.oops.feature.tabs.impl.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal const val TAB_GATHER_ANCHOR_SCALE = 1.07f
private val GatherHintCardGap = 20.dp
private val GatherHintMinBottomPadding = 12.dp

/**
 * State machine governing the press-and-hold gather + swipe-up-to-clear-all gesture.
 */
internal sealed interface TabGatherGestureState {
    data object Resting : TabGatherGestureState

    data class Gathered(
        val anchorTabId: String,
    ) : TabGatherGestureState

    data object ClearingAll : TabGatherGestureState
}

@Stable
internal class TabGatherCoordinator(
    initialGatherState: TabGatherGestureState,
    private val scope: CoroutineScope,
    val gatherReleaseAnimY: Animatable<Float, AnimationVector1D>,
) {
    var gatherState by mutableStateOf(initialGatherState)
    var gatherDragY by mutableFloatStateOf(0f)
    var lastGatherAnchorId by mutableStateOf<String?>(null)

    fun reset() {
        gatherState = TabGatherGestureState.Resting
        gatherDragY = 0f
        lastGatherAnchorId = null
    }

    fun startGather(tabId: String) {
        scope.launch { gatherReleaseAnimY.snapTo(0f) }
        gatherDragY = 0f
        lastGatherAnchorId = tabId
        gatherState = TabGatherGestureState.Gathered(anchorTabId = tabId)
    }

    fun dragGather(tabId: String, dragY: Float) {
        val current = gatherState
        if (current is TabGatherGestureState.Gathered && current.anchorTabId == tabId) {
            gatherDragY = dragY
        }
    }

    fun releaseGather(
        tabId: String,
        shouldClearAll: Boolean,
        availableHeightPx: Float,
        onClearAllTabs: () -> Unit,
    ) {
        val current = gatherState
        if (current is TabGatherGestureState.Gathered && current.anchorTabId == tabId) {
            val releaseDragY = gatherDragY
            scope.launch {
                gatherReleaseAnimY.snapTo(releaseDragY)
                gatherDragY = 0f
                if (shouldClearAll) {
                    gatherState = TabGatherGestureState.ClearingAll
                    gatherReleaseAnimY.animateTo(
                        targetValue = -availableHeightPx * 1.1f,
                        animationSpec = tween(
                            durationMillis = 140,
                            easing = BrowserStandardEasing,
                        ),
                    )
                    onClearAllTabs()
                } else {
                    gatherState = TabGatherGestureState.Resting
                    gatherReleaseAnimY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.64f,
                            stiffness = 580f,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
internal fun rememberTabGatherCoordinator(
    initialGatherState: TabGatherGestureState,
    scope: CoroutineScope,
): Pair<TabGatherCoordinator, State<Float>> {
    val gatherReleaseAnimY = remember { Animatable(0f) }
    val coordinator = remember(initialGatherState, scope) {
        TabGatherCoordinator(
            initialGatherState = initialGatherState,
            scope = scope,
            gatherReleaseAnimY = gatherReleaseAnimY,
        )
    }
    val isGathered = coordinator.gatherState !is TabGatherGestureState.Resting
    val gatherProgressState = animateFloatAsState(
        targetValue = if (isGathered) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = 520f,
        ),
        label = "tabGatherProgress",
    )
    val isVisuallyGathered by remember(isGathered) {
        derivedStateOf { isGathered || gatherProgressState.value > 0.002f }
    }
    LaunchedEffect(isVisuallyGathered) {
        if (!isVisuallyGathered) {
            coordinator.lastGatherAnchorId = null
        }
    }
    return coordinator to gatherProgressState
}

@OptIn(ExperimentalSharedTransitionApi::class)
internal fun directionalTabCardEnterExitModifier(
    navVisibilityScope: AnimatedVisibilityScope?,
    isSelectedTransitionCard: Boolean,
    fromLeft: Boolean,
): Modifier {
    if (navVisibilityScope == null || isSelectedTransitionCard) return Modifier
    return with(navVisibilityScope) {
        Modifier.animateEnterExit(
            enter = slideInHorizontally(
                animationSpec = tween(
                    durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                    easing = BrowserStandardEasing,
                ),
            ) { fullWidth -> if (fromLeft) -fullWidth / 3 else fullWidth / 3 } + fadeIn(
                animationSpec = tween(
                    durationMillis = 120,
                    easing = BrowserStandardEasing,
                ),
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(
                    durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                    easing = BrowserStandardEasing,
                ),
            ) { fullWidth -> if (fromLeft) -fullWidth / 3 else fullWidth / 3 } + fadeOut(
                animationSpec = tween(
                    durationMillis = 100,
                    easing = BrowserStandardEasing,
                ),
            ),
        )
    }
}

/**
 * Positions [TabsGatherClearAllHint] directly below the gathered anchor card's bottom edge,
 * clamped so it retains clearance above the persistent bottom chrome on compact screens.
 */
@Composable
internal fun TabsGatherClearAllHintOverlay(
    visible: Boolean,
    statusBarTopPx: Int,
    anchorCardHeightPxProvider: () -> Int,
    fallbackCardHeightPx: Int,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val hintCardGapPx = with(density) { GatherHintCardGap.roundToPx() }
    val minBottomPaddingPx = with(density) { GatherHintMinBottomPadding.roundToPx() }

    Layout(
        content = {
            TabsGatherClearAllHint(
                visible = visible,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        },
        modifier = modifier.fillMaxSize(),
    ) { measurables, constraints ->
        if (measurables.isEmpty()) {
            layout(constraints.maxWidth, constraints.maxHeight) {}
        } else {
            val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val placeable = measurables.first().measure(childConstraints)
            val measuredHeightPx = anchorCardHeightPxProvider()
            val resolvedCardHeightPx = if (measuredHeightPx > 0) {
                measuredHeightPx
            } else {
                fallbackCardHeightPx
            }
            val cardCenterYPx = statusBarTopPx + (constraints.maxHeight - statusBarTopPx) / 2
            val gatheredHalfCardPx =
                ((resolvedCardHeightPx / 2f) * TAB_GATHER_ANCHOR_SCALE).roundToInt()
            val desiredTopPx = cardCenterYPx + gatheredHalfCardPx + hintCardGapPx
            val maxTopPx = (constraints.maxHeight - placeable.height - minBottomPaddingPx)
                .coerceAtLeast(0)
            val x = ((constraints.maxWidth - placeable.width) / 2).coerceAtLeast(0)
            val y = desiredTopPx.coerceIn(0, maxTopPx)
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.placeRelative(x = x, y = y)
            }
        }
    }
}

@Composable
internal fun TabsGatherClearAllHint(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150, easing = BrowserStandardEasing)) +
            slideInVertically(tween(180, easing = BrowserStandardEasing)) { it / 2 },
        exit = fadeOut(tween(110)) +
            slideOutVertically(tween(110)) { it / 2 },
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.feature_tabs_impl_swipe_up_clear_all),
            style = MaterialTheme.typography.titleSmall,
            color = Color.White.copy(alpha = 0.82f),
            textAlign = TextAlign.Center,
        )
    }
}
