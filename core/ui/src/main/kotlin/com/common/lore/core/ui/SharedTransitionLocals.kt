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
package com.common.lore.core.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared transition scope provided at the app root around Navigation 3's `NavDisplay`.
 * Null inside isolated `@Preview`s or tests, where shared-bounds modifiers safely degrade to no-ops.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalBrowserSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * Navigation 3 `AnimatedVisibilityScope` bridged from `LocalNavAnimatedContentScope` inside feature
 * entries, safely defaulting to `null` inside previews and tests.
 */
val LocalBrowserNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Temporarily suppresses `sharedTabViewportBounds` transitions (for example while an upward
 * search-commit sheet exit + reveal veil is active) so tab cards never expand on top of sheets.
 */
val LocalSuppressBrowserSharedTransition = compositionLocalOf { false }

/**
 * Typed shared-element keys linking `BrowserScreen` and `TabsSheetScreen`.
 */
@Immutable
sealed interface BrowserSharedElementKey {
    @Immutable
    data class ActiveTabViewport(val tabId: String) : BrowserSharedElementKey
}

/** Smooth continuous standard ease-out curve for browser <-> tab switcher transitions. */
val BrowserStandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

/** Decelerate exit curve for collapsing bottom bar elements smoothly off-screen. */
val BrowserExitEasing = CubicBezierEasing(0.3f, 0.0f, 0.2f, 1.0f)

/** Accelerate curve for flinging dismissed tab cards cleanly off the top edge. */
val BrowserAccelerateEasing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

/** Standard ease-out curve for spatial browser <-> tab switcher bounds transitions. */
val BrowserSpatialEaseOut = BrowserStandardEasing

/** Smooth decelerate alias used by quick interactive surface movements. */
val BrowserSnappyEaseOut = BrowserStandardEasing

const val BROWSER_SPATIAL_TRANSITION_DURATION_MS: Int = 155

@OptIn(ExperimentalSharedTransitionApi::class)
val BrowserSpatialBoundsTransform = BoundsTransform { _, _ ->
    spring(
        dampingRatio = 0.95f,
        stiffness = 1100f,
    )
}

/**
 * Attaches `sharedBounds` for [BrowserSharedElementKey.ActiveTabViewport] when both
 * [LocalBrowserSharedTransitionScope] and [LocalBrowserNavAnimatedVisibilityScope] are present.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTabViewportBounds(
    tabId: String?,
    cornerRadius: Dp = 0.dp,
    zIndexInOverlay: Float = 0f,
    boundsTransform: BoundsTransform = BrowserSpatialBoundsTransform,
    enter: EnterTransition = fadeIn(tween(durationMillis = 110, easing = BrowserStandardEasing)),
    exit: ExitTransition = fadeOut(
        tween(durationMillis = 110, delayMillis = 25, easing = BrowserStandardEasing),
    ),
): Modifier {
    val suppressSharedTransition = LocalSuppressBrowserSharedTransition.current
    val sharedTransitionScope = LocalBrowserSharedTransitionScope.current
    val animatedVisibilityScope = LocalBrowserNavAnimatedVisibilityScope.current
    if (suppressSharedTransition || tabId.isNullOrBlank() || sharedTransitionScope == null || animatedVisibilityScope == null) {
        return this
    }
    return with(sharedTransitionScope) {
        this@sharedTabViewportBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(
                key = BrowserSharedElementKey.ActiveTabViewport(tabId = tabId),
            ),
            animatedVisibilityScope = animatedVisibilityScope,
            enter = enter,
            exit = exit,
            boundsTransform = boundsTransform,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
            ),
            zIndexInOverlay = zIndexInOverlay,
            clipInOverlayDuringTransition = OverlayClip(
                RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)),
            ),
        )
    }
}
