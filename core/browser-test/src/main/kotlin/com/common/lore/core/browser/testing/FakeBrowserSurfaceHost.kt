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
package com.common.lore.core.browser.testing

import android.content.Context
import android.view.View
import com.common.lore.core.browser.BrowserSurfaceHost
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory test double for [BrowserSurfaceHost] recording surface attachment and layout calls.
 */
@Singleton
class FakeBrowserSurfaceHost @Inject constructor() : BrowserSurfaceHost {
    val attachedTabHistory = mutableListOf<String?>()
    var releaseCount: Int = 0
        private set
    var lastCornerRadiusPx: Float = 0f
        private set
    var lastDynamicToolbarMaxHeightPx: Int = 0
        private set
    var lastVerticalClippingPx: Int = 0
        private set
    var lastScrollOnlyMode: Boolean = false
        private set

    override fun createView(context: Context): View = View(context)

    override fun attachView(view: View, selectedTabId: String?) {
        attachedTabHistory += selectedTabId
    }

    override fun releaseView(view: View) {
        releaseCount++
    }

    override fun setCornerRadiusPx(view: View, radiusPx: Float) {
        lastCornerRadiusPx = radiusPx
    }

    override fun setDynamicToolbarMaxHeightPx(view: View, heightPx: Int) {
        lastDynamicToolbarMaxHeightPx = heightPx
    }

    override fun setVerticalClippingPx(view: View, clippingPx: Int) {
        lastVerticalClippingPx = clippingPx
    }

    override fun setScrollOnlyMode(view: View, scrollOnly: Boolean) {
        lastScrollOnlyMode = scrollOnly
    }
}
