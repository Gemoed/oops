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
import kotlin.test.assertTrue

class GeckoTouchScrollPolicyTest {

    @Test
    fun `nested scroll blocked when pinned on screen or not handled by APZ`() {
        val handledAtTop = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_BOTTOM,
        )
        assertTrue(GeckoTouchScrollPolicy.canDispatchNestedScroll(shouldPinOnScreen = false, state = handledAtTop))
        assertFalse(GeckoTouchScrollPolicy.canDispatchNestedScroll(shouldPinOnScreen = true, state = handledAtTop))

        val contentHandled = handledAtTop.copy(inputResult = PanZoomController.INPUT_RESULT_HANDLED_CONTENT)
        assertFalse(GeckoTouchScrollPolicy.canDispatchNestedScroll(shouldPinOnScreen = false, state = contentHandled))

        val unhandled = handledAtTop.copy(inputResult = PanZoomController.INPUT_RESULT_UNHANDLED)
        assertFalse(GeckoTouchScrollPolicy.canDispatchNestedScroll(shouldPinOnScreen = false, state = unhandled))

        val ignored = handledAtTop.copy(inputResult = PanZoomController.INPUT_RESULT_IGNORED)
        assertFalse(GeckoTouchScrollPolicy.canDispatchNestedScroll(shouldPinOnScreen = false, state = ignored))
    }

    @Test
    fun `downward drag at top of page dispatches unconsumed delta for pull to refresh`() {
        val atTopScrollable = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_BOTTOM,
            overscrollDirections = PanZoomController.OVERSCROLL_FLAG_VERTICAL,
        )
        val split = GeckoTouchScrollPolicy.splitVerticalDelta(
            deltaY = -48,
            shouldPinOnScreen = false,
            state = atTopScrollable,
        )
        assertEquals(NestedScrollDeltaSplit(dyConsumed = 0, dyUnconsumed = -48), split)

        val shortPage = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_NONE,
            overscrollDirections = PanZoomController.OVERSCROLL_FLAG_NONE,
        )
        val shortSplit = GeckoTouchScrollPolicy.splitVerticalDelta(
            deltaY = -36,
            shouldPinOnScreen = false,
            state = shortPage,
        )
        assertEquals(NestedScrollDeltaSplit(dyConsumed = 0, dyUnconsumed = -36), shortSplit)
    }

    @Test
    fun `downward drag mid-page consumes delta in webview and blocks pull to refresh`() {
        val midPage = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_TOP or PanZoomController.SCROLLABLE_FLAG_BOTTOM,
            overscrollDirections = PanZoomController.OVERSCROLL_FLAG_VERTICAL,
        )
        assertFalse(GeckoTouchScrollPolicy.canTriggerTopPullToRefresh(midPage))
        val split = GeckoTouchScrollPolicy.splitVerticalDelta(
            deltaY = -42,
            shouldPinOnScreen = false,
            state = midPage,
        )
        assertEquals(NestedScrollDeltaSplit(dyConsumed = -42, dyUnconsumed = 0), split)
    }

    @Test
    fun `upward drag on scrollable page consumes delta for toolbar collapse while short page does not`() {
        val scrollableDown = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_BOTTOM,
        )
        assertEquals(
            NestedScrollDeltaSplit(dyConsumed = 64, dyUnconsumed = 0),
            GeckoTouchScrollPolicy.splitVerticalDelta(
                deltaY = 64,
                shouldPinOnScreen = false,
                state = scrollableDown,
            ),
        )

        val shortPage = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_NONE,
        )
        assertEquals(
            NestedScrollDeltaSplit(dyConsumed = 0, dyUnconsumed = 64),
            GeckoTouchScrollPolicy.splitVerticalDelta(
                deltaY = 64,
                shouldPinOnScreen = false,
                state = shortPage,
            ),
        )
    }

    @Test
    fun `downward drag reveals toolbar even when website handles touch or page scroll is locked`() {
        val contentHandled = GeckoTouchScrollState(
            inputResult = PanZoomController.INPUT_RESULT_HANDLED_CONTENT,
            scrollableDirections = PanZoomController.SCROLLABLE_FLAG_NONE,
        )
        assertFalse(GeckoTouchScrollPolicy.canDispatchNestedScroll(shouldPinOnScreen = false, state = contentHandled))
        // No browser-consumed scroll delta is available, so the fallback forwards the downward drag.
        assertEquals(
            -48,
            GeckoTouchScrollPolicy.toolbarRevealFallbackDelta(
                deltaY = -48,
                shouldPinOnScreen = false,
                consumedDeltaY = 0,
            ),
        )
        // Locked pages whose top-overscroll path emits zero consumed delta also use the fallback.
        assertEquals(
            -36,
            GeckoTouchScrollPolicy.toolbarRevealFallbackDelta(
                deltaY = -36,
                shouldPinOnScreen = false,
                consumedDeltaY = 0,
            ),
        )
        // Normal upward-content scrolling already consumes the delta, so do not duplicate it.
        assertEquals(
            0,
            GeckoTouchScrollPolicy.toolbarRevealFallbackDelta(
                deltaY = -48,
                shouldPinOnScreen = false,
                consumedDeltaY = -48,
            ),
        )
        // Upward drags and pinned views never synthesize hidden-chrome deltas.
        assertEquals(
            0,
            GeckoTouchScrollPolicy.toolbarRevealFallbackDelta(
                deltaY = 48,
                shouldPinOnScreen = false,
                consumedDeltaY = 0,
            ),
        )
        assertEquals(
            0,
            GeckoTouchScrollPolicy.toolbarRevealFallbackDelta(
                deltaY = -48,
                shouldPinOnScreen = true,
                consumedDeltaY = 0,
            ),
        )
    }

    @Test
    fun `scroll-only touch slop rejects taps and activates on vertical or horizontal drag`() {
        assertFalse(
            ScrollOnlyTouchPolicy.hasCrossedTouchSlop(
                downX = 100f,
                downY = 200f,
                currentX = 104f,
                currentY = 205f,
                touchSlopPx = 24,
            ),
        )
        assertTrue(
            ScrollOnlyTouchPolicy.hasCrossedTouchSlop(
                downX = 100f,
                downY = 200f,
                currentX = 100f,
                currentY = 224f,
                touchSlopPx = 24,
            ),
        )
        assertTrue(
            ScrollOnlyTouchPolicy.hasCrossedTouchSlop(
                downX = 100f,
                downY = 200f,
                currentX = 124f,
                currentY = 200f,
                touchSlopPx = 24,
            ),
        )
    }
}
