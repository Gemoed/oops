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
package com.common.oops.core.designsystem.component.fluid

import kotlin.math.abs

internal const val FLUID_IMPULSE_BUFFER_CAPACITY = 64
internal const val FLUID_JITTER_THRESHOLD = 0.0004f
private const val MAX_SINGLE_STEP_DELTA = 0.35f

/**
 * Zero-allocation, thread-safe circular primitive buffer bridging Compose gesture/animation
 * updates (Main thread) to the GL simulation thread.
 */
internal class FluidImpulseRingBuffer {
    val normX = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    val normY = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    val deltaX = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    val deltaY = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    val radiusScale = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    val powerScale = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    val isSwirl = BooleanArray(FLUID_IMPULSE_BUFFER_CAPACITY)

    var writeIndex: Int = 0
        private set
    var readIndex: Int = 0
        private set
    private var count: Int = 0
    private val lock = Any()

    val size: Int
        get() = synchronized(lock) { count }

    fun enqueue(
        nx: Float,
        ny: Float,
        dx: Float,
        dy: Float,
        rScale: Float,
        pScale: Float,
        swirl: Boolean,
    ): Boolean {
        if (!nx.isFinite() || !ny.isFinite() || !dx.isFinite() || !dy.isFinite()) return false
        if (!rScale.isFinite() || !pScale.isFinite() || rScale <= 0f || pScale < 0f) return false

        val clampedX = nx.coerceIn(0f, 1f)
        val clampedY = ny.coerceIn(0f, 1f)
        val clampedDx = dx.coerceIn(-MAX_SINGLE_STEP_DELTA, MAX_SINGLE_STEP_DELTA)
        val clampedDy = dy.coerceIn(-MAX_SINGLE_STEP_DELTA, MAX_SINGLE_STEP_DELTA)
        if (!swirl && abs(clampedDx) + abs(clampedDy) <= FLUID_JITTER_THRESHOLD) {
            return false
        }

        synchronized(lock) {
            val idx = writeIndex
            normX[idx] = clampedX
            normY[idx] = clampedY
            deltaX[idx] = clampedDx
            deltaY[idx] = clampedDy
            radiusScale[idx] = rScale.coerceIn(0.4f, 3.0f)
            powerScale[idx] = pScale.coerceIn(0f, 2.5f)
            isSwirl[idx] = swirl
            writeIndex = (idx + 1) % FLUID_IMPULSE_BUFFER_CAPACITY
            if (count == FLUID_IMPULSE_BUFFER_CAPACITY) {
                readIndex = (readIndex + 1) % FLUID_IMPULSE_BUFFER_CAPACITY
            } else {
                count++
            }
        }
        return true
    }

    fun drainInto(
        outX: FloatArray,
        outY: FloatArray,
        outDx: FloatArray,
        outDy: FloatArray,
        outRadiusScale: FloatArray,
        outPowerScale: FloatArray,
        outIsSwirl: BooleanArray,
    ): Int {
        synchronized(lock) {
            val n = count
            for (i in 0 until n) {
                val idx = (readIndex + i) % FLUID_IMPULSE_BUFFER_CAPACITY
                outX[i] = normX[idx]
                outY[i] = normY[idx]
                outDx[i] = deltaX[idx]
                outDy[i] = deltaY[idx]
                outRadiusScale[i] = radiusScale[idx]
                outPowerScale[i] = powerScale[idx]
                outIsSwirl[i] = isSwirl[idx]
            }
            readIndex = writeIndex
            count = 0
            return n
        }
    }

    fun clear() {
        synchronized(lock) {
            readIndex = 0
            writeIndex = 0
            count = 0
        }
    }
}
