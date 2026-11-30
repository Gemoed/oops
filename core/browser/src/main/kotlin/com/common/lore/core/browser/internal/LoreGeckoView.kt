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
package com.common.lore.core.browser.internal

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Outline
import android.os.Build
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewOutlineProvider
import androidx.core.view.NestedScrollingChild
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.PanZoomController
import kotlin.math.roundToInt

internal data class GeckoTouchScrollState(
    val inputResult: Int = PanZoomController.INPUT_RESULT_UNHANDLED,
    val scrollableDirections: Int = PanZoomController.SCROLLABLE_FLAG_NONE,
    val overscrollDirections: Int = PanZoomController.OVERSCROLL_FLAG_NONE,
)

internal data class NestedScrollDeltaSplit(
    val dyConsumed: Int,
    val dyUnconsumed: Int,
)

internal object GeckoTouchScrollPolicy {
    fun canDispatchNestedScroll(
        shouldPinOnScreen: Boolean,
        state: GeckoTouchScrollState,
    ): Boolean = !shouldPinOnScreen && state.inputResult == PanZoomController.INPUT_RESULT_HANDLED

    fun canTriggerTopPullToRefresh(state: GeckoTouchScrollState): Boolean = state.inputResult == PanZoomController.INPUT_RESULT_HANDLED &&
        (state.scrollableDirections and PanZoomController.SCROLLABLE_FLAG_TOP) == 0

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

/**
 * [GeckoView] subclass supporting nested scrolling, dynamic toolbar clipping, backdrop backend
 * switching, and safe session detachment across Compose recompositions and configuration changes
 * (adapted from Firefox's `NestedGeckoView` and `GeckoEngineView`).
 */
internal class LoreGeckoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : GeckoView(context, attrs),
    NestedScrollingChild {

    private var lastY: Int = 0
    private val scrollOffset = IntArray(2)
    private val scrollConsumed = IntArray(2)
    private var touchScrollState = GeckoTouchScrollState()
    private var velocityTracker: VelocityTracker? = null
    private var isBackdropSamplingActive: Boolean = false
    private var lastDynamicToolbarMaxHeightPx: Int = 0
    private var lastVerticalClippingPx: Int = 0
    private var cornerRadiusPx: Float = 0f
    private val childHelper = NestedScrollingChildHelper(this)
    private val roundedOutlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            val radius = cornerRadiusPx
            if (radius > 0f && view.width > 0 && view.height > 0) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            } else {
                outline.setRect(0, 0, view.width, view.height)
            }
        }
    }

    init {
        isNestedScrollingEnabled = true
        ViewCompat.setImportantForAutofill(this, IMPORTANT_FOR_AUTOFILL_YES)
    }

    fun applyFirstPaintCover(colorInt: Int) {
        coverUntilFirstPaint(colorInt)
    }

    fun setCornerRadiusPx(radiusPx: Float) {
        val clamped = radiusPx.coerceAtLeast(0f)
        if (cornerRadiusPx == clamped) return
        cornerRadiusPx = clamped
        applyCornerOutline(this)
        for (i in 0 until childCount) {
            applyCornerOutline(getChildAt(i))
        }
    }

    override fun onViewAdded(child: View?) {
        super.onViewAdded(child)
        if (child != null && cornerRadiusPx > 0f) {
            applyCornerOutline(child)
        }
    }

    private fun applyCornerOutline(view: View) {
        if (cornerRadiusPx > 0f) {
            view.outlineProvider = roundedOutlineProvider
            view.clipToOutline = true
            view.invalidateOutline()
        } else {
            view.clipToOutline = false
            view.outlineProvider = ViewOutlineProvider.BACKGROUND
        }
    }

    fun setBackdropSamplingEnabled(enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (isBackdropSamplingActive == enabled) return
        isBackdropSamplingActive = enabled
        setViewBackend(
            if (enabled) BACKEND_TEXTURE_VIEW else BACKEND_SURFACE_VIEW,
        )
    }

    fun updateDynamicToolbarMaxHeight(heightPx: Int) {
        val clamped = heightPx.coerceAtLeast(0)
        if (lastDynamicToolbarMaxHeightPx == clamped) return
        lastDynamicToolbarMaxHeightPx = clamped
        setDynamicToolbarMaxHeight(clamped)
        if (lastVerticalClippingPx != 0) {
            val clampedClip = lastVerticalClippingPx.coerceIn(-clamped, 0)
            lastVerticalClippingPx = clampedClip
            setVerticalClipping(clampedClip)
        }
    }

    fun updateVerticalClipping(clippingPx: Int) {
        val clamped = clippingPx.coerceIn(-lastDynamicToolbarMaxHeightPx, 0)
        if (lastVerticalClippingPx == clamped) return
        lastVerticalClippingPx = clamped
        setVerticalClipping(clamped)
    }

    override fun onDetachedFromWindow() {
        recycleVelocityTracker()
        // Release the session before GeckoView detaches so GeckoView does not close it automatically.
        releaseSession()
        super.onDetachedFromWindow()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val event = MotionEvent.obtain(ev)
        val action = event.actionMasked
        val eventY = event.y.toInt()

        when (action) {
            MotionEvent.ACTION_MOVE -> {
                scrollOffset[0] = 0
                scrollOffset[1] = 0
                scrollConsumed[0] = 0
                scrollConsumed[1] = 0
                velocityTracker?.addMovement(event)
                val allowScroll = GeckoTouchScrollPolicy.canDispatchNestedScroll(
                    shouldPinOnScreen = shouldPinOnScreen(),
                    state = touchScrollState,
                )
                var deltaY = lastY - eventY

                val preConsumed = allowScroll && dispatchNestedPreScroll(0, deltaY, scrollConsumed, scrollOffset)
                if (preConsumed) {
                    deltaY -= scrollConsumed[1]
                    event.offsetLocation(0f, -scrollOffset[1].toFloat())
                }

                lastY = eventY - scrollOffset[1]

                val split = GeckoTouchScrollPolicy.splitVerticalDelta(
                    deltaY = deltaY,
                    shouldPinOnScreen = shouldPinOnScreen(),
                    state = touchScrollState,
                )
                scrollOffset[0] = 0
                scrollOffset[1] = 0
                val postHandled = allowScroll &&
                    (split.dyConsumed != 0 || split.dyUnconsumed != 0) &&
                    dispatchNestedScroll(0, split.dyConsumed, 0, split.dyUnconsumed, scrollOffset)
                if (postHandled) {
                    lastY -= scrollOffset[1]
                    event.offsetLocation(0f, scrollOffset[1].toFloat())
                }
            }

            MotionEvent.ACTION_DOWN -> {
                touchScrollState = GeckoTouchScrollState()
                recycleVelocityTracker()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                updateInputResult(event)
                lastY = eventY
                event.recycle()
                return true
            }

            MotionEvent.ACTION_UP -> {
                val tracker = velocityTracker
                if (tracker != null) {
                    tracker.addMovement(event)
                    tracker.computeCurrentVelocity(1000)
                    val velocityY = (-tracker.yVelocity).roundToInt().toFloat()
                    if (GeckoTouchScrollPolicy.canDispatchNestedScroll(shouldPinOnScreen(), touchScrollState) &&
                        !dispatchNestedPreFling(0f, velocityY)
                    ) {
                        dispatchNestedFling(0f, velocityY, false)
                    }
                }
                recycleVelocityTracker()
                stopNestedScroll()
            }

            MotionEvent.ACTION_CANCEL -> {
                recycleVelocityTracker()
                stopNestedScroll()
            }
        }

        val eventHandled = super.onTouchEvent(event)
        event.recycle()
        return eventHandled
    }

    private fun updateInputResult(event: MotionEvent) {
        super.onTouchEventForDetailResult(event).accept { result ->
            if (result != null) {
                touchScrollState = GeckoTouchScrollState(
                    inputResult = result.handledResult(),
                    scrollableDirections = result.scrollableDirections(),
                    overscrollDirections = result.overscrollDirections(),
                )
                startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL)
            }
        }
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    override fun setNestedScrollingEnabled(enabled: Boolean) {
        childHelper.isNestedScrollingEnabled = enabled
    }

    override fun isNestedScrollingEnabled(): Boolean = childHelper.isNestedScrollingEnabled

    override fun startNestedScroll(axes: Int): Boolean = childHelper.startNestedScroll(axes)

    override fun stopNestedScroll() {
        childHelper.stopNestedScroll()
    }

    override fun hasNestedScrollingParent(): Boolean = childHelper.hasNestedScrollingParent()

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
    ): Boolean = childHelper.dispatchNestedScroll(
        dxConsumed,
        dyConsumed,
        dxUnconsumed,
        dyUnconsumed,
        offsetInWindow,
    )

    override fun dispatchNestedPreScroll(
        dx: Int,
        dy: Int,
        consumed: IntArray?,
        offsetInWindow: IntArray?,
    ): Boolean = childHelper.dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow)

    override fun dispatchNestedFling(
        velocityX: Float,
        velocityY: Float,
        consumed: Boolean,
    ): Boolean = childHelper.dispatchNestedFling(velocityX, velocityY, consumed)

    override fun dispatchNestedPreFling(
        velocityX: Float,
        velocityY: Float,
    ): Boolean = childHelper.dispatchNestedPreFling(velocityX, velocityY)
}
