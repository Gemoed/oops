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

import com.common.oops.core.designsystem.component.fluid.FLUID_MAX_BUOYANCY_OFFSET_X_DP
import com.common.oops.core.designsystem.component.fluid.FLUID_MAX_BUOYANCY_OFFSET_Y_DP
import com.common.oops.core.designsystem.component.fluid.FLUID_MAX_BUOYANCY_ROTATION_DEG
import com.common.oops.core.designsystem.component.fluid.FluidBackdropConfig
import com.common.oops.core.designsystem.component.fluid.FluidBackdropController
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TEST_BUFFER_CAPACITY = 64

class InteractiveOopsEmblemFluidTest {

    @Test
    fun `emitEmblemMotionImpulse maps offset and pan into viewport fluid impulse`() {
        val controller = FluidBackdropController.createForTest(
            config = FluidBackdropConfig.Honey,
            reducedMotion = false,
        )

        emitEmblemMotionImpulse(
            fluidController = controller,
            offsetX = 100f,
            offsetY = -200f,
            deltaX = 40f,
            deltaY = -80f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
            powerScale = 1.05f,
        )

        val x = FloatArray(TEST_BUFFER_CAPACITY)
        val y = FloatArray(TEST_BUFFER_CAPACITY)
        val dx = FloatArray(TEST_BUFFER_CAPACITY)
        val dy = FloatArray(TEST_BUFFER_CAPACITY)
        val r = FloatArray(TEST_BUFFER_CAPACITY)
        val p = FloatArray(TEST_BUFFER_CAPACITY)
        val swirl = BooleanArray(TEST_BUFFER_CAPACITY)

        val count = controller.drainImpulsesForTest(x, y, dx, dy, r, p, swirl)
        assertEquals(1, count)
        assertFalse(swirl[0])
        assertEquals(0.60f, x[0], 0.001f)
        assertEquals(0.60f, y[0], 0.001f)
        assertEquals(0.04f, dx[0], 0.001f)
        assertEquals(0.04f, dy[0], 0.001f)
        assertEquals(1.15f, r[0], 0.001f)
        assertEquals(1.05f, p[0], 0.001f)
    }

    @Test
    fun `emitEmblemTwistImpulse emits rotational swirl impulse around emblem center`() {
        val controller = FluidBackdropController.createForTest(
            config = FluidBackdropConfig.Honey,
            reducedMotion = false,
        )

        emitEmblemTwistImpulse(
            fluidController = controller,
            offsetX = 0f,
            offsetY = 0f,
            rotationDeltaDeg = 18f,
            emblemSizePx = 220f,
            scale = 1.4f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
        )

        val x = FloatArray(TEST_BUFFER_CAPACITY)
        val y = FloatArray(TEST_BUFFER_CAPACITY)
        val dx = FloatArray(TEST_BUFFER_CAPACITY)
        val dy = FloatArray(TEST_BUFFER_CAPACITY)
        val r = FloatArray(TEST_BUFFER_CAPACITY)
        val p = FloatArray(TEST_BUFFER_CAPACITY)
        val swirl = BooleanArray(TEST_BUFFER_CAPACITY)

        val count = controller.drainImpulsesForTest(x, y, dx, dy, r, p, swirl)
        assertEquals(1, count)
        assertTrue(swirl[0])
        assertEquals(0.5f, x[0], 0.001f)
        assertEquals(0.5f, y[0], 0.001f)
        assertTrue(dx[0] > 0f)
        assertTrue(p[0] > 0.5f)
    }

    @Test
    fun `resolveEmblemBuoyancySample clamps values and zeros under reduced motion`() {
        val controller = FluidBackdropController.createForTest(
            config = FluidBackdropConfig.Honey,
            reducedMotion = false,
        )
        repeat(30) { controller.advanceBuoyancyForTest(1f / 60f) }

        val activeSample = resolveEmblemBuoyancySample(
            buoyancyState = controller.buoyancyState,
            reducedMotion = false,
        )
        assertTrue(activeSample.offsetXDp in -FLUID_MAX_BUOYANCY_OFFSET_X_DP..FLUID_MAX_BUOYANCY_OFFSET_X_DP)
        assertTrue(activeSample.offsetYDp in -FLUID_MAX_BUOYANCY_OFFSET_Y_DP..FLUID_MAX_BUOYANCY_OFFSET_Y_DP)
        assertTrue(activeSample.rotationDeg in -FLUID_MAX_BUOYANCY_ROTATION_DEG..FLUID_MAX_BUOYANCY_ROTATION_DEG)
        assertTrue(activeSample.disturbance > 0f)

        val reducedSample = resolveEmblemBuoyancySample(
            buoyancyState = controller.buoyancyState,
            reducedMotion = true,
        )
        assertEquals(0f, reducedSample.offsetXDp, 0.0001f)
        assertEquals(0f, reducedSample.offsetYDp, 0.0001f)
        assertEquals(0f, reducedSample.rotationDeg, 0.0001f)
        assertEquals(0f, reducedSample.disturbance, 0.0001f)
    }
}
