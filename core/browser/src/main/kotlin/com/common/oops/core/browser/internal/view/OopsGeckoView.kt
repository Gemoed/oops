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

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Outline
import android.graphics.Region
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import androidx.core.content.getSystemService
import androidx.core.view.NestedScrollingChild
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import kotlin.math.roundToInt

/**
 * [GeckoView] subclass supporting nested scrolling, dynamic toolbar clipping,
 * and safe session detachment across Compose recompositions and configuration changes.
 */
internal class OopsGeckoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : GeckoView(context, attrs),
    NestedScrollingChild {

    private var lastY: Int = 0
    private val scrollOffset = IntArray(2)
    private val scrollConsumed = IntArray(2)
    private var touchScrollState = GeckoTouchScrollState()
    private var gestureCanReachParent: Boolean = true
    private var initialDownY: Float = 0f
    private var nestedOffsetY: Int = 0
    private var gestureTriggeredToolbarRevealFallback: Boolean = false
    private var velocityTracker: VelocityTracker? = null
    private var lastDynamicToolbarMaxHeightPx: Int = 0
    private var lastVerticalClippingPx: Int = 0
    private var cornerRadiusPx: Float = 0f
    private var scrollOnlyMode: Boolean = false
    private val locationOnScreenBuffer = IntArray(2)
    private val originSyncRegion = Region()
    private var lastSyncedScreenX: Int = Int.MIN_VALUE
    private var lastSyncedScreenY: Int = Int.MIN_VALUE
    private val scrollOnlyHandler = ScrollOnlyTouchHandler(
        touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop,
        parentProvider = { parent },
        dispatchNormalTouchEvent = ::handleNormalTouchEvent,
    )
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

    /**
     * Dismisses the soft keyboard immediately when a webpage form submission triggers a new
     * document navigation, strictly scoped to when this GeckoView owns focus (never interfering
     * with the Compose search sheet or find-in-page bar).
     */
    fun hideSoftKeyboardIfFocused() {
        if (!hasFocus() && !isFocused) return
        val token = windowToken ?: return
        context.getSystemService<InputMethodManager>()?.hideSoftInputFromWindow(token, 0)
    }

    override fun setSession(session: GeckoSession) {
        super.setSession(session)
        // Reset cached origin because a prior layout while session was null skipped GeckoView's
        // Display.onGlobalLayout() update, and Display.acquire() skips it while the surface is invalid.
        lastSyncedScreenX = Int.MIN_VALUE
        lastSyncedScreenY = Int.MIN_VALUE
        syncDisplayOriginIfReady()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncDisplayOriginIfReady()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val result = super.onApplyWindowInsets(insets)
        syncDisplayOriginIfReady()
        return result
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        syncDisplayOriginIfReady()
    }

    private fun syncDisplayOriginIfReady() {
        // Require an attached session and non-null rootWindowInsets because GeckoView's
        // Display.onGlobalLayout() returns early without mDisplay and dereferences
        // getRootWindowInsets() directly on API 28+.
        if (session == null || !isAttachedToWindow || width <= 0 || height <= 0 || rootWindowInsets == null) {
            return
        }
        getLocationOnScreen(locationOnScreenBuffer)
        val screenX = locationOnScreenBuffer[0]
        val screenY = locationOnScreenBuffer[1]
        if (screenX != lastSyncedScreenX || screenY != lastSyncedScreenY) {
            lastSyncedScreenX = screenX
            lastSyncedScreenY = screenY
            // GeckoView invokes `mDisplay.onGlobalLayout()` (updating `screenOriginChanged` and
            // safe-area insets) inside `gatherTransparentRegion`; trigger it once whenever the
            // view's screen origin shifts under Compose `AndroidView` so initial accessibility
            // bounds include status-bar insets immediately without waiting for an overlay pass.
            originSyncRegion.setEmpty()
            gatherTransparentRegion(originSyncRegion)
        }
    }

    fun setScrollOnlyMode(scrollOnly: Boolean) {
        if (scrollOnlyMode == scrollOnly) return
        scrollOnlyMode = scrollOnly
        isFocusable = !scrollOnly
        isFocusableInTouchMode = !scrollOnly
        isLongClickable = !scrollOnly
        scrollOnlyHandler.reset()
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
        lastSyncedScreenX = Int.MIN_VALUE
        lastSyncedScreenY = Int.MIN_VALUE
        scrollOnlyHandler.reset()
        recycleVelocityTracker()
        // Release the session before GeckoView detaches so GeckoView does not close it automatically.
        releaseSession()
        super.onDetachedFromWindow()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean = if (scrollOnlyMode) {
        scrollOnlyHandler.onTouchEvent(ev)
    } else {
        handleNormalTouchEvent(ev)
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
                val shouldPin = shouldPinOnScreen()
                val allowScroll = GeckoTouchScrollPolicy.canDispatchNestedScroll(
                    shouldPinOnScreen = shouldPin,
                    state = touchScrollState,
                )
                var deltaY = lastY - eventY

                val preConsumed = allowScroll && dispatchNestedPreScroll(0, deltaY, scrollConsumed, scrollOffset)
                if (preConsumed) {
                    deltaY -= scrollConsumed[1]
                    event.offsetLocation(0f, -scrollOffset[1].toFloat())
                    nestedOffsetY += scrollOffset[1]
                }

                lastY = eventY - scrollOffset[1]

                val split = GeckoTouchScrollPolicy.splitVerticalDelta(
                    deltaY = deltaY,
                    shouldPinOnScreen = shouldPin,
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
                    nestedOffsetY += scrollOffset[1]
                }

                val fallbackRevealDelta = GeckoTouchScrollPolicy.toolbarRevealFallbackDelta(
                    deltaY = deltaY,
                    shouldPinOnScreen = shouldPin,
                    consumedDeltaY = if (allowScroll) split.dyConsumed else 0,
                )
                if (fallbackRevealDelta != 0) {
                    gestureTriggeredToolbarRevealFallback = true
                    dispatchNestedScroll(0, fallbackRevealDelta, 0, 0, null)
                }

                val hasDragGestureStarted = event.y != initialDownY
                if (gestureCanReachParent && hasDragGestureStarted) {
                    updateInputResult(event)
                    event.recycle()
                    return true
                }
            }

            MotionEvent.ACTION_DOWN -> {
                touchScrollState = GeckoTouchScrollState()
                gestureTriggeredToolbarRevealFallback = false
                parent?.requestDisallowInterceptTouchEvent(true)
                recycleVelocityTracker()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                updateInputResult(event)
                nestedOffsetY = 0
                lastY = eventY
                initialDownY = event.y
                event.recycle()
                return true
            }

            MotionEvent.ACTION_UP -> {
                val tracker = velocityTracker
                if (tracker != null) {
                    tracker.addMovement(event)
                    tracker.computeCurrentVelocity(1000)
                    val velocityY = (-tracker.yVelocity).roundToInt().toFloat()
                    val shouldDispatchToolbarFling =
                        GeckoTouchScrollPolicy.canDispatchNestedScroll(shouldPinOnScreen(), touchScrollState) ||
                            gestureTriggeredToolbarRevealFallback
                    if (shouldDispatchToolbarFling && !dispatchNestedPreFling(0f, velocityY)) {
                        dispatchNestedFling(0f, velocityY, false)
                    }
                }
                touchScrollState = GeckoTouchScrollState()
                gestureTriggeredToolbarRevealFallback = false
                recycleVelocityTracker()
                stopNestedScroll()
                parent?.requestDisallowInterceptTouchEvent(false)
                gestureCanReachParent = true
            }

            MotionEvent.ACTION_CANCEL -> {
                touchScrollState = GeckoTouchScrollState()
                gestureTriggeredToolbarRevealFallback = false
                recycleVelocityTracker()
                stopNestedScroll()
                parent?.requestDisallowInterceptTouchEvent(false)
                gestureCanReachParent = true
            }
        }

        val eventHandled = super.onTouchEvent(event)
        event.recycle()
        return eventHandled
    }

    private fun updateInputResult(event: MotionEvent) {
        val eventAction = event.actionMasked
        val eventY = event.y
        super.onTouchEventForDetailResult(event).accept { result ->
            if (!gestureCanReachParent || result == null) {
                return@accept
            }
            touchScrollState = GeckoTouchScrollState(
                inputResult = result.handledResult(),
                scrollableDirections = result.scrollableDirections(),
                overscrollDirections = result.overscrollDirections(),
            )
            when (eventAction) {
                MotionEvent.ACTION_DOWN -> {
                    gestureCanReachParent = GeckoTouchScrollPolicy.canOverscrollTop(touchScrollState)
                    if (gestureCanReachParent && GeckoTouchScrollPolicy.isTouchUnhandled(touchScrollState)) {
                        parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    when (
                        GeckoTouchScrollPolicy.shouldAllowParentInterceptOnMove(
                            initialDownY = initialDownY,
                            currentY = eventY,
                            state = touchScrollState,
                        )
                    ) {
                        true -> parent?.requestDisallowInterceptTouchEvent(false)

                        false -> {
                            parent?.requestDisallowInterceptTouchEvent(true)
                            gestureCanReachParent = false
                        }

                        null -> Unit
                    }
                }
            }
            startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL)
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
