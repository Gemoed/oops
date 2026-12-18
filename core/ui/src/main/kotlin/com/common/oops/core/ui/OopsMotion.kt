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

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import com.common.oops.core.designsystem.theme.LocalOopsStandardMotionScheme
import com.common.oops.core.designsystem.theme.OopsExpressiveMotionScheme

/**
 * Canonical Material 3 [MotionScheme] accessors and shared transition / fling builders for Oops.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object OopsMotion {
    /** Hero/prominent surface motion scheme (expressive spring spatial + crisp effects). */
    val expressive: MotionScheme
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.motionScheme

    /** Utilitarian surface motion scheme (critically damped, zero-bounce spatial + crisp effects). */
    val standard: MotionScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalOopsStandardMotionScheme.current

    /**
     * Canonical forward navigation push transition for Navigation 3 `NavDisplay` screens.
     */
    fun horizontalPushTransitionSpec(
        motionScheme: MotionScheme,
    ): ContentTransform {
        val spatialSpec = motionScheme.defaultSpatialSpec<IntOffset>()
        val effectsSpec = motionScheme.defaultEffectsSpec<Float>()
        val exitEffectsSpec = motionScheme.fastEffectsSpec<Float>()
        return (
            slideInHorizontally(animationSpec = spatialSpec) { it / 4 } +
                fadeIn(animationSpec = effectsSpec)
            ) togetherWith (
            slideOutHorizontally(animationSpec = spatialSpec) { -it / 6 } +
                fadeOut(animationSpec = exitEffectsSpec)
            )
    }

    /**
     * Canonical backward navigation pop / predictive back transition for Navigation 3 `NavDisplay`.
     */
    fun horizontalPopTransitionSpec(
        motionScheme: MotionScheme,
    ): ContentTransform {
        val spatialSpec = motionScheme.defaultSpatialSpec<IntOffset>()
        val effectsSpec = motionScheme.defaultEffectsSpec<Float>()
        val exitEffectsSpec = motionScheme.fastEffectsSpec<Float>()
        return (
            slideInHorizontally(animationSpec = spatialSpec) { -it / 6 } +
                fadeIn(animationSpec = effectsSpec)
            ) togetherWith (
            slideOutHorizontally(animationSpec = spatialSpec) { it / 4 } +
                fadeOut(animationSpec = exitEffectsSpec)
            )
    }

    /**
     * Canonical vertical modal container entrance (e.g. root Settings overlay).
     */
    fun verticalModalEnterTransition(
        motionScheme: MotionScheme,
    ): EnterTransition = fadeIn(
        animationSpec = motionScheme.defaultEffectsSpec(),
    ) + slideInVertically(
        animationSpec = motionScheme.defaultSpatialSpec(),
    ) { fullHeight -> fullHeight / 14 }

    /**
     * Canonical vertical modal container exit (e.g. root Settings overlay).
     */
    fun verticalModalExitTransition(
        motionScheme: MotionScheme,
    ): ExitTransition = fadeOut(
        animationSpec = motionScheme.fastEffectsSpec(),
    ) + slideOutVertically(
        animationSpec = motionScheme.defaultSpatialSpec(),
    ) { fullHeight -> fullHeight / 14 }

    /**
     * Snappy carousel [TargetedFlingBehavior] driven by [motionScheme.defaultSpatialSpec].
     */
    @Composable
    fun pagerFlingBehavior(
        pagerState: PagerState,
        snapPositionalThreshold: Float = 0.30f,
        motionScheme: MotionScheme = expressive,
        pagerSnapDistance: PagerSnapDistance = PagerSnapDistance.atMost(1),
    ): TargetedFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = pagerSnapDistance,
        snapAnimationSpec = motionScheme.defaultSpatialSpec(),
        snapPositionalThreshold = snapPositionalThreshold,
    )

    /**
     * Shared element bounds transform driven by [motionScheme.defaultSpatialSpec].
     */
    @OptIn(ExperimentalSharedTransitionApi::class)
    fun sharedBoundsTransform(
        motionScheme: MotionScheme = OopsExpressiveMotionScheme,
    ): BoundsTransform {
        val spatialSpec = motionScheme.defaultSpatialSpec<Rect>()
        return BoundsTransform { _, _ -> spatialSpec }
    }
}
