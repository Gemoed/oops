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
package com.common.lore.feature.browser.impl.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.component.LoreForegroundEmblem
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

internal const val EMBLEM_REST_SCALE = 1.0f
internal const val EMBLEM_PRESS_SCALE = 1.40f
internal const val EMBLEM_REDUCED_MOTION_PRESS_SCALE = 1.12f
internal const val MAX_FLING_SPEED_PX_PER_SEC = 5500f
internal const val ROTATION_DETENT_STEP_DEG = 18f

/**
 * Transient physics state for [InteractiveLoreEmblem] tracking translation, scale, continuous
 * multi-touch rotation, and angular haptic detent progress.
 */
@Stable
internal class InteractiveLoreEmblemState(
    initialEntryOffsetPx: Float = 0f,
) {
    val offsetX = Animatable(0f)
    val offsetY = Animatable(initialEntryOffsetPx)
    val scale = Animatable(EMBLEM_REST_SCALE)
    val rotationDeg = Animatable(0f)
    var lastDetentAngle by mutableFloatStateOf(0f)
    var activeReturnJob: Job? = null
    var activeScaleJob: Job? = null

    fun cancelActiveAnimations() {
        activeReturnJob?.cancel()
        activeReturnJob = null
        activeScaleJob?.cancel()
        activeScaleJob = null
    }
}

@Composable
internal fun rememberInteractiveLoreEmblemState(
    initialEntryOffsetPx: Float = 0f,
): InteractiveLoreEmblemState = remember {
    InteractiveLoreEmblemState(initialEntryOffsetPx = initialEntryOffsetPx)
}

/**
 * Interactive Physics-driven Lore foreground emblem:
 * - Single-finger tap / press-and-hold smoothly enlarges to `1.40x` and springs back on release.
 * - Single-finger drag moves 1:1 freely across the viewport (unbounded) with `VelocityTracker`
 *   momentum handoff into an underdamped center-return spring (`dampingRatio = 0.58f`).
 * - Two-finger twist rotates continuously (`360°+`) in place or simultaneously while dragging,
 *   emitting gentle haptic detent ticks every `18°` and springing upright (`0°`) on release.
 * - Re-grabbing mid-spring interrupts active springs seamlessly from the current visual state.
 */
