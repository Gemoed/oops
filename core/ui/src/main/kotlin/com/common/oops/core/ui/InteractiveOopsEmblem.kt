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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.component.OopsAtmosphericBackdrop
import com.common.oops.core.designsystem.component.OopsForegroundEmblem
import com.common.oops.core.designsystem.component.fluid.FluidBackdropController
import com.common.oops.core.designsystem.component.fluid.LocalFluidBackdropController
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

internal const val EMBLEM_REST_SCALE = 1.0f
internal const val EMBLEM_PRESS_SCALE = 1.40f
internal const val EMBLEM_REDUCED_MOTION_PRESS_SCALE = 1.12f

/**
 * Transient physics state for [InteractiveOopsEmblem] tracking translation, scale, continuous
 * multi-touch rotation, and angular haptic detent progress.
 */
@Stable
class InteractiveOopsEmblemState(
    initialEntryOffsetPx: Float = 0f,
) {
    val offsetX = Animatable(0f)
    val offsetY = Animatable(initialEntryOffsetPx)
    val scale = Animatable(EMBLEM_REST_SCALE)
    val rotationDeg = Animatable(0f)
    var lastDetentAngle by mutableFloatStateOf(0f)
    internal var activeReturnJob: Job? = null
    internal var activeScaleJob: Job? = null

    internal fun cancelActiveAnimations() {
        activeReturnJob?.cancel()
        activeReturnJob = null
        activeScaleJob?.cancel()
        activeScaleJob = null
    }
}

internal fun resolveEmblemEntryOffsetPx(
    entryOffsetPx: Float,
    reducedMotion: Boolean,
): Float = if (reducedMotion) entryOffsetPx * 0.25f else entryOffsetPx

@Composable
fun rememberInteractiveOopsEmblemState(
    initialEntryOffsetPx: Float = 0f,
): InteractiveOopsEmblemState = remember {
    InteractiveOopsEmblemState(initialEntryOffsetPx = initialEntryOffsetPx)
}

/**
 * Interactive physics-driven Oops foreground emblem:
 * - Single-finger tap / press-and-hold smoothly enlarges to `1.40x` and springs back on release.
 * - Single-finger drag moves 1:1 freely across the viewport (unbounded) with `VelocityTracker`
 *   momentum handoff into an underdamped center-return spring (`dampingRatio = 0.58f`).
 * - Two-finger twist rotates continuously (`360°+`) in place or simultaneously while dragging,
 *   emitting gentle haptic detent ticks every `18°` and springing upright (`0°`) on release.
 * - Re-grabbing mid-spring interrupts active springs seamlessly from the current visual state.
 */
