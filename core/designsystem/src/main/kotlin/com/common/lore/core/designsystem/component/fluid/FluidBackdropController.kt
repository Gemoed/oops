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

import android.view.TextureView
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalInspectionMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

internal const val FLUID_IMPULSE_BUFFER_CAPACITY = 64
internal const val FLUID_JITTER_THRESHOLD = 0.0004f
private const val MAX_SINGLE_STEP_DELTA = 0.35f
private const val BUOYANCY_CLOCK_WRAP_SEC = (2.0 * PI * 100.0).toFloat()

/**
 * Lightweight CPU-side read-only snapshot sampled inside `InteractiveLoreEmblem`'s
 * `graphicsLayer { ... }` (Phase-3 draw/layer reads only; zero Phase-1 composition reads).
 */
@Stable
class FluidBuoyancyState internal constructor() {
    var offsetXDp: Float by mutableFloatStateOf(0f)
        internal set
    var offsetYDp: Float by mutableFloatStateOf(0f)
        internal set
    var rotationDeg: Float by mutableFloatStateOf(0f)
        internal set
    var flowX: Float by mutableFloatStateOf(0f)
        internal set
    var flowY: Float by mutableFloatStateOf(0f)
        internal set
    var disturbance: Float by mutableFloatStateOf(0f)
        internal set
    var elapsedSec: Float by mutableFloatStateOf(0f)
        internal set

    internal fun reset() {
        offsetXDp = 0f
        offsetYDp = 0f
        rotationDeg = 0f
        flowX = 0f
        flowY = 0f
        disturbance = 0f
    }
}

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

/**
 * Coordinates the shared OpenGL ES 3.0 fluid backdrop simulation across `LoreNoOpenTabsStage` and
 * `TabsSheetScreen`, providing zero-allocation impulse ingestion and CPU-side emblem buoyancy.
 */
