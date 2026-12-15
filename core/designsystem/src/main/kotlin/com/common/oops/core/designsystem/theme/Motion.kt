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
package com.common.oops.core.designsystem.theme

import android.animation.ValueAnimator
import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

private val MotionEffectsEaseOut = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

/**
 * Tuned Material 3 Expressive [MotionScheme] for Oops hero and prominent spatial surfaces
 * (tab switcher carousel, browser-to-tab bounds morphs, floating/docked sheets, bottom chrome,
 * interactive emblem, and onboarding).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Immutable
object OopsExpressiveMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 620f,
    )

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = 950f,
    )

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.80f,
        stiffness = 320f,
    )

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = tween(
        durationMillis = 165,
        easing = MotionEffectsEaseOut,
    )

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(
        durationMillis = 110,
        easing = MotionEffectsEaseOut,
    )

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = tween(
        durationMillis = 240,
        easing = MotionEffectsEaseOut,
    )
}

/**
 * Crisp, critically damped (zero-bounce) Material 3 [MotionScheme] for utilitarian surfaces
 * (settings pages and search, archive, downloads, dialogs, menus, toggles, and segmented rows).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Immutable
object OopsStandardMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 850f,
    )

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1400f,
    )

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 450f,
    )

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = tween(
        durationMillis = 145,
        easing = MotionEffectsEaseOut,
    )

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(
        durationMillis = 95,
        easing = MotionEffectsEaseOut,
    )

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = tween(
        durationMillis = 210,
        easing = MotionEffectsEaseOut,
    )
}

/**
 * Reduced-motion [MotionScheme] eliminating spatial bounce and compressing settle durations
 * when system animations are disabled or `ANIMATOR_DURATION_SCALE` is `0f`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Immutable
object OopsReducedMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 2400f,
    )

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 3000f,
    )

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1800f,
    )

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = tween(
        durationMillis = 75,
        easing = MotionEffectsEaseOut,
    )

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(
        durationMillis = 50,
        easing = MotionEffectsEaseOut,
    )

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = tween(
        durationMillis = 90,
        easing = MotionEffectsEaseOut,
    )
}

/**
 * Provides the active utilitarian [MotionScheme] (either [OopsStandardMotionScheme] or
 * [OopsReducedMotionScheme] when reduced motion is active).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val LocalOopsStandardMotionScheme = staticCompositionLocalOf<MotionScheme> { OopsStandardMotionScheme }

/**
 * Convenience accessors for Oops theme-level motion defaults.
 */
object OopsThemeDefaults {
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val standardMotionScheme: MotionScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalOopsStandardMotionScheme.current
}

/**
 * Returns `true` when system `ANIMATOR_DURATION_SCALE` is explicitly `0f`.
 */
fun Context.isSystemReducedMotionEnabled(): Boolean = runCatching {
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

/**
 * Returns `true` when platform animators are enabled and not in Compose preview inspection mode.
 */
@Composable
fun rememberSystemAnimationsEnabled(): Boolean {
    val isInspectionMode = LocalInspectionMode.current
    val context = LocalContext.current
    return remember(isInspectionMode, context) {
        if (isInspectionMode) {
            false
        } else {
            val animatorsEnabled = runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
            animatorsEnabled && !context.isSystemReducedMotionEnabled()
        }
    }
}
