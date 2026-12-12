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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Coordinates vertical drag-to-dismiss gestures and nested scroll handoff for [OopsBottomSheet],
 * mapping downward drag offsets smoothly onto `morphProgress` while preserving the `112.dp`
 * dismissal threshold.
 */
@Stable
internal class OopsBottomSheetDragState(
    private val morphProgress: Animatable<Float, AnimationVector1D>,
    private val dismissThresholdPx: Float,
    private val scope: CoroutineScope,
    private val onRequestCancel: () -> Unit,
) {
    private val dragOffsetY = Animatable(0f)
    private var rawDragOffsetY by mutableFloatStateOf(0f)
    private var isActivelyDragging by mutableStateOf(false)
    var dragRangePx by mutableFloatStateOf(dismissThresholdPx)

    fun currentDragOffset(): Float = if (isActivelyDragging) rawDragOffsetY else dragOffsetY.value

    fun effectiveProgress(): Float {
        val dragFraction = currentDragOffset() / dragRangePx.coerceAtLeast(dismissThresholdPx)
        return (morphProgress.value - dragFraction).coerceIn(0f, 1f)
    }

    fun applyDragDelta(delta: Float, isExiting: Boolean) {
        if (!isExiting) {
            val current = currentDragOffset()
            isActivelyDragging = true
            rawDragOffsetY = (current + delta).coerceAtLeast(0f)
        }
    }

    fun settle(velocityY: Float, isExiting: Boolean) {
        if (isExiting) return
        val currentOffset = currentDragOffset()
        val shouldDismiss = currentOffset > dismissThresholdPx ||
            (velocityY > 850f && currentOffset > 24f)
        if (shouldDismiss) {
            val snapProgress = effectiveProgress()
            scope.launch {
                morphProgress.snapTo(snapProgress)
                dragOffsetY.snapTo(0f)
                rawDragOffsetY = 0f
                isActivelyDragging = false
                onRequestCancel()
            }
        } else if (currentOffset > 0f) {
            scope.launch {
                dragOffsetY.snapTo(currentOffset)
                isActivelyDragging = false
                dragOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        } else {
            isActivelyDragging = false
            rawDragOffsetY = 0f
        }
    }

    fun createNestedScrollConnection(isExiting: Boolean): NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (isExiting || source != NestedScrollSource.UserInput) return Offset.Zero
            val current = currentDragOffset()
            if (current > 0f && available.y < 0f) {
                val newOffset = (current + available.y).coerceAtLeast(0f)
                val consumed = newOffset - current
                isActivelyDragging = newOffset > 0f
                rawDragOffsetY = newOffset
                return Offset(0f, consumed)
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (isExiting || source != NestedScrollSource.UserInput) return Offset.Zero
            if (available.y > 0f) {
                val current = currentDragOffset()
                isActivelyDragging = true
                rawDragOffsetY = (current + available.y).coerceAtLeast(0f)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            val current = currentDragOffset()
            if (current > 0f && !isExiting) {
                settle(available.y, isExiting = false)
                return available
            }
            return Velocity.Zero
        }
    }
}

@Composable
internal fun rememberOopsBottomSheetDragState(
    morphProgress: Animatable<Float, AnimationVector1D>,
    dismissThresholdPx: Float,
    scope: CoroutineScope,
    onRequestCancel: () -> Unit,
): Pair<OopsBottomSheetDragState, DraggableState> {
    val dragState = remember(morphProgress, dismissThresholdPx, scope) {
        OopsBottomSheetDragState(
            morphProgress = morphProgress,
            dismissThresholdPx = dismissThresholdPx,
            scope = scope,
            onRequestCancel = onRequestCancel,
        )
    }
    val draggableState = rememberDraggableState { delta ->
        dragState.applyDragDelta(delta = delta, isExiting = false)
    }
    return dragState to draggableState
}
