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

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import kotlin.math.abs
import kotlin.math.hypot

@Immutable
internal data class TabCardGestureThresholds(
    val cardHeightPx: Float,
    val touchSlopPx: Float,
    val longPressTimeoutMs: Long,
    val singleCloseDistancePx: Float,
    val flingMinDragPx: Float,
    val flingVelocityThresholdPxPerSec: Float,
    val clearAllDistancePx: Float,
    val pagerSnapPositionalThreshold: Float = DEFAULT_PAGER_SNAP_POSITIONAL_THRESHOLD,
) {
    companion object {
        const val DEFAULT_PAGER_SNAP_POSITIONAL_THRESHOLD = 0.30f
        const val SINGLE_CLOSE_HEIGHT_FRACTION = 0.25f
        const val CLEAR_ALL_HEIGHT_FRACTION = 0.28f
        const val MIN_SINGLE_CLOSE_DP = 72f
        const val MIN_CLEAR_ALL_DP = 88f
        const val FLING_MIN_DRAG_DP = 28f
        const val FLING_VELOCITY_THRESHOLD_PX_PER_SEC = -850f
    }
}

internal fun computeTabCardGestureThresholds(
    cardHeightPx: Float,
    density: Float,
    touchSlopPx: Float = 0f,
    longPressTimeoutMs: Long = 400L,
): TabCardGestureThresholds {
    val safeHeight = cardHeightPx.coerceAtLeast(1f)
    val safeDensity = density.coerceAtLeast(0.5f)
    return TabCardGestureThresholds(
        cardHeightPx = safeHeight,
        touchSlopPx = touchSlopPx,
        longPressTimeoutMs = longPressTimeoutMs,
        singleCloseDistancePx = (safeHeight * TabCardGestureThresholds.SINGLE_CLOSE_HEIGHT_FRACTION)
            .coerceAtLeast(TabCardGestureThresholds.MIN_SINGLE_CLOSE_DP * safeDensity),
        flingMinDragPx = TabCardGestureThresholds.FLING_MIN_DRAG_DP * safeDensity,
        flingVelocityThresholdPxPerSec = TabCardGestureThresholds.FLING_VELOCITY_THRESHOLD_PX_PER_SEC,
        clearAllDistancePx = (safeHeight * TabCardGestureThresholds.CLEAR_ALL_HEIGHT_FRACTION)
            .coerceAtLeast(TabCardGestureThresholds.MIN_CLEAR_ALL_DP * safeDensity),
        pagerSnapPositionalThreshold = TabCardGestureThresholds.DEFAULT_PAGER_SNAP_POSITIONAL_THRESHOLD,
    )
}

internal fun shouldDismissTabOnRelease(
    trackedY: Float,
    velocityY: Float,
    thresholds: TabCardGestureThresholds,
): Boolean = trackedY <= -thresholds.singleCloseDistancePx ||
    (velocityY <= thresholds.flingVelocityThresholdPxPerSec && trackedY <= -thresholds.flingMinDragPx)

internal fun shouldDismissAllOnGatherRelease(
    gatherDragY: Float,
    thresholds: TabCardGestureThresholds,
): Boolean = gatherDragY <= -thresholds.clearAllDistancePx

private enum class CardGestureMode {
    Pending,
    HorizontalPager,
    SingleSwipeUp,
    Gathered,
}

internal fun Modifier.tabCardPointerGestures(
    tabId: String,
    viewportHeightKey: Any,
    thresholds: TabCardGestureThresholds,
    haptic: HapticFeedback,
    isPagerScrolling: () -> Boolean,
    onClick: () -> Unit,
    onInterruptActiveAnimation: () -> Float,
    onCardBoundsResolved: (centerX: Float, baseCenterY: Float) -> Unit,
    onSingleSwipeStart: () -> Unit,
    onSingleSwipeDrag: (Float) -> Unit,
    onSingleSwipeRelease: (releaseOffsetY: Float, velocityY: Float, shouldDismiss: Boolean) -> Unit,
    onGatherStart: () -> Unit,
    onGatherDrag: (Float) -> Unit,
    onGatherRelease: (shouldClearAll: Boolean) -> Unit,
): Modifier = this then TabCardPointerGesturesElement(
    tabId = tabId,
    viewportHeightKey = viewportHeightKey,
    thresholds = thresholds,
    haptic = haptic,
    isPagerScrolling = isPagerScrolling,
    onClick = onClick,
    onInterruptActiveAnimation = onInterruptActiveAnimation,
    onCardBoundsResolved = onCardBoundsResolved,
    onSingleSwipeStart = onSingleSwipeStart,
    onSingleSwipeDrag = onSingleSwipeDrag,
    onSingleSwipeRelease = onSingleSwipeRelease,
    onGatherStart = onGatherStart,
    onGatherDrag = onGatherDrag,
    onGatherRelease = onGatherRelease,
)

