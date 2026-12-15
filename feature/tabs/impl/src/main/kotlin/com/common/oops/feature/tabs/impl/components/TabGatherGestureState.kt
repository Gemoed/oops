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

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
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
import com.common.oops.core.ui.OopsMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal const val TAB_GATHER_ANCHOR_SCALE = 1.07f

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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Stable
internal class TabGatherCoordinator(
    initialGatherState: TabGatherGestureState,
    private val scope: CoroutineScope,
    val gatherReleaseAnimY: Animatable<Float, AnimationVector1D>,
    var motionScheme: MotionScheme,
    val gatherProgressState: State<Float>,
) {
    var gatherState by mutableStateOf(initialGatherState)
    var gatherDragY by mutableFloatStateOf(0f)
    var lastGatherAnchorId by mutableStateOf<String?>(null)
    private var activeGatherJob: Job? = null

    val isVisuallyGathered: Boolean by derivedStateOf {
        gatherState !is TabGatherGestureState.Resting || gatherProgressState.value > 0.002f
    }

    fun reset() {
        activeGatherJob?.cancel()
        activeGatherJob = null
        gatherState = TabGatherGestureState.Resting
        gatherDragY = 0f
        lastGatherAnchorId = null
    }

    fun interruptGatherRelease(): Float {
        if (!gatherReleaseAnimY.isRunning) {
            return gatherReleaseAnimY.value
        }
        activeGatherJob?.cancel()
        activeGatherJob = null
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            gatherReleaseAnimY.stop()
        }
        return gatherReleaseAnimY.value
    }

    fun startGather(tabId: String) {
        val capturedY = interruptGatherRelease()
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            gatherReleaseAnimY.snapTo(0f)
        }
        gatherDragY = if (gatherState is TabGatherGestureState.Resting) 0f else capturedY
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
            val activeMotionScheme = motionScheme
            activeGatherJob?.cancel()
            activeGatherJob = scope.launch {
                gatherReleaseAnimY.snapTo(releaseDragY)
                gatherDragY = 0f
                if (shouldClearAll) {
                    gatherState = TabGatherGestureState.ClearingAll
                    val offscreenClearancePx = availableHeightPx * 1.05f
                    var clearAllDispatched = false
                    gatherReleaseAnimY.animateTo(
                        targetValue = -availableHeightPx * 1.25f,
                        animationSpec = activeMotionScheme.fastSpatialSpec(),
                    ) {
                        if (!clearAllDispatched && value <= -offscreenClearancePx) {
                            clearAllDispatched = true
                            onClearAllTabs()
                        }
                    }
                    if (!clearAllDispatched) {
                        onClearAllTabs()
                    }
                } else {
                    gatherState = TabGatherGestureState.Resting
                    gatherReleaseAnimY.animateTo(
                        targetValue = 0f,
                        animationSpec = activeMotionScheme.defaultSpatialSpec(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rememberTabGatherCoordinator(
    initialGatherState: TabGatherGestureState,
    scope: CoroutineScope,
): TabGatherCoordinator {
    val gatherReleaseAnimY = remember { Animatable(0f) }
    val motionScheme = OopsMotion.expressive
    var targetGathered by remember(initialGatherState) {
        mutableStateOf(initialGatherState !is TabGatherGestureState.Resting)
    }
    val gatherProgressState = animateFloatAsState(
        targetValue = if (targetGathered) 1f else 0f,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "tabGatherProgress",
    )
    val coordinator = remember(initialGatherState, scope, gatherProgressState) {
        TabGatherCoordinator(
            initialGatherState = initialGatherState,
            scope = scope,
            gatherReleaseAnimY = gatherReleaseAnimY,
            motionScheme = motionScheme,
            gatherProgressState = gatherProgressState,
        )
    }
    coordinator.motionScheme = motionScheme
    targetGathered = coordinator.gatherState !is TabGatherGestureState.Resting
    val isVisuallyGathered = coordinator.isVisuallyGathered
    LaunchedEffect(isVisuallyGathered) {
        if (!isVisuallyGathered) {
            coordinator.lastGatherAnchorId = null
        }
    }
    return coordinator
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
internal fun directionalTabCardEnterExitModifier(
    navVisibilityScope: AnimatedVisibilityScope?,
    isSelectedTransitionCard: Boolean,
    fromLeft: Boolean,
    motionScheme: MotionScheme,
): Modifier {
    if (navVisibilityScope == null || isSelectedTransitionCard) return Modifier
    val spatialSpec = motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val effectsSpec = motionScheme.fastEffectsSpec<Float>()
    return with(navVisibilityScope) {
        Modifier.animateEnterExit(
            enter = slideInHorizontally(
                animationSpec = spatialSpec,
            ) { fullWidth -> if (fromLeft) -fullWidth / 3 else fullWidth / 3 } + fadeIn(
                animationSpec = effectsSpec,
            ),
            exit = slideOutHorizontally(
                animationSpec = spatialSpec,
            ) { fullWidth -> if (fromLeft) -fullWidth / 3 else fullWidth / 3 } + fadeOut(
                animationSpec = effectsSpec,
            ),
        )
    }
}
