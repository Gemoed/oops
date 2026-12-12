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

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.ViewConfiguration
import kotlin.math.abs
import kotlin.math.hypot

private enum class CardGestureMode {
    Pending,
    HorizontalPager,
    SingleSwipeUp,
    Gathered,
}

internal fun Modifier.tabCardPointerGestures(
    tabId: String,
    viewportHeightKey: Any,
    viewConfiguration: ViewConfiguration,
    haptic: HapticFeedback,
    singleCloseThresholdPx: Float,
    clearAllThresholdPx: Float,
    flingMinDragPx: Float,
    flingVelocityThresholdPx: Float,
    isPagerScrolling: () -> Boolean,
    onClick: () -> Unit,
    onSingleSwipeStart: () -> Unit,
    onSingleSwipeDrag: (Float) -> Unit,
    onSingleSwipeRelease: (releaseOffsetY: Float, shouldDismiss: Boolean) -> Unit,
    onGatherStart: () -> Unit,
    onGatherDrag: (Float) -> Unit,
    onGatherRelease: (shouldClearAll: Boolean) -> Unit,
): Modifier = pointerInput(tabId, viewportHeightKey) {
    val touchSlop = viewConfiguration.touchSlop
    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var totalDx = 0f
        var totalDy = 0f
        var trackedY = 0f
        var mode = CardGestureMode.Pending
        val velocityTracker = VelocityTracker()
        velocityTracker.addPosition(down.uptimeMillis, Offset.Zero)
        val startTimeMs = System.currentTimeMillis()

        while (mode == CardGestureMode.Pending) {
            val elapsedMs = System.currentTimeMillis() - startTimeMs
            val remainingMs = (longPressTimeoutMs - elapsedMs).coerceAtLeast(1L)
            val event = withTimeoutOrNull(remainingMs) {
                awaitPointerEvent()
            }
            if (event == null) {
                if (isPagerScrolling() || abs(totalDx) > touchSlop * 0.45f) {
                    mode = CardGestureMode.HorizontalPager
                    return@awaitEachGesture
                }
                mode = CardGestureMode.Gathered
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onGatherStart()
                break
            }
            val change = event.changes.firstOrNull { it.id == down.id }
                ?: event.changes.firstOrNull()
            if (change == null || !change.pressed) {
                if (change != null && !change.isConsumed && !isPagerScrolling()) {
                    onClick()
                }
                return@awaitEachGesture
            }
            if (change.isConsumed) {
                mode = CardGestureMode.HorizontalPager
                return@awaitEachGesture
            }
            val delta = change.positionChange()
            totalDx += delta.x
            totalDy += delta.y
            if (abs(totalDx) > touchSlop * 0.55f && abs(totalDx) >= abs(totalDy)) {
                mode = CardGestureMode.HorizontalPager
                return@awaitEachGesture
            }
            if (hypot(totalDx, totalDy) > touchSlop) {
                if (totalDy < 0f && abs(totalDy) > abs(totalDx) * 1.25f && !isPagerScrolling()) {
                    mode = CardGestureMode.SingleSwipeUp
                    onSingleSwipeStart()
                    change.consume()
                    trackedY = totalDy.coerceAtMost(24f)
                    onSingleSwipeDrag(trackedY)
                    velocityTracker.addPosition(change.uptimeMillis, Offset(0f, trackedY))
                } else {
                    return@awaitEachGesture
                }
            }
        }

        var gatherDragY = 0f
        while (mode == CardGestureMode.SingleSwipeUp || mode == CardGestureMode.Gathered) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id }
                ?: event.changes.firstOrNull()
            if (change == null || !change.pressed) {
                break
            }
            val delta = change.positionChange()
            change.consume()
            if (mode == CardGestureMode.SingleSwipeUp) {
                trackedY = (trackedY + delta.y).coerceAtMost(36f)
                onSingleSwipeDrag(trackedY)
                velocityTracker.addPosition(change.uptimeMillis, Offset(0f, trackedY))
            } else {
                gatherDragY = (gatherDragY + delta.y).coerceAtMost(48f)
                onGatherDrag(gatherDragY)
            }
        }

        if (mode == CardGestureMode.SingleSwipeUp) {
            val velocityY = velocityTracker.calculateVelocity().y
            val shouldDismiss = trackedY < -singleCloseThresholdPx ||
                (velocityY < flingVelocityThresholdPx && trackedY < -flingMinDragPx)
            onSingleSwipeRelease(trackedY, shouldDismiss)
        } else if (mode == CardGestureMode.Gathered) {
            onGatherRelease(gatherDragY < -clearAllThresholdPx)
        }
    }
}
