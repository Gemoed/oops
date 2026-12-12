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
package com.common.oops.core.browser

import android.content.Context
import android.view.View

/**
 * Engine-agnostic host contract for creating, attaching, clipping, and releasing the native
 * browser rendering surface inside `:core:ui`.
 */
interface BrowserSurfaceHost {
    fun createView(context: Context): View = View(context)

    fun applyFirstPaintCover(view: View, colorArgb: Int) = Unit

    fun attachView(view: View, selectedTabId: String?)

    fun releaseView(view: View) = Unit

    fun setCornerRadiusPx(view: View, radiusPx: Float) = Unit

    fun setDynamicToolbarMaxHeightPx(view: View, heightPx: Int) = Unit

    fun setVerticalClippingPx(view: View, clippingPx: Int) = Unit

    fun setScrollOnlyMode(view: View, scrollOnly: Boolean) = Unit
}
