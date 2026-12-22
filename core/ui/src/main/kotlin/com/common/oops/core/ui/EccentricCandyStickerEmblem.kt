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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.component.AtmosphereFlowController
import com.common.oops.core.designsystem.component.LocalAtmosphereFlowController
import com.common.oops.core.designsystem.component.OopsAtmosphericBackdrop
import com.common.oops.core.designsystem.component.OopsCandyStickerMark
import com.common.oops.core.designsystem.component.rememberIsDarkThemeSurface
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

// Spin and hold-scale pivot around the sticker's geometric center.
private const val STICKER_CENTER_PIVOT_X = 0.50f
private const val STICKER_CENTER_PIVOT_Y = 0.50f
private const val MIN_SPIN_MOMENTUM_DEG_PER_SEC = 105f
private const val SETTLE_SPIN_THRESHOLD_DEG_PER_SEC = 55f
private const val SPIN_FRICTION_PER_SEC = 1.65f
private const val PRESS_LIFT_SCALE = 1.06f

internal fun resolveEmblemEntryOffsetPx(
    entryOffsetPx: Float,
    reducedMotion: Boolean,
): Float = if (reducedMotion) entryOffsetPx * 0.25f else entryOffsetPx

/**
 * Interactive **Option 3 — Pirata One 'o' Candy Sticker** emblem supporting:
 * 1. **Rest:** Horizontally aligned (`0°`) with gentle ambient vertical float.
 * 2. **Hold & Center Lift:** Touch lifts sticker (`1.06×` around center + deepened shadow).
 * 3. **Center Physics Spin:** Flicking the outer contour spins it smoothly around the sticker's center
 *    with rotational inertia, `15°` haptic detents, and congruent settle back to `0°`.
 * 4. **Drag & Elastic Snap-Back:** Dragging/tossing anywhere moves the sticker across the Candy
 *    Land Sky mesh, stirring the clouds before springing back home.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EccentricCandyStickerEmblem(
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
    emblemSize: Dp = 196.dp,
    animateLogoEntry: Boolean = false,
    entryOffsetPx: Float = 0f,
    reducedMotion: Boolean = false,
    isActive: Boolean = true,
    isDarkSurface: Boolean = rememberIsDarkThemeSurface(),
    flowController: AtmosphereFlowController? = LocalAtmosphereFlowController.current,
    onEmblemEntryConsumed: () -> Unit = {},
    onGrab: ((uptimeMs: Long) -> Unit)? = null,
    onDragStep: ((deltaXPx: Float, deltaYPx: Float, offsetXPx: Float, offsetYPx: Float, uptimeMs: Long) -> Unit)? = null,
    onTwistDetent: (() -> Unit)? = null,
    onRelease: ((offsetXPx: Float, offsetYPx: Float, rotationDeg: Float, velocityXPx: Float, velocityYPx: Float) -> Unit)? = null,
) {
    val isInspectionMode = LocalInspectionMode.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motionScheme = OopsMotion.expressive
    val springSnapSpec = remember(motionScheme) { motionScheme.defaultSpatialSpec<Float>() }
    val scaleSpringSpec = remember(motionScheme) { motionScheme.fastSpatialSpec<Float>() }
    val spinSettleSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )
    }

    val effectiveReducedMotion = reducedMotion || (flowController?.isReducedMotion == true)
    val effectiveEntryOffsetPx = resolveEmblemEntryOffsetPx(
        entryOffsetPx = entryOffsetPx,
        reducedMotion = effectiveReducedMotion,
    )

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(if (animateLogoEntry) effectiveEntryOffsetPx else 0f) }
    val rotationDeg = remember { Animatable(REST_STICKER_TILT_DEG) }
    val pressScale = remember { Animatable(1f) }
    val elevationProgress = remember { Animatable(0f) }

    var isPressed by remember { mutableStateOf(false) }
    var isSpinning by remember { mutableStateOf(false) }
    var isEntering by remember { mutableStateOf(animateLogoEntry && effectiveEntryOffsetPx > 0f) }
    var isDirectDragActive by remember { mutableStateOf(false) }
    var activeDragX by remember { mutableFloatStateOf(0f) }
    var activeDragY by remember { mutableFloatStateOf(0f) }
    var activeSpinDeg by remember { mutableFloatStateOf(REST_STICKER_TILT_DEG) }
    var activeSpringJob by remember { mutableStateOf<Job?>(null) }
    var activeSpinJob by remember { mutableStateOf<Job?>(null) }
    var ambientClockSec by remember { mutableFloatStateOf(0f) }

    val entrySpringSpec = remember(effectiveReducedMotion) {
        if (effectiveReducedMotion) {
            spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1400f)
        } else {
            spring<Float>(dampingRatio = 0.76f, stiffness = 340f)
        }
    }

    LaunchedEffect(animateLogoEntry, effectiveEntryOffsetPx, effectiveReducedMotion, flowController) {
        if (animateLogoEntry) {
            activeSpringJob?.cancel()
            activeSpinJob?.cancel()
            isDirectDragActive = false
            isSpinning = false
            isEntering = effectiveEntryOffsetPx > 0f
            offsetX.snapTo(0f)
            pressScale.snapTo(1f)
            elevationProgress.snapTo(0f)
            rotationDeg.snapTo(REST_STICKER_TILT_DEG)
            activeSpinDeg = REST_STICKER_TILT_DEG
            offsetY.snapTo(effectiveEntryOffsetPx)
            onEmblemEntryConsumed()
            var prevEntryY = effectiveEntryOffsetPx
            activeSpringJob = scope.launch {
                try {
                    offsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = entrySpringSpec,
                    ) {
                        val dy = value - prevEntryY
                        prevEntryY = value
                        flowController?.addImpulse(
                            deltaX = 0f,
                            deltaY = dy,
                            viewportWidthPx = (entryOffsetPx * 1.8f).coerceAtLeast(1f),
                            viewportHeightPx = (entryOffsetPx * 2f).coerceAtLeast(1f),
                            strength = 0.85f,
                        )
                    }
                } finally {
                    isEntering = false
                }
            }
        }
    }

    val shouldAnimateAmbient = isActive &&
        !effectiveReducedMotion &&
        !isInspectionMode &&
        !isPressed &&
        !isSpinning &&
        !isEntering

    LaunchedEffect(shouldAnimateAmbient) {
        if (!shouldAnimateAmbient) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    ambientClockSec = (ambientClockSec + dt) % 628.3185f
                }
                lastNs = frameNs
            }
        }
    }

    val minSpinArmPx = with(density) { 24.dp.toPx() }
    val pivotOrigin = remember {
        TransformOrigin(
            pivotFractionX = STICKER_CENTER_PIVOT_X,
            pivotFractionY = STICKER_CENTER_PIVOT_Y,
        )
    }

    Box(
        modifier = modifier
            .size(emblemSize)
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Image
            }
            .pointerInput(flowController, effectiveReducedMotion) {
                val velocityTracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()

                    activeSpringJob?.cancel()
                    activeSpinJob?.cancel()
                    isEntering = false
                    activeDragX = offsetX.value
                    activeDragY = offsetY.value
                    activeSpinDeg = if (isSpinning) activeSpinDeg else rotationDeg.value
                    isPressed = true
                    isDirectDragActive = true
                    isSpinning = false
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    onGrab?.invoke(down.uptimeMillis)

                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        pressScale.animateTo(PRESS_LIFT_SCALE, scaleSpringSpec)
                    }
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        elevationProgress.animateTo(1f, scaleSpringSpec)
                    }

                    val homePivotX = size.width * STICKER_CENTER_PIVOT_X
                    val homePivotY = size.height * STICKER_CENTER_PIVOT_Y
                    val grabbedPivotZone = hypot(
                        down.position.x - (homePivotX + activeDragX),
                        down.position.y - (homePivotY + activeDragY),
                    ) < minSpinArmPx

                    var lastDetentAngle = activeSpinDeg
                    var angularVelDegPerSec = 0f
                    var lastSampleMs = down.uptimeMillis

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val changes = event.changes
                            var change = if (changes.isNotEmpty()) changes[0] else null
                            for (i in changes.indices) {
                                val candidate = changes[i]
                                if (candidate.id == down.id) {
                                    change = candidate
                                    break
                                }
                            }
                            if (change == null || !change.pressed) break

                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val delta = change.positionChange()
                            val elapsedMs = change.uptimeMillis - lastSampleMs
                            val dtSec = (elapsedMs.coerceIn(1L, 60L)) / 1000f
                            lastSampleMs = change.uptimeMillis

                            if (delta.x != 0f || delta.y != 0f) {
                                val currentPivotX = homePivotX + activeDragX
                                val currentPivotY = homePivotY + activeDragY
                                // Spin torque from tangential swipe around the sticker's live center
                                val dThetaDeg = if (grabbedPivotZone) {
                                    0f
                                } else {
                                    computeEccentricSpinDeltaDeg(
                                        posX = change.position.x,
                                        posY = change.position.y,
                                        deltaX = delta.x,
                                        deltaY = delta.y,
                                        pivotX = currentPivotX,
                                        pivotY = currentPivotY,
                                        minArmRadiusPx = minSpinArmPx,
                                    )
                                }

                                // Pure center hold drags cleanly; lobe flicks spin around center + drag
                                val spinRatio = (abs(dThetaDeg) / 10f).coerceIn(0f, 1f)
                                val translationDamping = if (grabbedPivotZone) 1f else (1f - spinRatio * 0.55f)
                                activeDragX += delta.x * translationDamping
                                activeDragY += delta.y * translationDamping
                                if (dThetaDeg != 0f) {
                                    activeSpinDeg += dThetaDeg
                                }

                                val instantSpinVel = dThetaDeg / dtSec
                                angularVelDegPerSec = if (elapsedMs > 45L) {
                                    instantSpinVel
                                } else {
                                    angularVelDegPerSec * 0.40f + instantSpinVel * 0.60f
                                }

                                val nextDetent = computeNextDetentAngleIfCrossed(
                                    previousDetentAngle = lastDetentAngle,
                                    currentAngle = activeSpinDeg,
                                )
                                if (nextDetent != lastDetentAngle) {
                                    lastDetentAngle = nextDetent
                                    onTwistDetent?.invoke()
                                }

                                flowController?.addImpulse(
                                    deltaX = delta.x,
                                    deltaY = delta.y,
                                    viewportWidthPx = (size.width * 2.2f).coerceAtLeast(1f),
                                    viewportHeightPx = (size.height * 2.2f).coerceAtLeast(1f),
                                    strength = 0.85f,
                                )
                                onDragStep?.invoke(
                                    delta.x,
                                    delta.y,
                                    activeDragX,
                                    activeDragY,
                                    change.uptimeMillis,
                                )
                            }
                            change.consume()
                        }
                    } finally {
                        isPressed = false
                        val releaseX = activeDragX
                        val releaseY = activeDragY
                        val releaseRot = activeSpinDeg
                        val rawVel = velocityTracker.calculateVelocity()
                        val clampedVel = clampFlingVelocity(rawVel.x, rawVel.y)
                        val clampedSpinVel = clampSpinVelocityDegPerSec(angularVelDegPerSec)

                        onRelease?.invoke(
                            releaseX,
                            releaseY,
                            releaseRot,
                            clampedVel.x,
                            clampedVel.y,
                        )

                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            pressScale.animateTo(1f, scaleSpringSpec)
                        }
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            elevationProgress.animateTo(0f, scaleSpringSpec)
                        }

                        activeSpringJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            offsetX.snapTo(releaseX)
                            offsetY.snapTo(releaseY)
                            isDirectDragActive = false
                            coroutineScope {
                                launch {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        initialVelocity = clampedVel.x,
                                        animationSpec = springSnapSpec,
                                    )
                                }
                                launch {
                                    offsetY.animateTo(
                                        targetValue = 0f,
                                        initialVelocity = clampedVel.y,
                                        animationSpec = springSnapSpec,
                                    )
                                }
                            }
                        }

                        activeSpinJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            if (abs(clampedSpinVel) >= MIN_SPIN_MOMENTUM_DEG_PER_SEC && !effectiveReducedMotion) {
                                isSpinning = true
                                var spinVel = clampedSpinVel
                                var spinDetent = lastDetentAngle
                                var lastFrameNs = 0L
                                while (abs(spinVel) > SETTLE_SPIN_THRESHOLD_DEG_PER_SEC) {
                                    withFrameNanos { frameNs ->
                                        if (lastFrameNs != 0L) {
                                            val dt = ((frameNs - lastFrameNs) / 1_000_000_000f)
                                                .coerceIn(0.001f, 0.05f)
                                            val nextAngle = activeSpinDeg + spinVel * dt
                                            spinVel *= exp((-SPIN_FRICTION_PER_SEC * dt).toDouble()).toFloat()
                                            activeSpinDeg = nextAngle
                                            val updatedDetent = computeNextDetentAngleIfCrossed(
                                                previousDetentAngle = spinDetent,
                                                currentAngle = nextAngle,
                                            )
                                            if (updatedDetent != spinDetent) {
                                                spinDetent = updatedDetent
                                                onTwistDetent?.invoke()
                                            }
                                        }
                                        lastFrameNs = frameNs
                                    }
                                }
                                val settledStart = activeSpinDeg
                                rotationDeg.snapTo(settledStart)
                                isSpinning = false
                                val target = nearestCongruentAngleDeg(settledStart, REST_STICKER_TILT_DEG)
                                rotationDeg.animateTo(
                                    targetValue = target,
                                    initialVelocity = spinVel,
                                    animationSpec = spinSettleSpec,
                                )
                                rotationDeg.snapTo(REST_STICKER_TILT_DEG)
                            } else {
                                rotationDeg.snapTo(releaseRot)
                                val target = nearestCongruentAngleDeg(releaseRot, REST_STICKER_TILT_DEG)
                                rotationDeg.animateTo(
                                    targetValue = target,
                                    animationSpec = spinSettleSpec,
                                )
                                rotationDeg.snapTo(REST_STICKER_TILT_DEG)
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                val idleFloatDp = if (shouldAnimateAmbient) {
                    sin(ambientClockSec * 1.35f) * 2.5f
                } else {
                    0f
                }
                translationX = if (isDirectDragActive) activeDragX else offsetX.value
                translationY = (if (isDirectDragActive) activeDragY else offsetY.value) + idleFloatDp.dp.toPx()
                rotationZ = if (isDirectDragActive || isSpinning) activeSpinDeg else rotationDeg.value
                scaleX = pressScale.value
                scaleY = pressScale.value
                transformOrigin = pivotOrigin
            },
        contentAlignment = Alignment.Center,
    ) {
        OopsCandyStickerMark(
            modifier = Modifier.size(emblemSize),
            elevationProvider = { elevationProgress.value },
            isDarkSurface = isDarkSurface,
        )
    }
}

@ThemePreviews
@Composable
private fun EccentricCandyStickerEmblemPreview() {
    OopsTheme {
        Box(
            modifier = Modifier.size(280.dp),
            contentAlignment = Alignment.Center,
        ) {
            OopsAtmosphericBackdrop(isActive = false)
            EccentricCandyStickerEmblem(
                contentDescriptionText = "Oops sticker",
                isActive = false,
            )
        }
    }
}
