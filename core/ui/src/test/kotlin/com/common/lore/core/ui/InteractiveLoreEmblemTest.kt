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
package com.common.lore.core.ui

import org.junit.Test
import kotlin.math.hypot
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InteractiveLoreEmblemTest {

    @Test
    fun `clampFlingVelocity leaves speeds within cap untouched`() {
        val result = clampFlingVelocity(velocityX = 1200f, velocityY = -1600f)
        assertEquals(1200f, result.x, 0.01f)
        assertEquals(-1600f, result.y, 0.01f)
    }

    @Test
    fun `clampFlingVelocity clamps magnitude proportionally while preserving direction`() {
        val result = clampFlingVelocity(velocityX = 6000f, velocityY = 8000f)
        val clampedSpeed = hypot(result.x, result.y)
        assertEquals(MAX_FLING_SPEED_PX_PER_SEC, clampedSpeed, 0.5f)
        assertEquals(0.6f, result.x / clampedSpeed, 0.001f)
        assertEquals(0.8f, result.y / clampedSpeed, 0.001f)
    }

    @Test
    fun `clampFlingVelocity sanitizes non-finite inputs to zero`() {
        val nanResult = clampFlingVelocity(velocityX = Float.NaN, velocityY = 500f)
        assertEquals(0f, nanResult.x, 0.001f)
        assertEquals(0f, nanResult.y, 0.001f)

        val infResult = clampFlingVelocity(velocityX = 500f, velocityY = Float.POSITIVE_INFINITY)
        assertEquals(0f, infResult.x, 0.001f)
        assertEquals(0f, infResult.y, 0.001f)
    }

    @Test
    fun `computeDetentTicksCrossed counts 18 degree steps across multi-turn positive and negative rotations`() {
        val (noTicks, angle0) = computeDetentTicksCrossed(previousDetentAngle = 0f, currentAngle = 17.5f)
        assertEquals(0, noTicks)
        assertEquals(0f, angle0, 0.001f)

        val (oneTick, angle18) = computeDetentTicksCrossed(previousDetentAngle = 0f, currentAngle = 21f)
        assertEquals(1, oneTick)
        assertEquals(18f, angle18, 0.001f)

        val (multiTicks, angle396) = computeDetentTicksCrossed(previousDetentAngle = 18f, currentAngle = 400f)
        assertEquals(21, multiTicks)
        assertEquals(396f, angle396, 0.001f)

        val (reverseTicks, angle342) = computeDetentTicksCrossed(previousDetentAngle = 396f, currentAngle = 335f)
        assertEquals(3, reverseTicks)
        assertEquals(342f, angle342, 0.001f)

        val (negTurnTicks, angleNeg396) = computeDetentTicksCrossed(previousDetentAngle = 0f, currentAngle = -405f)
        assertEquals(22, negTurnTicks)
        assertEquals(-396f, angleNeg396, 0.001f)
    }

    @Test
    fun `emblem initial state starts off-screen at entryOffsetPx when animateLogoEntry is true`() {
        val entryOffsetPx = 640f
        val fullMotionOffset = resolveEmblemEntryOffsetPx(
            entryOffsetPx = entryOffsetPx,
            reducedMotion = false,
        )
        assertEquals(entryOffsetPx, fullMotionOffset, 0.001f)

        val animatedState = InteractiveLoreEmblemState(initialEntryOffsetPx = fullMotionOffset)
        assertEquals(entryOffsetPx, animatedState.offsetY.value, 0.001f)

        val reducedMotionOffset = resolveEmblemEntryOffsetPx(
            entryOffsetPx = entryOffsetPx,
            reducedMotion = true,
        )
        assertEquals(entryOffsetPx * 0.25f, reducedMotionOffset, 0.001f)

        val restingState = InteractiveLoreEmblemState(initialEntryOffsetPx = 0f)
        assertEquals(0f, restingState.offsetY.value, 0.001f)
    }

    @Test
    fun `shouldTriggerReleaseHaptic fires only for meaningful displacement, rotation, or fling speed`() {
        assertFalse(
            shouldTriggerReleaseHaptic(
                offsetX = 4f,
                offsetY = 6f,
                rotationDeg = 2f,
                velocityX = 80f,
                velocityY = 120f,
            ),
        )
        assertTrue(
            shouldTriggerReleaseHaptic(
                offsetX = 40f,
                offsetY = 0f,
                rotationDeg = 0f,
                velocityX = 0f,
                velocityY = 0f,
            ),
        )
        assertTrue(
            shouldTriggerReleaseHaptic(
                offsetX = 0f,
                offsetY = 0f,
                rotationDeg = -25f,
                velocityX = 0f,
                velocityY = 0f,
            ),
        )
        assertTrue(
            shouldTriggerReleaseHaptic(
                offsetX = 0f,
                offsetY = 0f,
                rotationDeg = 0f,
                velocityX = 750f,
                velocityY = 0f,
            ),
        )
    }
}
