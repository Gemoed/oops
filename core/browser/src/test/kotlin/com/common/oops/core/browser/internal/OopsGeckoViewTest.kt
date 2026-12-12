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
package com.common.oops.core.browser.internal.view

import org.junit.Test
import org.mozilla.geckoview.PanZoomController
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OopsGeckoViewTest {

    @Test
    fun `parent interception on upward swipe respects content-handled touches`() {
        val handled = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_TOP,
        )
        val handledContent = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED_CONTENT,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_TOP,
        )

        // Dragging down (initialDownY < currentY) allows parent when not content-handled, leaves unchanged when content-handled.
        assertEquals(true, GeckoTouchScrollPolicy.shouldAllowParentInterceptOnMove(100f, 150f, handled))
        assertNull(GeckoTouchScrollPolicy.shouldAllowParentInterceptOnMove(100f, 150f, handledContent))
        // Dragging up (initialDownY > currentY) blocks parent intercept so page can consume upward scroll.
        assertEquals(false, GeckoTouchScrollPolicy.shouldAllowParentInterceptOnMove(150f, 100f, handledContent))
    }

    @Test
    fun `splitVerticalDelta dispatches unconsumed pull-to-refresh only when top cannot scroll further`() {
        val atTop = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_BOTTOM,
        )
        assertTrue(GeckoTouchScrollPolicy.canTriggerTopPullToRefresh(atTop))
        assertEquals(
            NestedScrollDeltaSplit(dyConsumed = 0, dyUnconsumed = -24),
            GeckoTouchScrollPolicy.splitVerticalDelta(-24, shouldPinOnScreen = false, state = atTop),
        )

        val midPage = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_TOP or PanZoomController.SCROLLABLE_FLAG_BOTTOM,
        )
        assertFalse(GeckoTouchScrollPolicy.canTriggerTopPullToRefresh(midPage))
        assertEquals(
            NestedScrollDeltaSplit(dyConsumed = -24, dyUnconsumed = 0),
            GeckoTouchScrollPolicy.splitVerticalDelta(-24, shouldPinOnScreen = false, state = midPage),
        )
    }
}