private data class TabCardPointerGesturesElement(
    val tabId: String,
    val viewportHeightKey: Any,
    val thresholds: TabCardGestureThresholds,
    val haptic: HapticFeedback,
    val isPagerScrolling: () -> Boolean,
    val onClick: () -> Unit,
    val onInterruptActiveAnimation: () -> Float,
    val onCardBoundsResolved: (centerX: Float, baseCenterY: Float) -> Unit,
    val onSingleSwipeStart: () -> Unit,
    val onSingleSwipeDrag: (Float) -> Unit,
    val onSingleSwipeRelease: (releaseOffsetY: Float, velocityY: Float, shouldDismiss: Boolean) -> Unit,
    val onGatherStart: () -> Unit,
    val onGatherDrag: (Float) -> Unit,
    val onGatherRelease: (shouldClearAll: Boolean) -> Unit,
) : ModifierNodeElement<TabCardPointerGesturesNode>() {

    override fun create(): TabCardPointerGesturesNode = TabCardPointerGesturesNode(
        tabId = tabId,
        viewportHeightKey = viewportHeightKey,
        thresholds = thresholds,
        haptic = haptic,
        isPagerScrolling = isPagerScrolling,
        onClick = onClick,
        onInterruptActiveAnimation = onInterruptActiveAnimation,
        onCardBoundsResolved = onCardBoundsResolved,
        onSingleSwipeStart = onSingleSwipeStart,
        onSingleSwipeDrag = onSingleSwipeDrag,
        onSingleSwipeRelease = onSingleSwipeRelease,
        onGatherStart = onGatherStart,
        onGatherDrag = onGatherDrag,
        onGatherRelease = onGatherRelease,
    )

    override fun update(node: TabCardPointerGesturesNode) {
        node.updateParams(
            tabId = tabId,
            viewportHeightKey = viewportHeightKey,
            thresholds = thresholds,
            haptic = haptic,
            isPagerScrolling = isPagerScrolling,
            onClick = onClick,
            onInterruptActiveAnimation = onInterruptActiveAnimation,
            onCardBoundsResolved = onCardBoundsResolved,
            onSingleSwipeStart = onSingleSwipeStart,
            onSingleSwipeDrag = onSingleSwipeDrag,
            onSingleSwipeRelease = onSingleSwipeRelease,
            onGatherStart = onGatherStart,
            onGatherDrag = onGatherDrag,
            onGatherRelease = onGatherRelease,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "tabCardPointerGestures"
        properties["tabId"] = tabId
        properties["thresholds"] = thresholds
    }
}

private class TabCardPointerGesturesNode(
    private var tabId: String,
    private var viewportHeightKey: Any,
    private var thresholds: TabCardGestureThresholds,
    private var haptic: HapticFeedback,
    private var isPagerScrolling: () -> Boolean,
    private var onClick: () -> Unit,
    private var onInterruptActiveAnimation: () -> Float,
    private var onCardBoundsResolved: (centerX: Float, baseCenterY: Float) -> Unit,
    private var onSingleSwipeStart: () -> Unit,
    private var onSingleSwipeDrag: (Float) -> Unit,
    private var onSingleSwipeRelease: (releaseOffsetY: Float, velocityY: Float, shouldDismiss: Boolean) -> Unit,
    private var onGatherStart: () -> Unit,
    private var onGatherDrag: (Float) -> Unit,
    private var onGatherRelease: (shouldClearAll: Boolean) -> Unit,
) : DelegatingNode() {

    private val velocityTracker = VelocityTracker()

    private val pointerInputNode = delegate(
        SuspendingPointerInputModifierNode {
            handleCardGestures()
        },
    )

    fun updateParams(
        tabId: String,
        viewportHeightKey: Any,
        thresholds: TabCardGestureThresholds,
        haptic: HapticFeedback,
        isPagerScrolling: () -> Boolean,
        onClick: () -> Unit,
        onInterruptActiveAnimation: () -> Float,
        onCardBoundsResolved: (centerX: Float, baseCenterY: Float) -> Unit,
        onSingleSwipeStart: () -> Unit,
        onSingleSwipeDrag: (Float) -> Unit,
        onSingleSwipeRelease: (releaseOffsetY: Float, velocityY: Float, shouldDismiss: Boolean) -> Unit,
        onGatherStart: () -> Unit,
        onGatherDrag: (Float) -> Unit,
        onGatherRelease: (shouldClearAll: Boolean) -> Unit,
    ) {
        val shouldResetPointerInput = this.tabId != tabId ||
            this.viewportHeightKey != viewportHeightKey ||
            this.thresholds != thresholds
        this.tabId = tabId
        this.viewportHeightKey = viewportHeightKey
        this.thresholds = thresholds
        this.haptic = haptic
        this.isPagerScrolling = isPagerScrolling
        this.onClick = onClick
        this.onInterruptActiveAnimation = onInterruptActiveAnimation
        this.onCardBoundsResolved = onCardBoundsResolved
        this.onSingleSwipeStart = onSingleSwipeStart
        this.onSingleSwipeDrag = onSingleSwipeDrag
        this.onSingleSwipeRelease = onSingleSwipeRelease
        this.onGatherStart = onGatherStart
        this.onGatherDrag = onGatherDrag
        this.onGatherRelease = onGatherRelease
        if (shouldResetPointerInput) {
            pointerInputNode.resetPointerInputHandler()
        }
    }

    private suspend fun PointerInputScope.handleCardGestures() {
        val activeThresholds = thresholds
        val touchSlop = activeThresholds.touchSlopPx
        val longPressTimeoutMs = activeThresholds.longPressTimeoutMs
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val coords = requireLayoutCoordinates()
            if (coords.isAttached) {
                val pos = coords.positionInRoot()
                onCardBoundsResolved(
                    pos.x + coords.size.width * 0.5f,
                    pos.y + coords.size.height * 0.5f,
                )
            }
            val interruptedOffsetY = onInterruptActiveAnimation()
            var totalDx = 0f
            var totalDy = 0f
            var trackedY = interruptedOffsetY
            var gatherDragY = 0f
            var mode = CardGestureMode.Pending
            var gestureHandled = false
            velocityTracker.resetTracking()
            velocityTracker.addPosition(down.uptimeMillis, Offset(0f, trackedY))
            val startUptimeMs = SystemClock.uptimeMillis()

            try {
                while (mode == CardGestureMode.Pending) {
                    val elapsedMs = SystemClock.uptimeMillis() - startUptimeMs
                    val remainingMs = (longPressTimeoutMs - elapsedMs).coerceAtLeast(1L)
                    val event = withTimeoutOrNull(remainingMs) {
                        awaitPointerEvent()
                    }
                    if (event == null) {
                        if (isPagerScrolling() ||
                            abs(totalDx) > touchSlop * 0.45f ||
                            abs(totalDy) > touchSlop * 0.65f
                        ) {
                            if (interruptedOffsetY != 0f) {
                                onSingleSwipeRelease(interruptedOffsetY, 0f, false)
                            }
                            gestureHandled = true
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
                        if (interruptedOffsetY != 0f) {
                            onSingleSwipeRelease(interruptedOffsetY, 0f, false)
                        } else if (
                            change != null &&
                            !change.isConsumed &&
                            !isPagerScrolling() &&
                            hypot(totalDx, totalDy) <= touchSlop
                        ) {
                            onClick()
                        }
                        gestureHandled = true
                        return@awaitEachGesture
                    }
                    if (change.isConsumed) {
                        if (interruptedOffsetY != 0f) {
                            onSingleSwipeRelease(interruptedOffsetY, 0f, false)
                        }
                        gestureHandled = true
                        mode = CardGestureMode.HorizontalPager
                        return@awaitEachGesture
                    }
                    val delta = change.positionChange()
                    totalDx += delta.x
                    totalDy += delta.y

                    if (abs(totalDx) > touchSlop * 0.50f && abs(totalDx) >= abs(totalDy) * 0.90f) {
                        if (interruptedOffsetY != 0f) {
                            onSingleSwipeRelease(interruptedOffsetY, 0f, false)
                        }
                        gestureHandled = true
                        mode = CardGestureMode.HorizontalPager
                        return@awaitEachGesture
                    }
                    if (totalDy < 0f &&
                        abs(totalDy) > touchSlop * 0.65f &&
                        abs(totalDy) > abs(totalDx) * 1.15f &&
                        !isPagerScrolling()
                    ) {
                        mode = CardGestureMode.SingleSwipeUp
                        onSingleSwipeStart()
                        change.consume()
                        trackedY = (interruptedOffsetY + totalDy).coerceAtMost(24f)
                        onSingleSwipeDrag(trackedY)
                        velocityTracker.addPosition(change.uptimeMillis, Offset(0f, trackedY))
                    }
                }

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
                    val shouldDismiss = shouldDismissTabOnRelease(
                        trackedY = trackedY,
                        velocityY = velocityY,
                        thresholds = activeThresholds,
                    )
                    gestureHandled = true
                    onSingleSwipeRelease(trackedY, velocityY, shouldDismiss)
                } else if (mode == CardGestureMode.Gathered) {
                    gestureHandled = true
                    onGatherRelease(
                        shouldDismissAllOnGatherRelease(
                            gatherDragY = gatherDragY,
                            thresholds = activeThresholds,
                        ),
                    )
                }
            } finally {
                if (!gestureHandled) {
                    when {
                        mode == CardGestureMode.SingleSwipeUp -> {
                            val velocityY = velocityTracker.calculateVelocity().y
                            val shouldDismiss = shouldDismissTabOnRelease(
                                trackedY = trackedY,
                                velocityY = velocityY,
                                thresholds = activeThresholds,
                            )
                            onSingleSwipeRelease(trackedY, velocityY, shouldDismiss)
                        }

                        mode == CardGestureMode.Gathered -> {
                            onGatherRelease(false)
                        }

                        interruptedOffsetY != 0f -> {
                            onSingleSwipeRelease(interruptedOffsetY, 0f, false)
                        }
                    }
                }
            }
        }
    }
}
