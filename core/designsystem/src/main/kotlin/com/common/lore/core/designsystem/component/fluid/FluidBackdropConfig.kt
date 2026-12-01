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

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Immutable physics configuration representing the Solace UI `"honey"` fluid character and
 * `"idle"` ambient current mode adapted for Lore's atmospheric backdrop.
 */
@Immutable
data class FluidBackdropConfig(
    val cursorSize: Float = 0.038f,
    val cursorPower: Float = 0.20f,
    val distortion: Float = 0.34f,
    val softness: Float = 0.12f,
    val gloss: Float = 0.18f,
    val swirl: Float = 0.22f,
    val dissipationVel: Float = 0.948f,
    val dissipationDist: Float = 0.970f,
    val idleSpeed: Float = 0.42f,
    val idlePowerScale: Float = 0.45f,
) {
    init {
        require(cursorSize > 0f) { "cursorSize must be > 0f, was $cursorSize" }
        require(cursorPower >= 0f) { "cursorPower must be >= 0f, was $cursorPower" }
        require(distortion in 0f..1f) { "distortion must be in 0f..1f, was $distortion" }
        require(softness > 0f) { "softness must be > 0f, was $softness" }
        require(gloss in 0f..1f) { "gloss must be in 0f..1f, was $gloss" }
        require(swirl >= 0f) { "swirl must be >= 0f, was $swirl" }
        require(dissipationVel in 0f..1f) { "dissipationVel must be in 0f..1f, was $dissipationVel" }
        require(dissipationDist in 0f..1f) { "dissipationDist must be in 0f..1f, was $dissipationDist" }
        require(idleSpeed >= 0f) { "idleSpeed must be >= 0f, was $idleSpeed" }
        require(idlePowerScale >= 0f) { "idlePowerScale must be >= 0f, was $idlePowerScale" }
    }

    companion object {
        /**
         * Default Solace UI `"honey"` preset: thick viscous liquid with wide gentle waves,
         * understated specular sheen, and smooth settling back into gentle ambient drift.
         */
        val Honey = FluidBackdropConfig()
    }
}

/**
 * Canonical Lore atmospheric palette shared across both the static Canvas fallback and the
 * OpenGL ES 3.0 fluid `DISPLAY` shader to guarantee 1:1 color fidelity.
 */
internal object LoreAtmosphericPalette {
    val DeepMidnightIndigo = Color(0xFF1A133A)
    val LowerMidIndigo = Color(0xFF211B42)
    val UpperLeftIndigoAnchor = Color(0xFF161036)
    val MidTwilightViolet = Color(0xFF2B264E)
    val UpperSlateIndigo = Color(0xFF303857)
    val LowerSlateBlue = Color(0xFF3A4665)
    val UpperRightWarmBurgundy = Color(0xFF5E2F3B)
    val UpperRightPlumCore = Color(0xFF520C36)
    val FrostedVeilTint = Color(0xFFEDEAF8)
    val PrivateModeTint = Color(0xFF280D36)
    const val PRIVATE_TINT_ALPHA = 0.24f
}