@Composable
internal fun InteractiveLoreEmblem(
    emblemSize: Dp,
    animateLogoEntry: Boolean,
    entryOffsetPx: Float,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
    state: InteractiveLoreEmblemState = rememberInteractiveLoreEmblemState(),
    onEmblemEntryConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isInspectionMode = LocalInspectionMode.current
    val reducedMotion = remember(context, isInspectionMode) {
        if (isInspectionMode) false else context.isReducedMotionEnabled()
    }
    val scope = rememberCoroutineScope()

    val emblemSizePx = with(density) { emblemSize.toPx() }
    val minTouchRadiusPx = with(density) { 56.dp.toPx() }

    LaunchedEffect(animateLogoEntry, entryOffsetPx, reducedMotion) {
        if (animateLogoEntry) {
            state.cancelActiveAnimations()
            state.offsetX.snapTo(0f)
            state.scale.snapTo(EMBLEM_REST_SCALE)
            state.rotationDeg.snapTo(0f)
            state.lastDetentAngle = 0f
            state.offsetY.snapTo(if (reducedMotion) entryOffsetPx * 0.25f else entryOffsetPx)
            onEmblemEntryConsumed()
            state.activeReturnJob = scope.launch {
                state.offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = if (reducedMotion) {
                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)
                    } else {
                        spring(dampingRatio = 0.72f, stiffness = 360f)
                    },
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(state, emblemSizePx, minTouchRadiusPx, reducedMotion) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val currentCenter = Offset(
                        x = (size.width / 2f) + state.offsetX.value,
                        y = (size.height / 2f) + state.offsetY.value,
                    )
                    val hitRadius = (emblemSizePx * state.scale.value * 0.58f)
                        .coerceAtLeast(minTouchRadiusPx)
                    if (hypot(down.position.x - currentCenter.x, down.position.y - currentCenter.y) > hitRadius) {
                        return@awaitEachGesture
                    }

                    down.consume()
                    state.cancelActiveAnimations()

                    var trackedX = state.offsetX.value
                    var trackedY = state.offsetY.value
                    var trackedRotation = state.rotationDeg.value
                    state.lastDetentAngle = trackedRotation

                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        state.offsetX.stop()
                        state.offsetY.stop()
                        state.scale.stop()
                        state.rotationDeg.stop()
                    }

                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    val targetPressScale = if (reducedMotion) {
                        EMBLEM_REDUCED_MOTION_PRESS_SCALE
                    } else {
                        EMBLEM_PRESS_SCALE
                    }
                    state.activeScaleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        state.scale.animateTo(
                            targetValue = targetPressScale,
                            animationSpec = spring(
                                dampingRatio = if (reducedMotion) Spring.DampingRatioNoBouncy else 0.82f,
                                stiffness = 650f,
                            ),
                        )
                    }

                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, Offset(trackedX, trackedY))

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedChanges = event.changes.filter { it.pressed }
                        if (pressedChanges.isEmpty()) {
                            break
                        }

                        val pan = event.calculatePan()
                        val rotationDelta = if (pressedChanges.size >= 2) {
                            event.calculateRotation()
                        } else {
                            0f
                        }

                        if (pan != Offset.Zero || rotationDelta != 0f) {
                            trackedX += pan.x
                            trackedY += pan.y
                            trackedRotation += rotationDelta

                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                state.offsetX.snapTo(trackedX)
                                state.offsetY.snapTo(trackedY)
                                if (rotationDelta != 0f) {
                                    state.rotationDeg.snapTo(trackedRotation)
                                }
                            }
                        }

                        if (rotationDelta != 0f) {
                            val (ticksCrossed, updatedDetentAngle) = computeDetentTicksCrossed(
                                previousDetentAngle = state.lastDetentAngle,
                                currentAngle = trackedRotation,
                            )
                            if (ticksCrossed > 0) {
                                state.lastDetentAngle = updatedDetentAngle
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }

                        val latestUptime = pressedChanges.maxOf { it.uptimeMillis }
                        velocityTracker.addPosition(latestUptime, Offset(trackedX, trackedY))
                        pressedChanges.forEach { it.consume() }
                    }

                    state.activeScaleJob?.cancel()
                    state.activeScaleJob = null

                    val rawVelocity = velocityTracker.calculateVelocity()
                    val releaseVelocity = if (reducedMotion) {
                        Offset.Zero
                    } else {
                        clampFlingVelocity(rawVelocity.x, rawVelocity.y)
                    }

                    if (shouldTriggerReleaseHaptic(
                            offsetX = trackedX,
                            offsetY = trackedY,
                            rotationDeg = trackedRotation,
                            velocityX = releaseVelocity.x,
                            velocityY = releaseVelocity.y,
                        )
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }

                    val positionSpring = if (reducedMotion) {
                        spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)
                    } else {
                        spring(dampingRatio = 0.58f, stiffness = 260f)
                    }
                    val scaleSpring = if (reducedMotion) {
                        spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)
                    } else {
                        spring(dampingRatio = 0.72f, stiffness = 520f)
                    }
                    val rotationSpring = if (reducedMotion) {
                        spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)
                    } else {
                        spring(dampingRatio = 0.65f, stiffness = 340f)
                    }

                    state.activeReturnJob = scope.launch {
                        launch {
                            state.offsetX.animateTo(
                                targetValue = 0f,
                                initialVelocity = releaseVelocity.x,
                                animationSpec = positionSpring,
                            )
                        }
                        launch {
                            state.offsetY.animateTo(
                                targetValue = 0f,
                                initialVelocity = releaseVelocity.y,
                                animationSpec = positionSpring,
                            )
                        }
                        launch {
                            state.scale.animateTo(
                                targetValue = EMBLEM_REST_SCALE,
                                animationSpec = scaleSpring,
                            )
                        }
                        launch {
                            state.rotationDeg.animateTo(
                                targetValue = 0f,
                                animationSpec = rotationSpring,
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        LoreForegroundEmblem(
            modifier = Modifier
                .size(emblemSize)
                .graphicsLayer {
                    translationX = state.offsetX.value
                    translationY = state.offsetY.value
                    scaleX = state.scale.value
                    scaleY = state.scale.value
                    rotationZ = state.rotationDeg.value
                }
                .semantics {
                    contentDescription = contentDescriptionText
                },
        )
    }
}

/**
 * Proportionally clamps a 2D fling velocity vector so its speed never exceeds [maxSpeedPxPerSec]
 * while preserving the exact release trajectory direction.
 */
internal fun clampFlingVelocity(
    velocityX: Float,
    velocityY: Float,
    maxSpeedPxPerSec: Float = MAX_FLING_SPEED_PX_PER_SEC,
): Offset {
    if (!velocityX.isFinite() || !velocityY.isFinite() || maxSpeedPxPerSec <= 0f) {
        return Offset.Zero
    }
    val speed = hypot(velocityX, velocityY)
    if (speed <= maxSpeedPxPerSec || speed == 0f) {
        return Offset(velocityX, velocityY)
    }
    val factor = maxSpeedPxPerSec / speed
    return Offset(velocityX * factor, velocityY * factor)
}

/**
 * Computes how many [detentStepDeg] angular increments were crossed from [previousDetentAngle]
 * to [currentAngle] and returns `(ticksCrossed, updatedDetentAngle)`.
 */
internal fun computeDetentTicksCrossed(
    previousDetentAngle: Float,
    currentAngle: Float,
    detentStepDeg: Float = ROTATION_DETENT_STEP_DEG,
): Pair<Int, Float> {
    if (!previousDetentAngle.isFinite() || !currentAngle.isFinite() || detentStepDeg <= 0f) {
        return 0 to previousDetentAngle
    }
    val signedSteps = ((currentAngle - previousDetentAngle) / detentStepDeg).toInt()
    if (signedSteps == 0) {
        return 0 to previousDetentAngle
    }
    return abs(signedSteps) to (previousDetentAngle + signedSteps * detentStepDeg)
}

internal fun shouldTriggerReleaseHaptic(
    offsetX: Float,
    offsetY: Float,
    rotationDeg: Float,
    velocityX: Float,
    velocityY: Float,
): Boolean = hypot(offsetX, offsetY) > 24f ||
    abs(rotationDeg) > 12f ||
    hypot(velocityX, velocityY) > 600f

private fun Context.isReducedMotionEnabled(): Boolean = runCatching {
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

@ThemePreviews
@Composable
private fun InteractiveLoreEmblemPreview() {
    LoreTheme {
        Box(modifier = Modifier.size(width = 240.dp, height = 360.dp)) {
            LoreAtmosphericBackdrop(modifier = Modifier.fillMaxSize())
            InteractiveLoreEmblem(
                emblemSize = 148.dp,
                animateLogoEntry = false,
                entryOffsetPx = 0f,
                contentDescriptionText = "Lore logo",
            )
        }
    }
}
