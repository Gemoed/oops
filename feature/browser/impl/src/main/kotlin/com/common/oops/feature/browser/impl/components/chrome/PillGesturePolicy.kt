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
package com.common.oops.feature.browser.impl.components.chrome

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot

internal data class PillGestureThresholds(
    val horizontalPx: Float,
    val verticalUpPx: Float,
    val touchSlopPx: Float,
)

internal sealed interface PillGestureDecision {
    data object None : PillGestureDecision

    data class SwipeToAdjacentTab(
        /** `true` selects the next tab in pager order, `false` the previous tab. */
        val next: Boolean,
    ) : PillGestureDecision

    data object OpenPageOptions : PillGestureDecision
}

/**
 * Pure, density-aware decision logic for the rendered bottom center pill. Horizontal drags switch
 * adjacent tabs only when the setting is enabled; upward drags open page options. `next` matches
 * the historical swipe-left convention (`totalDx < 0` means next).
 */
internal object PillGesturePolicy {
    val HorizontalThreshold: Dp = 36.dp
    val UpwardThreshold: Dp = 24.dp
    const val LONG_PRESS_TIMEOUT_MS = 400L

    fun thresholds(density: Density, touchSlopPx: Float): PillGestureThresholds = PillGestureThresholds(
        horizontalPx = with(density) { HorizontalThreshold.toPx() },
        verticalUpPx = with(density) { UpwardThreshold.toPx() },
        touchSlopPx = touchSlopPx,
    )

    fun decide(
        totalDxPx: Float,
        totalDyPx: Float,
        thresholds: PillGestureThresholds,
        swipeToAdjacentTabEnabled: Boolean,
    ): PillGestureDecision {
        val absX = abs(totalDxPx)
        val absY = abs(totalDyPx)
        val horizontalExceeded = absX >= maxOf(thresholds.horizontalPx, thresholds.touchSlopPx)
        val upwardExceeded = -totalDyPx >= maxOf(thresholds.verticalUpPx, thresholds.touchSlopPx)
        return when {
            upwardExceeded && absY > absX -> PillGestureDecision.OpenPageOptions

            horizontalExceeded && absX >= absY -> {
                if (swipeToAdjacentTabEnabled) {
                    PillGestureDecision.SwipeToAdjacentTab(next = totalDxPx < 0f)
                } else {
                    PillGestureDecision.None
                }
            }

            else -> PillGestureDecision.None
        }
    }

    fun isDraggedBeyondSlop(totalDxPx: Float, totalDyPx: Float, touchSlopPx: Float): Boolean = hypot(totalDxPx.toDouble(), totalDyPx.toDouble()) >= touchSlopPx

    fun isTap(
        dragged: Boolean,
        durationMs: Long,
        longPressTimeoutMs: Long,
        withinBounds: Boolean,
        triggered: Boolean,
    ): Boolean = !dragged && !triggered && withinBounds && durationMs < longPressTimeoutMs
}
