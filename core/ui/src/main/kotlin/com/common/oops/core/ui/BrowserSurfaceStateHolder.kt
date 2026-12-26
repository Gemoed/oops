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

import android.view.View
import androidx.compose.runtime.Stable

/**
 * Non-snapshot imperative state holder for [BrowserSurface], avoiding boxed `mutableStateOf`
 * allocations and allowing scroll clipping and corner-radius updates directly on the attached
 * [View] without Compose recomposition.
 */
@Stable
class BrowserSurfaceStateHolder {
    internal var attachedView: View? = null
    internal var callbacks: BrowserSurfaceCallbacks? = null
    internal var lastAttachedTabId: String? = null
    internal var lastContentVisible: Boolean = true
    internal var lastCornerRadiusPx: Float = 0f
    internal var lastDynamicToolbarMaxHeightPx: Int = 0
    internal var lastVerticalClippingPx: Int = 0
    internal var lastScrollOnlyMode: Boolean = false
    internal var lastCoverAppliedTabId: String? = null
    internal var lastCoverHadPaintedFrame: Boolean = true

    fun setCornerRadiusPx(radiusPx: Float) {
        val clamped = radiusPx.coerceAtLeast(0f)
        if (lastCornerRadiusPx == clamped) return
        lastCornerRadiusPx = clamped
        val view = attachedView ?: return
        callbacks?.onUpdateCornerRadiusPx?.invoke(view, clamped)
    }

    fun setVerticalClippingPx(clippingPx: Int) {
        if (lastVerticalClippingPx == clippingPx) return
        lastVerticalClippingPx = clippingPx
        val view = attachedView ?: return
        callbacks?.onUpdateVerticalClipping?.invoke(view, clippingPx)
    }

    internal fun bindView(view: View, surfaceCallbacks: BrowserSurfaceCallbacks) {
        attachedView = view
        callbacks = surfaceCallbacks
    }

    internal fun unbindView(view: View) {
        if (attachedView === view) {
            attachedView = null
        }
    }
}
