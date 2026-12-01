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
package com.common.lore.core.designsystem.component.fluid

import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FluidBackdropControllerTest {

    @Test
    fun `honey preset matches Solace fluid-distortion parameters and bounds`() {
        val honey = FluidBackdropConfig.Honey
        assertEquals(0.038f, honey.cursorSize, 0.0001f)
        assertEquals(0.20f, honey.cursorPower, 0.0001f)
        assertEquals(0.34f, honey.distortion, 0.0001f)
        assertEquals(0.12f, honey.softness, 0.0001f)
        assertEquals(0.18f, honey.gloss, 0.0001f)
        assertEquals(0.22f, honey.swirl, 0.0001f)
        assertEquals(0.948f, honey.dissipationVel, 0.0001f)
        assertEquals(0.970f, honey.dissipationDist, 0.0001f)
        assertEquals(0.42f, honey.idleSpeed, 0.0001f)
        assertEquals(0.45f, honey.idlePowerScale, 0.0001f)

        assertFailsWith<IllegalArgumentException> { FluidBackdropConfig(cursorSize = 0f) }
        assertFailsWith<IllegalArgumentException> { FluidBackdropConfig(distortion = 1.5f) }
        assertFailsWith<IllegalArgumentException> { FluidBackdropConfig(dissipationVel = -0.1f) }
        assertFailsWith<IllegalArgumentException> { FluidBackdropConfig(gloss = 1.1f) }
    }

    @Test
    fun `ring buffer suppresses micro-jitter and clamps coordinates and deltas`() {
        val buffer = FluidImpulseRingBuffer()

        // Micro-jitter <= 0.0004f is dropped unless swirl == true.
        assertFalse(buffer.enqueue(0.5f, 0.5f, 0.0002f, -0.0001f, 1f, 1f, swirl = false))
        assertEquals(0, buffer.size)

        // Swirl impulse is accepted even with tiny linear delta.
        assertTrue(buffer.enqueue(0.5f, 0.5f, 0.05f, 0f, 1.2f, 0.8f, swirl = true))
        // Extreme out-of-bounds coordinates and deltas are clamped safely.
        assertTrue(buffer.enqueue(-0.4f, 1.8f, 2.5f, -3.0f, 1f, 1f, swirl = false))
        assertEquals(2, buffer.size)

        val x = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val y = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val dx = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val dy = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val r = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val p = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val swirl = BooleanArray(FLUID_IMPULSE_BUFFER_CAPACITY)

        val drained = buffer.drainInto(x, y, dx, dy, r, p, swirl)
        assertEquals(2, drained)
        assertEquals(0, buffer.size)

        assertTrue(swirl[0])
        assertFalse(swirl[1])
        assertEquals(0f, x[1], 0.0001f)
        assertEquals(1f, y[1], 0.0001f)
        assertEquals(0.35f, dx[1], 0.0001f)
        assertEquals(-0.35f, dy[1], 0.0001f)
    }

    @Test
    fun `ring buffer overwrites oldest slots cleanly on capacity wraparound`() {
        val buffer = FluidImpulseRingBuffer()
        for (i in 0 until FLUID_IMPULSE_BUFFER_CAPACITY + 10) {
            assertTrue(
                buffer.enqueue(
                    nx = i / 100f,
                    ny = 0.5f,
                    dx = 0.05f,
                    dy = 0f,
                    rScale = 1f,
                    pScale = 1f,
                    swirl = false,
                ),
            )
        }
        assertEquals(FLUID_IMPULSE_BUFFER_CAPACITY, buffer.size)

        val x = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val y = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val dx = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val dy = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val r = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val p = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val swirl = BooleanArray(FLUID_IMPULSE_BUFFER_CAPACITY)

        val drained = buffer.drainInto(x, y, dx, dy, r, p, swirl)
        assertEquals(FLUID_IMPULSE_BUFFER_CAPACITY, drained)
        assertEquals(10 / 100f, x[0], 0.0001f)
        assertEquals((FLUID_IMPULSE_BUFFER_CAPACITY + 9) / 100f, x[drained - 1], 0.0001f)
    }

    @Test
    fun `controller converts screen space Y-down coordinates to GL Y-up and settles after impulses`() {
        val controller = FluidBackdropController(config = FluidBackdropConfig.Honey, reducedMotion = false)

        controller.emitImpulse(
            centerX = 540f,
            centerY = 500f,
            deltaX = 54f,
            deltaY = -100f,
            viewportWidthPx = 1080f,
            viewportHeightPx = 2000f,
        )

        val x = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val y = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val dx = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val dy = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val r = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val p = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
        val swirl = BooleanArray(FLUID_IMPULSE_BUFFER_CAPACITY)

        val count = controller.impulseBuffer.drainInto(x, y, dx, dy, r, p, swirl)
        assertEquals(1, count)
        assertEquals(0.5f, x[0], 0.001f)
        assertEquals(0.75f, y[0], 0.001f)
        assertEquals(0.05f, dx[0], 0.001f)
        assertEquals(0.05f, dy[0], 0.001f)

        // Advance buoyancy across frames and ensure values remain within contract bounds.
        repeat(60) { controller.stepBuoyancy(1f / 60f) }
        val b = controller.buoyancyState
        assertTrue(b.offsetXDp in -5f..5f)
        assertTrue(b.offsetYDp in -6f..6f)
        assertTrue(b.rotationDeg in -2.2f..2.2f)
        assertTrue(b.flowX in -1f..1f)
        assertTrue(b.flowY in -1f..1f)
        assertTrue(b.disturbance in 0f..1f)

        // When emblem is grabbed, buoyancy yields to 0 for 1:1 pointer control.
        controller.setEmblemGrabbed(true)
        repeat(45) { controller.stepBuoyancy(1f / 60f) }
        assertTrue(abs(b.offsetXDp) < 0.05f)
        assertTrue(abs(b.offsetYDp) < 0.05f)
        assertTrue(abs(b.rotationDeg) < 0.05f)
    }

    @Test
    fun `reduced motion drops impulses and zeroes buoyancy`() {
        val controller = FluidBackdropController(config = FluidBackdropConfig.Honey, reducedMotion = true)
        controller.emitImpulse(
            centerX = 500f,
            centerY = 800f,
            deltaX = 80f,
            deltaY = -120f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
        )
        controller.emitSwirlImpulse(
            centerX = 500f,
            centerY = 800f,
            rotationDeltaDeg = 25f,
            emblemRadiusPx = 180f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
        )
        assertEquals(0, controller.impulseBuffer.size)

        controller.stepBuoyancy(0.016f)
        assertEquals(0f, controller.buoyancyState.offsetXDp, 0.0001f)
        assertEquals(0f, controller.buoyancyState.offsetYDp, 0.0001f)
        assertEquals(0f, controller.buoyancyState.rotationDeg, 0.0001f)
        assertEquals(0f, controller.buoyancyState.disturbance, 0.0001f)
    }
}
