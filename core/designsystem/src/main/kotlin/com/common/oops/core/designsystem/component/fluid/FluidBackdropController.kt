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
import kotlin.math.pow
import kotlin.math.sin

internal const val FLUID_IMPULSE_BUFFER_CAPACITY = 64
internal const val FLUID_JITTER_THRESHOLD = 0.0004f
const val FLUID_MAX_BUOYANCY_OFFSET_X_DP = 56f
const val FLUID_MAX_BUOYANCY_OFFSET_Y_DP = 72f
const val FLUID_MAX_BUOYANCY_ROTATION_DEG = 16f
private const val MAX_SINGLE_STEP_DELTA = 0.35f
private const val BUOYANCY_CLOCK_WRAP_SEC = (2.0 * PI * 100.0).toFloat()
private const val CENTER_SPRING_STIFFNESS = 6.5f
private const val HONEY_LINEAR_DAMPING = 5.0f
private const val FLOW_PUSH_ACCEL_DP = 520f
private const val ROT_SPRING_STIFFNESS = 8.0f
private const val ROT_DAMPING = 5.6f
private const val FLOW_TORQUE_DEG = 120f

/**
 * Lightweight CPU-side read-only snapshot sampled inside `InteractiveOopsEmblem`'s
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
 * Coordinates the shared OpenGL ES 3.0 fluid backdrop simulation across `OopsNoOpenTabsStage` and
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
    private var wakeSwirl: Float = 0f
    private var driftXDp: Float = 0f
    private var driftYDp: Float = 0f
    private var driftVelXDp: Float = 0f
    private var driftVelYDp: Float = 0f
    private var driftRotDeg: Float = 0f
    private var driftRotVelDeg: Float = 0f

    internal fun updateReducedMotion(reducedMotion: Boolean) {
        if (isReducedMotion == reducedMotion) return
        isReducedMotion = reducedMotion
        if (reducedMotion) {
            impulseBuffer.clear()
            resetWakeAndDrift()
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
            val minDim = minOf(viewportWidthPx, viewportHeightPx).coerceAtLeast(1f)
            accumulateCenterWake(
                nx = nx,
                ny = ny,
                ndx = deltaX / minDim,
                ndy = -deltaY / minDim,
                powerScale = powerScale,
            )
        }
    }

    /**
     * Emits tangential swirl impulses around ([centerX], [centerY]) for rotational gestures
     * such as two-finger twisting of the Oops emblem.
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
            val emblemNormX = 0.5f + (driftXDp / 400f).coerceIn(-0.35f, 0.35f)
            val emblemNormY = 0.5f - (driftYDp / 800f).coerceIn(-0.35f, 0.35f)
            val distSq = (nx - emblemNormX) * (nx - emblemNormX) + (ny - emblemNormY) * (ny - emblemNormY)
            val weight = (exp((-distSq * 3.0f).toDouble()).toFloat() * 0.85f + 0.15f).coerceIn(0.15f, 1.0f)
            wakeSwirl = (wakeSwirl + angularDelta * 2.4f * weight).coerceIn(-1f, 1f)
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

    /**
     * Transfers current fluid-driven drift seamlessly into direct pointer manipulation on grab,
     * preventing any visual jump when touching an emblem that has floated away from center.
     */
    fun consumeBuoyancyIntoGrab() {
        emblemGrabbed = true
        emblemRestCoupling = 0f
        driftXDp = 0f
        driftYDp = 0f
        driftVelXDp = 0f
        driftVelYDp = 0f
        driftRotDeg = 0f
        driftRotVelDeg = 0f
        buoyancyState.offsetXDp = 0f
        buoyancyState.offsetYDp = 0f
        buoyancyState.rotationDeg = 0f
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
     * Advances CPU-side viscous honey floating-body physics & optical refraction inputs.
     * Distortion pushes the emblem freely in any direction and gradually lets it glide back
     * to center when distortion subsides. Zero allocations.
     */
    internal fun stepBuoyancy(dtSec: Float) {
        if (!dtSec.isFinite() || dtSec <= 0f) return
        val clampedDt = dtSec.coerceIn(0.001f, 0.05f)

        if (!isFluidEnabled) {
            emblemRestCoupling = 0f
            resetWakeAndDrift()
            buoyancyState.reset()
            return
        }

        val targetCoupling = if (emblemGrabbed) 0f else 1f
        val couplingRate = if (emblemGrabbed) 18f else 3.5f
        emblemRestCoupling += (targetCoupling - emblemRestCoupling) * (clampedDt * couplingRate).coerceIn(0f, 1f)

        clockSec = (clockSec + clampedDt) % BUOYANCY_CLOCK_WRAP_SEC

        val t = clockSec * config.idleSpeed
        val idleVx = cos(t) * 0.65f + sin(t * 2f) * 0.35f
        val idleVy = cos(t * 2f) * 0.70f - sin(t) * 0.30f

        val dtFrames = (clampedDt * 60f).toDouble()
        val decayVel = config.dissipationVel.toDouble().pow(dtFrames).toFloat()
        val decayDist = config.dissipationDist.toDouble().pow(dtFrames).toFloat()
        wakeFlowX *= decayVel
        wakeFlowY *= decayVel
        wakeSwirl *= decayVel
        wakeEnergy *= decayDist
        if (abs(wakeFlowX) < 0.0005f) wakeFlowX = 0f
        if (abs(wakeFlowY) < 0.0005f) wakeFlowY = 0f
        if (abs(wakeSwirl) < 0.0005f) wakeSwirl = 0f
        if (wakeEnergy < 0.0005f) wakeEnergy = 0f

        if (!emblemGrabbed) {
            val stepCount = if (clampedDt > 0.02f) 2 else 1
            val stepDt = clampedDt / stepCount
            val eddyX = sin(t * 1.7f) * 0.08f * wakeEnergy
            val eddyY = cos(t * 1.3f) * 0.08f * wakeEnergy
            val driveX = (wakeFlowX + eddyX).coerceIn(-1.2f, 1.2f)
            val driveY = (wakeFlowY + eddyY).coerceIn(-1.2f, 1.2f)
            val torque = (wakeSwirl * 1.25f + wakeFlowX * 0.45f) * FLOW_TORQUE_DEG

            for (step in 0 until stepCount) {
                val accelX = (driveX * FLOW_PUSH_ACCEL_DP) -
                    (CENTER_SPRING_STIFFNESS * driftXDp) -
                    (HONEY_LINEAR_DAMPING * driftVelXDp)
                val accelY = (-driveY * FLOW_PUSH_ACCEL_DP) -
                    (CENTER_SPRING_STIFFNESS * driftYDp) -
                    (HONEY_LINEAR_DAMPING * driftVelYDp)

                driftVelXDp += accelX * stepDt
                driftVelYDp += accelY * stepDt
                driftXDp += driftVelXDp * stepDt
                driftYDp += driftVelYDp * stepDt

                if (driftXDp > FLUID_MAX_BUOYANCY_OFFSET_X_DP) {
                    driftXDp = FLUID_MAX_BUOYANCY_OFFSET_X_DP
                    if (driftVelXDp > 0f) driftVelXDp = 0f
                } else if (driftXDp < -FLUID_MAX_BUOYANCY_OFFSET_X_DP) {
                    driftXDp = -FLUID_MAX_BUOYANCY_OFFSET_X_DP
                    if (driftVelXDp < 0f) driftVelXDp = 0f
                }
                if (driftYDp > FLUID_MAX_BUOYANCY_OFFSET_Y_DP) {
                    driftYDp = FLUID_MAX_BUOYANCY_OFFSET_Y_DP
                    if (driftVelYDp > 0f) driftVelYDp = 0f
                } else if (driftYDp < -FLUID_MAX_BUOYANCY_OFFSET_Y_DP) {
                    driftYDp = -FLUID_MAX_BUOYANCY_OFFSET_Y_DP
                    if (driftVelYDp < 0f) driftVelYDp = 0f
                }

                val rotAccel = torque - (ROT_SPRING_STIFFNESS * driftRotDeg) - (ROT_DAMPING * driftRotVelDeg)
                driftRotVelDeg += rotAccel * stepDt
                driftRotDeg = (driftRotDeg + driftRotVelDeg * stepDt)
                    .coerceIn(-FLUID_MAX_BUOYANCY_ROTATION_DEG, FLUID_MAX_BUOYANCY_ROTATION_DEG)
            }

            if (wakeEnergy == 0f && abs(driftXDp) < 0.01f && abs(driftVelXDp) < 0.02f) {
                driftXDp = 0f
                driftVelXDp = 0f
            }
            if (wakeEnergy == 0f && abs(driftYDp) < 0.01f && abs(driftVelYDp) < 0.02f) {
                driftYDp = 0f
                driftVelYDp = 0f
            }
            if (wakeEnergy == 0f && abs(driftRotDeg) < 0.01f && abs(driftRotVelDeg) < 0.02f) {
                driftRotDeg = 0f
                driftRotVelDeg = 0f
            }
        }

        val combinedFlowX = (idleVx * 0.25f + wakeFlowX * 0.75f).coerceIn(-1f, 1f)
        val combinedFlowY = (idleVy * 0.25f + wakeFlowY * 0.75f).coerceIn(-1f, 1f)
        val totalDisturbance = (0.06f + wakeEnergy * 0.94f).coerceIn(0f, 1f) * emblemRestCoupling

        buoyancyState.offsetXDp = (driftXDp * emblemRestCoupling)
            .coerceIn(-FLUID_MAX_BUOYANCY_OFFSET_X_DP, FLUID_MAX_BUOYANCY_OFFSET_X_DP)
        buoyancyState.offsetYDp = (driftYDp * emblemRestCoupling)
            .coerceIn(-FLUID_MAX_BUOYANCY_OFFSET_Y_DP, FLUID_MAX_BUOYANCY_OFFSET_Y_DP)
        buoyancyState.rotationDeg = (driftRotDeg * emblemRestCoupling)
            .coerceIn(-FLUID_MAX_BUOYANCY_ROTATION_DEG, FLUID_MAX_BUOYANCY_ROTATION_DEG)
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

    private fun resetWakeAndDrift() {
        wakeEnergy = 0f
        wakeFlowX = 0f
        wakeFlowY = 0f
        wakeSwirl = 0f
        driftXDp = 0f
        driftYDp = 0f
        driftVelXDp = 0f
        driftVelYDp = 0f
        driftRotDeg = 0f
        driftRotVelDeg = 0f
    }

    private fun accumulateCenterWake(
        nx: Float,
        ny: Float,
        ndx: Float,
        ndy: Float,
        powerScale: Float,
    ) {
        val emblemNormX = 0.5f + (driftXDp / 400f).coerceIn(-0.35f, 0.35f)
        val emblemNormY = 0.5f - (driftYDp / 800f).coerceIn(-0.35f, 0.35f)
        val dxCenter = nx - emblemNormX
        val dyCenter = ny - emblemNormY
        val distSq = dxCenter * dxCenter + dyCenter * dyCenter
        val weight = (exp((-distSq * 1.8f).toDouble()).toFloat() * 0.82f + 0.18f).coerceIn(0.18f, 1.0f)

        wakeFlowX = (wakeFlowX + ndx * 11.0f * weight * powerScale).coerceIn(-1f, 1f)
        wakeFlowY = (wakeFlowY + ndy * 11.0f * weight * powerScale).coerceIn(-1f, 1f)
        val torqueCross = (dxCenter * ndy - dyCenter * ndx) * 9.0f * weight * powerScale
        wakeSwirl = (wakeSwirl + torqueCross).coerceIn(-1f, 1f)
        val speed = hypot(ndx, ndy)
        wakeEnergy = (wakeEnergy + speed * 4.5f * powerScale * weight).coerceIn(0f, 1f)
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
