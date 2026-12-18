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
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PillGesturePolicyTest {

    private val density = Density(density = 2.625f)
    private val thresholds = PillGesturePolicy.thresholds(density = density, touchSlopPx = 16f)

    @Test
    fun `thresholds are density aware`() {
        val highDensity = PillGesturePolicy.thresholds(Density(4f), touchSlopPx = 16f)
        assertEquals(2.625f * 36f, thresholds.horizontalPx, absoluteTolerance = 0.01f)
        assertEquals(2.625f * 24f, thresholds.verticalUpPx, absoluteTolerance = 0.01f)
        assertTrue(highDensity.horizontalPx > thresholds.horizontalPx)
        assertTrue(highDensity.verticalUpPx > thresholds.verticalUpPx)
    }

    @Test
    fun `horizontal drag left and right decide adjacent tab switch only when enabled`() {
        val leftPx = -thresholds.horizontalPx - 1f
        val rightPx = thresholds.horizontalPx + 1f
        assertEquals(
            PillGestureDecision.SwipeToAdjacentTab(next = true),
            PillGesturePolicy.decide(leftPx, 0f, thresholds, swipeToAdjacentTabEnabled = true),
        )
        assertEquals(
            PillGestureDecision.SwipeToAdjacentTab(next = false),
            PillGesturePolicy.decide(rightPx, 0f, thresholds, swipeToAdjacentTabEnabled = true),
        )
        assertEquals(
            PillGestureDecision.None,
            PillGesturePolicy.decide(leftPx, 0f, thresholds, swipeToAdjacentTabEnabled = false),
        )
    }

    @Test
    fun `below threshold drag and tap are not decisions`() {
        assertEquals(
            PillGestureDecision.None,
            PillGesturePolicy.decide(thresholds.horizontalPx - 1f, 0f, thresholds, swipeToAdjacentTabEnabled = true),
        )
        assertEquals(
            PillGestureDecision.None,
            PillGesturePolicy.decide(0f, -thresholds.verticalUpPx + 1f, thresholds, swipeToAdjacentTabEnabled = true),
        )
        assertFalse(PillGesturePolicy.isDraggedBeyondSlop(2f, 2f, thresholds.touchSlopPx))
        assertTrue(PillGesturePolicy.isDraggedBeyondSlop(0f, -20f, thresholds.touchSlopPx))
    }

    @Test
    fun `upward drag opens page options while downward drag does not`() {
        assertEquals(
            PillGestureDecision.OpenPageOptions,
            PillGesturePolicy.decide(4f, -thresholds.verticalUpPx - 2f, thresholds, swipeToAdjacentTabEnabled = true),
        )
        assertEquals(
            PillGestureDecision.None,
            PillGesturePolicy.decide(4f, thresholds.verticalUpPx + 2f, thresholds, swipeToAdjacentTabEnabled = true),
        )
    }

    @Test
    fun `dominant axis wins and no double fire after decision`() {
        assertEquals(
            PillGestureDecision.SwipeToAdjacentTab(next = true),
            PillGesturePolicy.decide(-thresholds.horizontalPx - 5f, -10f, thresholds, swipeToAdjacentTabEnabled = true),
        )
        assertEquals(
            PillGestureDecision.OpenPageOptions,
            PillGesturePolicy.decide(10f, -thresholds.verticalUpPx - 5f, thresholds, swipeToAdjacentTabEnabled = true),
        )
    }

    @Test
    fun `tap requires short press without drag or trigger within bounds`() {
        assertTrue(
            PillGesturePolicy.isTap(
                dragged = false,
                durationMs = 120L,
                longPressTimeoutMs = PillGesturePolicy.LONG_PRESS_TIMEOUT_MS,
                withinBounds = true,
                triggered = false,
            ),
        )
        assertFalse(
            PillGesturePolicy.isTap(
                dragged = true,
                durationMs = 120L,
                longPressTimeoutMs = PillGesturePolicy.LONG_PRESS_TIMEOUT_MS,
                withinBounds = true,
                triggered = false,
            ),
        )
        assertFalse(
            PillGesturePolicy.isTap(
                dragged = false,
                durationMs = PillGesturePolicy.LONG_PRESS_TIMEOUT_MS,
                longPressTimeoutMs = PillGesturePolicy.LONG_PRESS_TIMEOUT_MS,
                withinBounds = true,
                triggered = false,
            ),
        )
        assertFalse(
            PillGesturePolicy.isTap(
                dragged = false,
                durationMs = 120L,
                longPressTimeoutMs = PillGesturePolicy.LONG_PRESS_TIMEOUT_MS,
                withinBounds = false,
                triggered = false,
            ),
        )
        assertFalse(
            PillGesturePolicy.isTap(
                dragged = false,
                durationMs = 120L,
                longPressTimeoutMs = PillGesturePolicy.LONG_PRESS_TIMEOUT_MS,
                withinBounds = true,
                triggered = true,
            ),
        )
    }
}
