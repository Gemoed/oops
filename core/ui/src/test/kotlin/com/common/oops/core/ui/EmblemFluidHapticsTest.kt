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
package com.common.oops.core.ui

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EmblemFluidHapticsTest {

    @Test
    fun `computeFluidDragHapticParams correlates speed and stretch inversely with interval and proportionally with scale`() {
        val slow = computeFluidDragHapticParams(speedDpPerSec = 100f, distanceFromCenterDp = 0f)
        val fastStretched = computeFluidDragHapticParams(speedDpPerSec = 1800f, distanceFromCenterDp = 160f)

        assertTrue(slow.intervalMs in 44L..115L)
        assertTrue(fastStretched.intervalMs in 44L..115L)
        assertTrue(fastStretched.intervalMs < slow.intervalMs)

        assertTrue(slow.scale in 0.18f..0.56f)
        assertTrue(fastStretched.scale in 0.18f..0.56f)
        assertTrue(fastStretched.scale > slow.scale)
    }

    @Test
    fun `computeReleaseHapticIntensity scales monotonically with release energy`() {
        val gentle = computeReleaseHapticIntensity(
            offsetXDp = 15f,
            offsetYDp = 10f,
            rotationDeg = 0f,
            velocityX = 200f,
            velocityY = 100f,
        )
        val energeticFling = computeReleaseHapticIntensity(
            offsetXDp = 120f,
            offsetYDp = 90f,
            rotationDeg = 45f,
            velocityX = 3500f,
            velocityY = -2800f,
        )

        assertTrue(gentle in 0.35f..1.0f)
        assertTrue(energeticFling in 0.35f..1.0f)
        assertTrue(energeticFling > gentle)
    }

    @Test
    fun `DragHapticPacer enforces distance and interval thresholds and resets cleanly`() {
        val pacer = DragHapticPacer()

        // Below minimum distance -> suppressed.
        assertFalse(pacer.shouldEmit(nowMs = 100L, stepDistanceDp = 4f, intervalMs = 50L, minDistanceDp = 10f))
        assertFalse(pacer.shouldEmit(nowMs = 110L, stepDistanceDp = 5f, intervalMs = 50L, minDistanceDp = 10f))

        // Crosses accumulated 10dp -> emits.
        assertTrue(pacer.shouldEmit(nowMs = 120L, stepDistanceDp = 2f, intervalMs = 50L, minDistanceDp = 10f))

        // Within interval -> suppressed even if distance >= minDistance.
        assertFalse(pacer.shouldEmit(nowMs = 145L, stepDistanceDp = 12f, intervalMs = 50L, minDistanceDp = 10f))

        // After interval elapses -> emits.
        assertTrue(pacer.shouldEmit(nowMs = 175L, stepDistanceDp = 1f, intervalMs = 50L, minDistanceDp = 10f))

        // Reset clears accumulated distance and interval timer.
        pacer.reset()
        assertFalse(pacer.shouldEmit(nowMs = 180L, stepDistanceDp = 5f, intervalMs = 50L, minDistanceDp = 10f))
        assertTrue(pacer.shouldEmit(nowMs = 185L, stepDistanceDp = 6f, intervalMs = 50L, minDistanceDp = 10f))
    }
}
