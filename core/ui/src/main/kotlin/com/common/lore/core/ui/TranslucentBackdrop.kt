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

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared root backdrop capture handle recorded from the main navigation content so floating
 * translucent chrome and sheets can sample and blur the live content directly behind them.
 */
@Stable
class TranslucentBackdropState internal constructor(
    val layer: GraphicsLayer,
) {
    var coordinates: LayoutCoordinates? by mutableStateOf(null)
        internal set
}

private class PlacedCoordinatesHolder {
    var coords: LayoutCoordinates? = null
}

/**
 * CompositionLocal supplying the root [TranslucentBackdropState] on API 31+ when live backdrop
 * blur is available. Null in previews, tests, or on Android < 12.
 */
val LocalTranslucentBackdrop = staticCompositionLocalOf<TranslucentBackdropState?> { null }

/**
 * Creates and remembers a [TranslucentBackdropState] on API 31+ outside inspection mode.
 */
@Composable
fun rememberTranslucentBackdropState(): TranslucentBackdropState? {
    val isInspectionMode = LocalInspectionMode.current
    if (isInspectionMode || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return null
    }
    val layer = rememberGraphicsLayer()
    return remember(layer) { TranslucentBackdropState(layer = layer) }
}

/**
 * Records the decorated content into [state] when [enabled] is true so floating sibling overlays
 * can sample and blur it without causing draw recursion.
 */
fun Modifier.captureTranslucentBackdrop(
    state: TranslucentBackdropState?,
    enabled: Boolean = true,
): Modifier {
    if (state == null || !enabled) return this
    return this
        .onGloballyPositioned { state.coordinates = it }
        .drawWithContent {
            state.layer.record {
                this@drawWithContent.drawContent()
            }
            drawLayer(state.layer)
        }
}

/**
 * Draws the live captured [state] behind this surface with a GPU [RenderEffect] blur at
 * [blurRadius], tracking placement coordinates in Phase 3 with zero per-frame recompositions.
 */
@Composable
fun TranslucentBackdropBlur(
    state: TranslucentBackdropState?,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 24.dp,
    alphaProvider: () -> Float = { 1f },
) {
    val isInspectionMode = LocalInspectionMode.current
    if (isInspectionMode || state == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return
    }
    val density = LocalDensity.current
    val blurRadiusPx = remember(density, blurRadius) {
        with(density) { blurRadius.toPx() }.coerceAtLeast(1f)
    }
    val blurEffect = remember(blurRadiusPx) {
        RenderEffect
            .createBlurEffect(
                blurRadiusPx,
                blurRadiusPx,
                Shader.TileMode.CLAMP,
            )
            .asComposeRenderEffect()
    }
    val coordsHolder = remember { PlacedCoordinatesHolder() }

    Box(
        modifier = modifier
            .onPlaced { coordsHolder.coords = it }
            .graphicsLayer {
                renderEffect = blurEffect
                alpha = alphaProvider().coerceIn(0f, 1f)
            }
            .drawBehind {
                val layerSize = state.layer.size
                if (layerSize.width <= 0 || layerSize.height <= 0) return@drawBehind
                val child = coordsHolder.coords
                val root = state.coordinates
                val offset = if (child != null && root != null && child.isAttached && root.isAttached) {
                    root.localPositionOf(child, Offset.Zero)
                } else {
                    Offset.Zero
                }
                translate(left = -offset.x, top = -offset.y) {
                    drawLayer(state.layer)
                }
            },
    )
}
