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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue

const val FLUID_MAX_BUOYANCY_OFFSET_X_DP = 56f
const val FLUID_MAX_BUOYANCY_OFFSET_Y_DP = 72f
const val FLUID_MAX_BUOYANCY_ROTATION_DEG = 16f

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
