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
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsExpressiveMotionScheme
import com.common.oops.core.ui.OopsMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal val SheetDragDismissThreshold = 84.dp
internal val SheetFlickMinDrag = 18.dp
internal const val SHEET_FLICK_VELOCITY_THRESHOLD_PX_PER_SEC = 650f

internal fun shouldDismissBottomSheetOnRelease(
    dragOffsetPx: Float,
    velocityY: Float,
    dismissThresholdPx: Float,
    flickMinDragPx: Float,
    flickVelocityThresholdPxPerSec: Float = SHEET_FLICK_VELOCITY_THRESHOLD_PX_PER_SEC,
): Boolean = dragOffsetPx > dismissThresholdPx ||
    (velocityY > flickVelocityThresholdPxPerSec && dragOffsetPx > flickMinDragPx)

/**
 * Coordinates vertical drag-to-dismiss gestures and nested scroll handoff for [OopsBottomSheet],
 * mapping downward drag offsets smoothly onto `morphProgress` with the `84.dp` dismissal threshold
 * and `650f` px/s flick threshold.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Stable
internal class OopsBottomSheetDragState(
    private val morphProgress: Animatable<Float, AnimationVector1D>,
    private val dismissThresholdPx: Float,
    private val flickMinDragPx: Float,
    private val scope: CoroutineScope,
    private val onRequestCancel: () -> Unit,
    var snapBackSpatialSpec: FiniteAnimationSpec<Float> = OopsExpressiveMotionScheme.defaultSpatialSpec(),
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
        val shouldDismiss = shouldDismissBottomSheetOnRelease(
            dragOffsetPx = currentOffset,
            velocityY = velocityY,
            dismissThresholdPx = dismissThresholdPx,
            flickMinDragPx = flickMinDragPx,
        )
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
            val spec = snapBackSpatialSpec
            scope.launch {
                dragOffsetY.snapTo(currentOffset)
                isActivelyDragging = false
                dragOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spec,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rememberOopsBottomSheetDragState(
    morphProgress: Animatable<Float, AnimationVector1D>,
    dismissThresholdPx: Float,
    flickMinDragPx: Float,
    scope: CoroutineScope,
    onRequestCancel: () -> Unit,
): Pair<OopsBottomSheetDragState, DraggableState> {
    val snapBackSpec = OopsMotion.expressive.defaultSpatialSpec<Float>()
    val dragState = remember(morphProgress, dismissThresholdPx, flickMinDragPx, scope) {
        OopsBottomSheetDragState(
            morphProgress = morphProgress,
            dismissThresholdPx = dismissThresholdPx,
            flickMinDragPx = flickMinDragPx,
            scope = scope,
            onRequestCancel = onRequestCancel,
            snapBackSpatialSpec = snapBackSpec,
        )
    }
    dragState.snapBackSpatialSpec = snapBackSpec
    val draggableState = rememberDraggableState { delta ->
        dragState.applyDragDelta(delta = delta, isExiting = false)
    }
    return dragState to draggableState
}
