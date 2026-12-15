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

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.hypot

internal const val MAX_FLING_SPEED_PX_PER_SEC = 5500f
internal const val ROTATION_DETENT_STEP_DEG = 15f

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
): Boolean = hypot(offsetX, offsetY) > 18f ||
    abs(rotationDeg) > 10f ||
    hypot(velocityX, velocityY) > 450f
