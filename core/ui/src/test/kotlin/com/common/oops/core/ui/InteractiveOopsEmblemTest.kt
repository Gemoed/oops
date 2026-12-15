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
import kotlin.math.hypot
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InteractiveOopsEmblemTest {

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
    fun `computeDetentTicksCrossed counts 15 degree steps across multi-turn positive and negative rotations`() {
        val (noTicks, angle0) = computeDetentTicksCrossed(previousDetentAngle = 0f, currentAngle = 14.5f)
        assertEquals(0, noTicks)
        assertEquals(0f, angle0, 0.001f)

        val (oneTick, angle15) = computeDetentTicksCrossed(previousDetentAngle = 0f, currentAngle = 18f)
        assertEquals(1, oneTick)
        assertEquals(15f, angle15, 0.001f)

        val (multiTicks, angle390) = computeDetentTicksCrossed(previousDetentAngle = 15f, currentAngle = 400f)
        assertEquals(25, multiTicks)
        assertEquals(390f, angle390, 0.001f)

        val (reverseTicks, angle345) = computeDetentTicksCrossed(previousDetentAngle = 390f, currentAngle = 335f)
        assertEquals(3, reverseTicks)
        assertEquals(345f, angle345, 0.001f)

        val (negTurnTicks, angleNeg405) = computeDetentTicksCrossed(previousDetentAngle = 0f, currentAngle = -410f)
        assertEquals(27, negTurnTicks)
        assertEquals(-405f, angleNeg405, 0.001f)
    }

    @Test
    fun `emblem initial state starts off-screen at entryOffsetPx when animateLogoEntry is true`() {
        val entryOffsetPx = 640f
        val fullMotionOffset = resolveEmblemEntryOffsetPx(
            entryOffsetPx = entryOffsetPx,
            reducedMotion = false,
        )
        assertEquals(entryOffsetPx, fullMotionOffset, 0.001f)

        val animatedState = InteractiveOopsEmblemState(initialEntryOffsetPx = fullMotionOffset)
        assertEquals(entryOffsetPx, animatedState.offsetY.value, 0.001f)

        val reducedMotionOffset = resolveEmblemEntryOffsetPx(
            entryOffsetPx = entryOffsetPx,
            reducedMotion = true,
        )
        assertEquals(entryOffsetPx * 0.25f, reducedMotionOffset, 0.001f)

        val restingState = InteractiveOopsEmblemState(initialEntryOffsetPx = 0f)
        assertEquals(0f, restingState.offsetY.value, 0.001f)
    }

    @Test
    fun `shouldTriggerReleaseHaptic fires only for meaningful displacement, rotation, or fling speed`() {
        assertFalse(
            shouldTriggerReleaseHaptic(
                offsetX = 17f,
                offsetY = 0f,
                rotationDeg = 9.5f,
                velocityX = 440f,
                velocityY = 0f,
            ),
        )
        assertTrue(
            shouldTriggerReleaseHaptic(
                offsetX = 19f,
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
                rotationDeg = -11f,
                velocityX = 0f,
                velocityY = 0f,
            ),
        )
        assertTrue(
            shouldTriggerReleaseHaptic(
                offsetX = 0f,
                offsetY = 0f,
                rotationDeg = 0f,
                velocityX = 460f,
                velocityY = 0f,
            ),
        )
    }
}
