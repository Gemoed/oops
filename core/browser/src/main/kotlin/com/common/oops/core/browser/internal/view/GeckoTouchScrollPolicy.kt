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

import org.mozilla.geckoview.PanZoomController

internal object GeckoTouchScrollPolicy {
    fun canDispatchNestedScroll(
        shouldPinOnScreen: Boolean,
        state: GeckoTouchScrollState,
    ): Boolean = !shouldPinOnScreen && state.inputResult == PanZoomController.INPUT_RESULT_HANDLED

    fun canOverscrollTop(state: GeckoTouchScrollState): Boolean = (state.scrollableDirections and PanZoomController.SCROLLABLE_FLAG_TOP) == 0

    fun isTouchUnhandled(state: GeckoTouchScrollState): Boolean = state.inputResult == PanZoomController.INPUT_RESULT_UNHANDLED

    fun isTouchHandledByWebsite(state: GeckoTouchScrollState): Boolean = state.inputResult == PanZoomController.INPUT_RESULT_HANDLED_CONTENT

    fun shouldAllowParentInterceptOnMove(
        initialDownY: Float,
        currentY: Float,
        state: GeckoTouchScrollState,
    ): Boolean? = when {
        initialDownY < currentY -> if (!isTouchHandledByWebsite(state)) true else null
        initialDownY > currentY -> false
        else -> true
    }

    fun canTriggerTopPullToRefresh(state: GeckoTouchScrollState): Boolean = state.inputResult == PanZoomController.INPUT_RESULT_HANDLED && canOverscrollTop(state)

    fun splitVerticalDelta(
        deltaY: Int,
        shouldPinOnScreen: Boolean,
        state: GeckoTouchScrollState,
    ): NestedScrollDeltaSplit {
        if (!canDispatchNestedScroll(shouldPinOnScreen, state) || deltaY == 0) {
            return NestedScrollDeltaSplit(dyConsumed = 0, dyUnconsumed = 0)
        }
        return if (deltaY < 0) {
            if (canTriggerTopPullToRefresh(state)) {
                NestedScrollDeltaSplit(dyConsumed = 0, dyUnconsumed = deltaY)
            } else {
                NestedScrollDeltaSplit(dyConsumed = deltaY, dyUnconsumed = 0)
            }
        } else {
            if ((state.scrollableDirections and PanZoomController.SCROLLABLE_FLAG_BOTTOM) != 0) {
                NestedScrollDeltaSplit(dyConsumed = deltaY, dyUnconsumed = 0)
            } else {
                NestedScrollDeltaSplit(dyConsumed = 0, dyUnconsumed = deltaY)
            }
        }
    }
}
