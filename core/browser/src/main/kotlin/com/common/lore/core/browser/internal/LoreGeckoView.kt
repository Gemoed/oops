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
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.view.NestedScrollingChild
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.PanZoomController
import kotlin.math.roundToInt

internal object ScrollOnlyTouchPolicy {
    fun hasCrossedTouchSlop(
        downX: Float,
        downY: Float,
        currentX: Float,
        currentY: Float,
        touchSlopPx: Int,
    ): Boolean {
        val dx = currentX - downX
        val dy = currentY - downY
        val slop = touchSlopPx.coerceAtLeast(1)
        return (dx * dx + dy * dy) >= (slop * slop)
    }
}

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
 * [GeckoView] subclass supporting nested scrolling, dynamic toolbar clipping,
 * and safe session detachment across Compose recompositions and configuration changes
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
    private var lastDynamicToolbarMaxHeightPx: Int = 0
    private var lastVerticalClippingPx: Int = 0
    private var cornerRadiusPx: Float = 0f
    private var scrollOnlyMode: Boolean = false
    private val touchSlopPx: Int = ViewConfiguration.get(context).scaledTouchSlop
    private var scrollOnlyActivePointerId: Int = MotionEvent.INVALID_POINTER_ID
    private var scrollOnlyDownX: Float = 0f
    private var scrollOnlyDownY: Float = 0f
    private var scrollOnlyIsDragging: Boolean = false
    private var scrollOnlyPendingDown: MotionEvent? = null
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

    fun setScrollOnlyMode(scrollOnly: Boolean) {
        if (scrollOnlyMode == scrollOnly) return
        scrollOnlyMode = scrollOnly
        isFocusable = !scrollOnly
        isFocusableInTouchMode = !scrollOnly
        isLongClickable = !scrollOnly
        resetScrollOnlyGestureState()
    }

    override fun onCheckIsTextEditor(): Boolean = if (scrollOnlyMode) {
        false
    } else {
        super.onCheckIsTextEditor()
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? = if (scrollOnlyMode) {
        null
    } else {
        super.onCreateInputConnection(outAttrs)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = if (scrollOnlyMode) {
        false
    } else {
        super.dispatchKeyEvent(event)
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
        resetScrollOnlyGestureState()
        recycleVelocityTracker()
        // Release the session before GeckoView detaches so GeckoView does not close it automatically.
        releaseSession()
        super.onDetachedFromWindow()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (scrollOnlyMode) {
            return handleScrollOnlyTouchEvent(ev)
        }
        return handleNormalTouchEvent(ev)
    }

    private fun handleScrollOnlyTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resetScrollOnlyGestureState()
                scrollOnlyActivePointerId = ev.getPointerId(0)
                scrollOnlyDownX = ev.x
                scrollOnlyDownY = ev.y
                scrollOnlyPendingDown = MotionEvent.obtain(
                    ev.downTime,
                    ev.eventTime,
                    MotionEvent.ACTION_DOWN,
                    ev.x,
                    ev.y,
                    ev.metaState,
                )
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                // Block multi-touch gestures (such as pinch-to-zoom) in scroll-only mode.
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = ev.findPointerIndex(scrollOnlyActivePointerId)
                if (pointerIndex < 0) return true
                val x = ev.getX(pointerIndex)
                val y = ev.getY(pointerIndex)

                if (!scrollOnlyIsDragging) {
                    if (!ScrollOnlyTouchPolicy.hasCrossedTouchSlop(
                            downX = scrollOnlyDownX,
                            downY = scrollOnlyDownY,
                            currentX = x,
                            currentY = y,
                            touchSlopPx = touchSlopPx,
                        )
                    ) {
                        return true
                    }
                    scrollOnlyIsDragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    scrollOnlyPendingDown?.let { pending ->
                        val downEvent = MotionEvent.obtain(
                            ev.eventTime,
                            ev.eventTime,
                            MotionEvent.ACTION_DOWN,
                            pending.x,
                            pending.y,
                            pending.metaState,
                        )
                        handleNormalTouchEvent(downEvent)
                        downEvent.recycle()
                        pending.recycle()
                        scrollOnlyPendingDown = null
                    }
                }

                val moveEvent = MotionEvent.obtain(
                    ev.eventTime,
                    ev.eventTime,
                    MotionEvent.ACTION_MOVE,
                    x,
                    y,
                    ev.metaState,
                )
                val handled = handleNormalTouchEvent(moveEvent)
                moveEvent.recycle()
                return handled
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val pointerIndex = ev.actionIndex
                val pointerId = ev.getPointerId(pointerIndex)
                if (pointerId != scrollOnlyActivePointerId) {
                    return true
                }
                val x = ev.getX(pointerIndex)
                val y = ev.getY(pointerIndex)
                val wasDragging = scrollOnlyIsDragging
                resetScrollOnlyGestureState()
                if (!wasDragging) return true
                val upEvent = MotionEvent.obtain(
                    ev.eventTime,
                    ev.eventTime,
                    MotionEvent.ACTION_UP,
                    x,
                    y,
                    ev.metaState,
                )
                val handled = handleNormalTouchEvent(upEvent)
                upEvent.recycle()
                return handled
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                val action = ev.actionMasked
                val pointerIndex = ev.findPointerIndex(scrollOnlyActivePointerId).takeIf { it >= 0 } ?: 0
                val x = ev.getX(pointerIndex)
                val y = ev.getY(pointerIndex)
                val wasDragging = scrollOnlyIsDragging
                resetScrollOnlyGestureState()
                if (!wasDragging) return true
                val endEvent = MotionEvent.obtain(
                    ev.eventTime,
                    ev.eventTime,
                    action,
                    x,
                    y,
                    ev.metaState,
                )
                val handled = handleNormalTouchEvent(endEvent)
                endEvent.recycle()
                return handled
            }

            else -> return true
        }
    }

    private fun resetScrollOnlyGestureState() {
        scrollOnlyActivePointerId = MotionEvent.INVALID_POINTER_ID
        scrollOnlyIsDragging = false
        scrollOnlyPendingDown?.recycle()
        scrollOnlyPendingDown = null
    }

    private fun handleNormalTouchEvent(ev: MotionEvent): Boolean {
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