@Stable
class FluidBackdropController @VisibleForTesting internal constructor(
    val config: FluidBackdropConfig = FluidBackdropConfig.Honey,
    reducedMotion: Boolean = false,
) {
    val buoyancyState = FluidBuoyancyState()

    internal val impulseBuffer = FluidImpulseRingBuffer()

    var isReducedMotion: Boolean by mutableStateOf(reducedMotion)
        private set

    var isHardwareSupported: Boolean by mutableStateOf(true)
        internal set

    private var simulationActiveState: Boolean by mutableStateOf(false)
    val isSimulationActive: Boolean
        get() = simulationActiveState

    private var privateTintActiveState: Boolean = false
    internal val isPrivateTintActive: Boolean
        get() = privateTintActiveState

    val isFluidEnabled: Boolean
        get() = !isReducedMotion && isHardwareSupported

    private var renderer: FluidGlRenderer? = null
    private var attachedTextureView: TextureView? = null

    // CPU buoyancy & flow estimator state (Main thread only, zero allocations).
    private var emblemGrabbed: Boolean = false
    private var emblemRestCoupling: Float = 1f
    private var clockSec: Float = 0f
    private var wakeEnergy: Float = 0f
    private var wakeFlowX: Float = 0f
    private var wakeFlowY: Float = 0f

    internal fun updateReducedMotion(reducedMotion: Boolean) {
        if (isReducedMotion == reducedMotion) return
        isReducedMotion = reducedMotion
        if (reducedMotion) {
            impulseBuffer.clear()
            wakeEnergy = 0f
            wakeFlowX = 0f
            wakeFlowY = 0f
            buoyancyState.reset()
        }
        syncRendererState()
    }

    /**
     * Emits a normalized directional fluid impulse from a foreground element or pointer gesture.
     * Coordinates are screen-space pixels within [viewportWidthPx] x [viewportHeightPx].
     * Zero heap allocations; safe to call inside pointer drag loops.
     */
    fun emitImpulse(
        centerX: Float,
        centerY: Float,
        deltaX: Float,
        deltaY: Float,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        radiusScale: Float = 1.0f,
        powerScale: Float = 1.0f,
    ) {
        if (!isFluidEnabled) return
        if (!viewportWidthPx.isFinite() || !viewportHeightPx.isFinite()) return
        if (viewportWidthPx <= 0f || viewportHeightPx <= 0f) return

        val nx = centerX / viewportWidthPx
        val ny = 1f - (centerY / viewportHeightPx)
        val ndx = deltaX / viewportWidthPx
        val ndy = -deltaY / viewportHeightPx
        if (impulseBuffer.enqueue(nx, ny, ndx, ndy, radiusScale, powerScale, swirl = false)) {
            accumulateCenterWake(nx, ny, ndx, ndy, powerScale)
        }
    }

    /**
     * Emits tangential swirl impulses around ([centerX], [centerY]) for rotational gestures
     * such as two-finger twisting of the Lore emblem.
     */
    fun emitSwirlImpulse(
        centerX: Float,
        centerY: Float,
        rotationDeltaDeg: Float,
        emblemRadiusPx: Float,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
    ) {
        if (!isFluidEnabled) return
        if (!viewportWidthPx.isFinite() || !viewportHeightPx.isFinite()) return
        if (viewportWidthPx <= 0f || viewportHeightPx <= 0f) return
        if (!rotationDeltaDeg.isFinite() || abs(rotationDeltaDeg) <= 0.01f) return

        val minDim = minOf(viewportWidthPx, viewportHeightPx).coerceAtLeast(1f)
        val nx = centerX / viewportWidthPx
        val ny = 1f - (centerY / viewportHeightPx)
        val rScale = ((emblemRadiusPx / minDim) / 0.22f).coerceIn(0.85f, 2.4f)
        val angularDelta = (rotationDeltaDeg / 180f).coerceIn(-0.35f, 0.35f)
        val pScale = (abs(rotationDeltaDeg) / 14f).coerceIn(0.25f, 1.35f)
        if (impulseBuffer.enqueue(nx, ny, angularDelta, 0f, rScale, pScale, swirl = true)) {
            val centerDist = hypot(nx - 0.5f, ny - 0.5f)
            val weight = exp((-centerDist * centerDist * 6f).toDouble()).toFloat()
            wakeEnergy = (wakeEnergy + pScale * 0.25f * weight).coerceIn(0f, 1f)
        }
    }

    /**
     * Updates whether the backdrop is actively visible and unobscured.
     * When false, the GL simulation loop pauses with zero active frame updates.
     */
    fun setSimulationActive(active: Boolean) {
        if (simulationActiveState == active) return
        simulationActiveState = active
        syncRendererState()
    }

    internal fun setPrivateTintActive(active: Boolean) {
        if (privateTintActiveState == active) return
        privateTintActiveState = active
        renderer?.setPrivateTintActive(active)
    }

    fun setEmblemGrabbed(grabbed: Boolean) {
        emblemGrabbed = grabbed
    }

    internal fun attachTextureView(textureView: TextureView) {
        if (!isHardwareSupported) return
        if (attachedTextureView === textureView && renderer != null) {
            syncRendererState()
            return
        }
        attachedTextureView = textureView
        val activeRenderer = renderer ?: FluidGlRenderer(
            config = config,
            impulseBuffer = impulseBuffer,
            onHardwareUnsupported = {
                isHardwareSupported = false
                impulseBuffer.clear()
                buoyancyState.reset()
            },
        ).also { renderer = it }
        activeRenderer.attachTextureView(textureView)
        activeRenderer.setPrivateTintActive(isPrivateTintActive)
        syncRendererState()
    }

    internal fun detachTextureView(textureView: TextureView) {
        if (attachedTextureView !== textureView) return
        attachedTextureView = null
        renderer?.detachTextureView(textureView)
        syncRendererState()
    }

    internal fun dispose() {
        attachedTextureView = null
        renderer?.release()
        renderer = null
        impulseBuffer.clear()
        buoyancyState.reset()
    }

    /**
     * Advances CPU-side buoyancy & optical refraction inputs analytically from the Solace `idle`
     * figure-8 formula plus recent center-screen impulses. Zero allocations.
     */
    internal fun stepBuoyancy(dtSec: Float) {
        if (!dtSec.isFinite() || dtSec <= 0f) return
        val clampedDt = dtSec.coerceIn(0.001f, 0.05f)

        if (!isFluidEnabled) {
            emblemRestCoupling = 0f
            buoyancyState.reset()
            return
        }

        val targetCoupling = if (emblemGrabbed) 0f else 1f
        val couplingRate = if (emblemGrabbed) 18f else 4.5f
        emblemRestCoupling += (targetCoupling - emblemRestCoupling) * (clampedDt * couplingRate).coerceIn(0f, 1f)

        clockSec = (clockSec + clampedDt) % BUOYANCY_CLOCK_WRAP_SEC

        val t = clockSec * config.idleSpeed
        val idleVx = cos(t) * 0.65f + sin(t * 2f) * 0.35f
        val idleVy = cos(t * 2f) * 0.70f - sin(t) * 0.30f

        val decayVel = Math.pow(config.dissipationVel.toDouble(), (clampedDt * 60f).toDouble()).toFloat()
        val decayDist = Math.pow(config.dissipationDist.toDouble(), (clampedDt * 60f).toDouble()).toFloat()
        wakeFlowX *= decayVel
        wakeFlowY *= decayVel
        wakeEnergy *= decayDist

        val combinedFlowX = (idleVx * 0.38f + wakeFlowX * 0.62f).coerceIn(-1f, 1f)
        val combinedFlowY = (idleVy * 0.38f + wakeFlowY * 0.62f).coerceIn(-1f, 1f)
        val totalDisturbance = (0.14f + wakeEnergy * 0.86f).coerceIn(0f, 1f) * emblemRestCoupling

        buoyancyState.offsetXDp = ((sin(t) * 3.1f + wakeFlowX * 2.2f) * emblemRestCoupling).coerceIn(-5f, 5f)
        buoyancyState.offsetYDp = ((sin(t * 2f) * 2.8f - wakeFlowY * 2.8f) * emblemRestCoupling).coerceIn(-6f, 6f)
        buoyancyState.rotationDeg = ((cos(t) * 1.15f + wakeFlowX * 1.1f) * emblemRestCoupling).coerceIn(-2.2f, 2.2f)
        buoyancyState.flowX = combinedFlowX * emblemRestCoupling
        buoyancyState.flowY = combinedFlowY * emblemRestCoupling
        buoyancyState.disturbance = totalDisturbance
        buoyancyState.elapsedSec = clockSec
    }

    @VisibleForTesting
    fun drainImpulsesForTest(
        outX: FloatArray,
        outY: FloatArray,
        outDx: FloatArray,
        outDy: FloatArray,
        outRadiusScale: FloatArray,
        outPowerScale: FloatArray,
        outIsSwirl: BooleanArray,
    ): Int = impulseBuffer.drainInto(
        outX = outX,
        outY = outY,
        outDx = outDx,
        outDy = outDy,
        outRadiusScale = outRadiusScale,
        outPowerScale = outPowerScale,
        outIsSwirl = outIsSwirl,
    )

    @VisibleForTesting
    fun advanceBuoyancyForTest(dtSec: Float) = stepBuoyancy(dtSec)

    companion object {
        @VisibleForTesting
        fun createForTest(
            config: FluidBackdropConfig = FluidBackdropConfig.Honey,
            reducedMotion: Boolean = false,
        ): FluidBackdropController = FluidBackdropController(
            config = config,
            reducedMotion = reducedMotion,
        )
    }

    private fun accumulateCenterWake(
        nx: Float,
        ny: Float,
        ndx: Float,
        ndy: Float,
        powerScale: Float,
    ) {
        val dxCenter = nx - 0.5f
        val dyCenter = ny - 0.5f
        val weight = exp((-(dxCenter * dxCenter + dyCenter * dyCenter) * 5.0f).toDouble()).toFloat()
        if (weight <= 0.05f) return

        wakeFlowX = (wakeFlowX + ndx * 8.0f * weight).coerceIn(-1f, 1f)
        wakeFlowY = (wakeFlowY + ndy * 8.0f * weight).coerceIn(-1f, 1f)
        val speed = hypot(ndx, ndy)
        wakeEnergy = (wakeEnergy + speed * 4.2f * powerScale * weight).coerceIn(0f, 1f)
    }

    private fun syncRendererState() {
        val active = isFluidEnabled && isSimulationActive && attachedTextureView != null
        renderer?.setSimulationActive(active)
    }
}

