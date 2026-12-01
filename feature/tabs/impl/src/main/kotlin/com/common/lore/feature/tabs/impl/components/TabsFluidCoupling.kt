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
package com.common.lore.feature.tabs.impl.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import com.common.lore.core.designsystem.component.fluid.FluidBackdropController

internal const val TAB_SWIPE_RADIUS_SCALE = 1.6f
internal const val TAB_GATHER_RADIUS_SCALE = 1.9f
internal const val TAB_PAGER_RADIUS_SCALE = 1.5f
internal const val TAB_PAGER_POWER_SCALE = 0.45f
internal const val TAB_SWIPE_DRAG_POWER_SCALE = 0.90f
internal const val TAB_SWIPE_DISMISS_POWER_SCALE = 1.15f
internal const val TAB_GATHER_POWER_SCALE = 0.95f
internal const val TAB_CLEAR_ALL_POWER_SCALE = 1.25f

/**
 * Translates Tab Switcher gestures (single-card swipe/fling/cancel, gather & clear-all sweeps,
 * and horizontal pager scrolling) into zero-allocation [FluidBackdropController.emitImpulse] calls.
 */
@Stable
internal class TabsFluidCouplingState {
    var viewportWidthPx: Float = 0f
    var viewportHeightPx: Float = 0f

    private var lastGatherOffsetY: Float = 0f
    private var hasGatherBaseline: Boolean = false
    private var lastPagerScrollPx: Float = 0f
    private var hasPagerBaseline: Boolean = false

    fun updateViewport(widthPx: Float, heightPx: Float) {
        viewportWidthPx = widthPx
        viewportHeightPx = heightPx
    }

    fun emitSingleCardDelta(
        fluidController: FluidBackdropController?,
        cardCenterX: Float,
        cardCenterY: Float,
        deltaY: Float,
        isDismissing: Boolean,
    ) {
        if (fluidController == null || viewportWidthPx <= 0f || viewportHeightPx <= 0f) return
        fluidController.emitImpulse(
            centerX = cardCenterX,
            centerY = cardCenterY,
            deltaX = 0f,
            deltaY = deltaY,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            radiusScale = TAB_SWIPE_RADIUS_SCALE,
            powerScale = if (isDismissing) TAB_SWIPE_DISMISS_POWER_SCALE else TAB_SWIPE_DRAG_POWER_SCALE,
        )
    }

    fun onGatherOffsetChanged(
        fluidController: FluidBackdropController?,
        offsetY: Float,
        isClearingAll: Boolean,
    ) {
        if (!hasGatherBaseline) {
            hasGatherBaseline = true
            lastGatherOffsetY = offsetY
            return
        }
        val deltaY = offsetY - lastGatherOffsetY
        lastGatherOffsetY = offsetY
        if (fluidController == null || viewportWidthPx <= 0f || viewportHeightPx <= 0f) return
        fluidController.emitImpulse(
            centerX = viewportWidthPx * 0.5f,
            centerY = (viewportHeightPx * 0.5f + offsetY).coerceIn(0f, viewportHeightPx),
            deltaX = 0f,
            deltaY = deltaY,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            radiusScale = TAB_GATHER_RADIUS_SCALE,
            powerScale = if (isClearingAll) TAB_CLEAR_ALL_POWER_SCALE else TAB_GATHER_POWER_SCALE,
        )
    }

    fun resetGatherBaseline() {
        hasGatherBaseline = false
        lastGatherOffsetY = 0f
    }

    fun onPagerScrollChanged(
        fluidController: FluidBackdropController?,
        scrollPx: Float,
    ) {
        if (!hasPagerBaseline) {
            hasPagerBaseline = true
            lastPagerScrollPx = scrollPx
            return
        }
        val deltaScrollX = -(scrollPx - lastPagerScrollPx)
        lastPagerScrollPx = scrollPx
        if (fluidController == null || viewportWidthPx <= 0f || viewportHeightPx <= 0f) return
        fluidController.emitImpulse(
            centerX = viewportWidthPx * 0.5f,
            centerY = viewportHeightPx * 0.48f,
            deltaX = deltaScrollX,
            deltaY = 0f,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            radiusScale = TAB_PAGER_RADIUS_SCALE,
            powerScale = TAB_PAGER_POWER_SCALE,
        )
    }
}

@Composable
internal fun rememberTabsFluidCouplingState(): TabsFluidCouplingState = remember { TabsFluidCouplingState() }