@Composable
fun InteractiveOopsEmblem(
    emblemSize: Dp,
    animateLogoEntry: Boolean,
    entryOffsetPx: Float,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
    state: InteractiveOopsEmblemState? = null,
    fluidController: FluidBackdropController? = LocalFluidBackdropController.current,
    onEmblemEntryConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isInspectionMode = LocalInspectionMode.current
    val systemReducedMotion = remember(context, isInspectionMode) {
        if (isInspectionMode) false else context.isReducedMotionEnabled()
    }
    val reducedMotion = systemReducedMotion || (fluidController?.isReducedMotion == true)
    val emblemHaptics = rememberOopsEmblemHaptics(reducedMotion = reducedMotion)
    val effectiveEntryOffsetPx = resolveEmblemEntryOffsetPx(
        entryOffsetPx = entryOffsetPx,
        reducedMotion = reducedMotion,
    )
    val resolvedState = state ?: rememberInteractiveOopsEmblemState(
        initialEntryOffsetPx = if (animateLogoEntry) effectiveEntryOffsetPx else 0f,
    )
    val effectHolder = rememberEmblemFluidEffectHolder(
        fluidController = fluidController,
        reducedMotion = reducedMotion,
    )
    val scope = rememberCoroutineScope()
    var viewportWidthPx by remember { mutableFloatStateOf(0f) }
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }

    val emblemSizePx = with(density) { emblemSize.toPx() }
    val minTouchRadiusPx = with(density) { 56.dp.toPx() }

    LaunchedEffect(animateLogoEntry, effectiveEntryOffsetPx, reducedMotion, fluidController) {
        if (animateLogoEntry) {
            resolvedState.cancelActiveAnimations()
            resolvedState.offsetX.snapTo(0f)
            resolvedState.scale.snapTo(EMBLEM_REST_SCALE)
            resolvedState.rotationDeg.snapTo(0f)
            resolvedState.lastDetentAngle = 0f
            resolvedState.offsetY.snapTo(effectiveEntryOffsetPx)
            onEmblemEntryConsumed()
            var prevEntryY = effectiveEntryOffsetPx
            resolvedState.activeReturnJob = scope.launch {
                resolvedState.offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = if (reducedMotion) {
                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)
                    } else {
                        spring(dampingRatio = 0.72f, stiffness = 360f)
                    },
                ) {
                    val dy = value - prevEntryY
                    prevEntryY = value
                    emitEmblemMotionImpulse(
                        fluidController = fluidController,
                        offsetX = 0f,
                        offsetY = value,
                        deltaX = 0f,
                        deltaY = dy,
                        viewportWidthPx = viewportWidthPx,
                        viewportHeightPx = viewportHeightPx,
                        powerScale = 0.85f,
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { layoutSize ->
                viewportWidthPx = layoutSize.width.toFloat()
                viewportHeightPx = layoutSize.height.toFloat()
            }
            .pointerInput(resolvedState, emblemSizePx, minTouchRadiusPx, reducedMotion, fluidController, emblemHaptics) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val buoyancySample = resolveEmblemBuoyancySample(
                        buoyancyState = fluidController?.buoyancyState,
                        reducedMotion = reducedMotion,
                    )
                    val buoyancyXPx = buoyancySample.offsetXDp.dp.toPx()
                    val buoyancyYPx = buoyancySample.offsetYDp.dp.toPx()
                    val currentCenter = Offset(
                        x = (size.width / 2f) + resolvedState.offsetX.value + buoyancyXPx,
                        y = (size.height / 2f) + resolvedState.offsetY.value + buoyancyYPx,
                    )
                    val hitRadius = (emblemSizePx * resolvedState.scale.value * 0.58f)
                        .coerceAtLeast(minTouchRadiusPx)
                    if (hypot(down.position.x - currentCenter.x, down.position.y - currentCenter.y) > hitRadius) {
                        return@awaitEachGesture
                    }

                    down.consume()
                    resolvedState.cancelActiveAnimations()

                    var trackedX = resolvedState.offsetX.value + buoyancyXPx
                    var trackedY = resolvedState.offsetY.value + buoyancyYPx
                    var trackedRotation = resolvedState.rotationDeg.value + buoyancySample.rotationDeg
                    resolvedState.lastDetentAngle = trackedRotation
                    fluidController?.consumeBuoyancyIntoGrab()

                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        resolvedState.offsetX.snapTo(trackedX)
                        resolvedState.offsetY.snapTo(trackedY)
                        resolvedState.scale.stop()
                        resolvedState.rotationDeg.snapTo(trackedRotation)
                    }

                    emblemHaptics.onEmblemGrab(down.uptimeMillis)

                    val targetPressScale = if (reducedMotion) {
                        EMBLEM_REDUCED_MOTION_PRESS_SCALE
                    } else {
                        EMBLEM_PRESS_SCALE
                    }
                    resolvedState.activeScaleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        resolvedState.scale.animateTo(
                            targetValue = targetPressScale,
                            animationSpec = spring(
                                dampingRatio = if (reducedMotion) Spring.DampingRatioNoBouncy else 0.82f,
                                stiffness = 650f,
                            ),
                        )
                    }

                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, Offset(trackedX, trackedY))

                    try {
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

                            val latestUptime = pressedChanges.maxOf { it.uptimeMillis }
                            if (pan != Offset.Zero || rotationDelta != 0f) {
                                trackedX += pan.x
                                trackedY += pan.y
                                trackedRotation += rotationDelta

                                if (pan != Offset.Zero) {
                                    emitEmblemMotionImpulse(
                                        fluidController = fluidController,
                                        offsetX = trackedX,
                                        offsetY = trackedY,
                                        deltaX = pan.x,
                                        deltaY = pan.y,
                                        viewportWidthPx = size.width.toFloat(),
                                        viewportHeightPx = size.height.toFloat(),
                                        powerScale = 1.05f,
                                    )
                                    emblemHaptics.onEmblemDragStep(
                                        deltaXPx = pan.x,
                                        deltaYPx = pan.y,
                                        offsetXPx = trackedX,
                                        offsetYPx = trackedY,
                                        density = density.density,
                                        nowMs = latestUptime,
                                    )
                                }
                                if (rotationDelta != 0f) {
                                    emitEmblemTwistImpulse(
                                        fluidController = fluidController,
                                        offsetX = trackedX,
                                        offsetY = trackedY,
                                        rotationDeltaDeg = rotationDelta,
                                        emblemSizePx = emblemSizePx,
                                        scale = resolvedState.scale.value,
                                        viewportWidthPx = size.width.toFloat(),
                                        viewportHeightPx = size.height.toFloat(),
                                    )
                                }

                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    resolvedState.offsetX.snapTo(trackedX)
                                    resolvedState.offsetY.snapTo(trackedY)
                                    if (rotationDelta != 0f) {
                                        resolvedState.rotationDeg.snapTo(trackedRotation)
                                    }
                                }
                            }

                            if (rotationDelta != 0f) {
                                val (ticksCrossed, updatedDetentAngle) = computeDetentTicksCrossed(
                                    previousDetentAngle = resolvedState.lastDetentAngle,
                                    currentAngle = trackedRotation,
                                )
                                if (ticksCrossed > 0) {
                                    resolvedState.lastDetentAngle = updatedDetentAngle
                                    emblemHaptics.onEmblemTwistDetent()
                                }
                            }

                            velocityTracker.addPosition(latestUptime, Offset(trackedX, trackedY))
                            pressedChanges.forEach { it.consume() }
                        }
                    } finally {
                        fluidController?.setEmblemGrabbed(false)
                    }

                    resolvedState.activeScaleJob?.cancel()
                    resolvedState.activeScaleJob = null

                    val rawVelocity = velocityTracker.calculateVelocity()
                    val releaseVelocity = if (reducedMotion) {
                        Offset.Zero
                    } else {
                        clampFlingVelocity(rawVelocity.x, rawVelocity.y)
                    }

                    emblemHaptics.onEmblemRelease(
                        offsetXPx = trackedX,
                        offsetYPx = trackedY,
                        rotationDeg = trackedRotation,
                        velocityXPx = releaseVelocity.x,
                        velocityYPx = releaseVelocity.y,
                        density = density.density,
                    )

                    val positionSpring = if (reducedMotion) {
                        spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)
                    } else {
                        spring(dampingRatio = 0.84f, stiffness = 95f)
                    }
                    val scaleSpring = if (reducedMotion) {
                        spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)
                    } else {
                        spring(dampingRatio = 0.72f, stiffness = 520f)
                    }
                    val rotationSpring = if (reducedMotion) {
                        spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)
                    } else {
                        spring(dampingRatio = 0.80f, stiffness = 130f)
                    }

                    var prevReturnX = trackedX
                    var prevReturnY = trackedY
                    resolvedState.activeReturnJob = scope.launch {
                        launch {
                            resolvedState.offsetX.animateTo(
                                targetValue = 0f,
                                initialVelocity = releaseVelocity.x,
                                animationSpec = positionSpring,
                            ) {
                                val dx = value - prevReturnX
                                prevReturnX = value
                                emitEmblemMotionImpulse(
                                    fluidController = fluidController,
                                    offsetX = value,
                                    offsetY = resolvedState.offsetY.value,
                                    deltaX = dx,
                                    deltaY = 0f,
                                    viewportWidthPx = size.width.toFloat(),
                                    viewportHeightPx = size.height.toFloat(),
                                    powerScale = 0.95f,
                                )
                            }
                        }
                        launch {
                            resolvedState.offsetY.animateTo(
                                targetValue = 0f,
                                initialVelocity = releaseVelocity.y,
                                animationSpec = positionSpring,
                            ) {
                                val dy = value - prevReturnY
                                prevReturnY = value
                                emitEmblemMotionImpulse(
                                    fluidController = fluidController,
                                    offsetX = resolvedState.offsetX.value,
                                    offsetY = value,
                                    deltaX = 0f,
                                    deltaY = dy,
                                    viewportWidthPx = size.width.toFloat(),
                                    viewportHeightPx = size.height.toFloat(),
                                    powerScale = 0.95f,
                                )
                            }
                        }
                        launch {
                            resolvedState.scale.animateTo(
                                targetValue = EMBLEM_REST_SCALE,
                                animationSpec = scaleSpring,
                            )
                        }
                        launch {
                            resolvedState.rotationDeg.animateTo(
                                targetValue = 0f,
                                animationSpec = rotationSpring,
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        OopsForegroundEmblem(
            modifier = Modifier
                .size(emblemSize)
                .graphicsLayer {
                    effectHolder.applyToGraphicsLayer(
                        scope = this,
                        baseTranslationX = resolvedState.offsetX.value,
                        baseTranslationY = resolvedState.offsetY.value,
                        baseRotationZ = resolvedState.rotationDeg.value,
                        buoyancyState = fluidController?.buoyancyState,
                        reducedMotion = reducedMotion,
                    )
                    scaleX = resolvedState.scale.value
                    scaleY = resolvedState.scale.value
                }
                .semantics {
                    contentDescription = contentDescriptionText
                },
        )
    }
}

@ThemePreviews
@Composable
private fun InteractiveOopsEmblemPreview() {
    OopsTheme {
        Box(modifier = Modifier.size(width = 240.dp, height = 360.dp)) {
            OopsAtmosphericBackdrop(modifier = Modifier.fillMaxSize())
            InteractiveOopsEmblem(
                emblemSize = 180.dp,
                animateLogoEntry = false,
                entryOffsetPx = 0f,
                contentDescriptionText = "Oops logo",
            )
        }
    }
}
