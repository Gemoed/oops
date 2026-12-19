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

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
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

/**
 * Attaches `sharedBounds` for [BrowserSharedElementKey.ActiveTabViewport] when both
 * [LocalBrowserSharedTransitionScope] and [LocalBrowserNavAnimatedVisibilityScope] are present.
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.sharedTabViewportBounds(
    tabId: String?,
    cornerRadius: Dp = 0.dp,
    cornerRadiusProvider: (() -> Dp)? = null,
    zIndexInOverlay: Float = 0f,
    boundsTransform: BoundsTransform? = null,
    enter: EnterTransition? = null,
    exit: ExitTransition? = null,
): Modifier {
    val suppressSharedTransition = LocalSuppressBrowserSharedTransition.current
    val sharedTransitionScope = LocalBrowserSharedTransitionScope.current
    val animatedVisibilityScope = LocalBrowserNavAnimatedVisibilityScope.current
    if (suppressSharedTransition || tabId.isNullOrBlank() || sharedTransitionScope == null || animatedVisibilityScope == null) {
        return this
    }
    val motionScheme = OopsMotion.expressive
    val resolvedBoundsTransform = boundsTransform ?: remember(motionScheme) {
        val spatialSpec = motionScheme.fastSpatialSpec<Rect>()
        BoundsTransform { _, _ -> spatialSpec }
    }
    val resolvedEnter = enter ?: fadeIn(motionScheme.fastEffectsSpec())
    val resolvedExit = exit ?: fadeOut(motionScheme.fastEffectsSpec())
    val clipShape = if (cornerRadiusProvider != null) {
        remember(cornerRadiusProvider) {
            DynamicRoundedCornerShape(cornerRadiusProvider)
        }
    } else {
        RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))
    }
    return with(sharedTransitionScope) {
        this@sharedTabViewportBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(
                key = BrowserSharedElementKey.ActiveTabViewport(tabId = tabId),
            ),
            animatedVisibilityScope = animatedVisibilityScope,
            enter = resolvedEnter,
            exit = resolvedExit,
            boundsTransform = resolvedBoundsTransform,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
            ),
            zIndexInOverlay = zIndexInOverlay,
            clipInOverlayDuringTransition = OverlayClip(clipShape),
        )
    }
}

private class DynamicRoundedCornerShape(
    private val cornerRadiusProvider: () -> Dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val radiusPx = with(density) {
            cornerRadiusProvider().coerceAtLeast(0.dp).toPx()
        }
        return Outline.Rounded(
            RoundRect(
                rect = size.toRect(),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
            ),
        )
    }
}