val LocalFluidBackdropController = staticCompositionLocalOf<FluidBackdropController?> { null }

/**
 * Creates and remembers a persistent [FluidBackdropController] whose simulation runs only while
 * active and unobstructed, and automatically disposes GPU resources when leaving composition.
 */
@Composable
fun rememberFluidBackdropController(
    config: FluidBackdropConfig = FluidBackdropConfig.Honey,
    reducedMotion: Boolean = false,
): FluidBackdropController {
    val isInspectionMode = LocalInspectionMode.current
    val effectiveReducedMotion = reducedMotion || isInspectionMode
    val controller = remember(config) {
        FluidBackdropController(
            config = config,
            reducedMotion = effectiveReducedMotion,
        )
    }
    controller.updateReducedMotion(effectiveReducedMotion)

    val runBuoyancyLoop = controller.isFluidEnabled && controller.isSimulationActive
    LaunchedEffect(controller, runBuoyancyLoop) {
        if (!runBuoyancyLoop) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val dtSec = (frameNs - lastFrameNs) / 1_000_000_000f
                    controller.stepBuoyancy(dtSec)
                }
                lastFrameNs = frameNs
            }
        }
    }

    DisposableEffect(controller) {
        onDispose {
            controller.dispose()
        }
    }

    return controller
}
