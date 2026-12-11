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
package com.common.lore.core.browser.internal.view

import android.view.MotionEvent
import android.view.ViewParent

/**
 * Buffers single-finger drag events in scroll-only preview mode so web clicks/pinch-to-zoom are
 * suppressed while vertical scrolling passes cleanly to [dispatchNormalTouchEvent].
 */
internal class ScrollOnlyTouchHandler(
    private val touchSlopPx: Int,
    private val parentProvider: () -> ViewParent?,
    private val dispatchNormalTouchEvent: (MotionEvent) -> Boolean,
) {
    private var activePointerId: Int = MotionEvent.INVALID_POINTER_ID
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var isDragging: Boolean = false
    private var pendingDown: MotionEvent? = null

    fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                reset()
                activePointerId = ev.getPointerId(0)
                downX = ev.x
                downY = ev.y
                pendingDown = MotionEvent.obtain(
                    ev.downTime,
                    ev.eventTime,
                    MotionEvent.ACTION_DOWN,
                    ev.x,
                    ev.y,
                    ev.metaState,
                )
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> return true

            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = ev.findPointerIndex(activePointerId)
                if (pointerIndex < 0) return true
                val x = ev.getX(pointerIndex)
                val y = ev.getY(pointerIndex)

                if (!isDragging) {
                    if (!ScrollOnlyTouchPolicy.hasCrossedTouchSlop(downX, downY, x, y, touchSlopPx)) {
                        return true
                    }
                    isDragging = true
                    parentProvider()?.requestDisallowInterceptTouchEvent(true)
                    pendingDown?.let { pending ->
                        val downEvent = MotionEvent.obtain(
                            ev.eventTime,
                            ev.eventTime,
                            MotionEvent.ACTION_DOWN,
                            pending.x,
                            pending.y,
                            pending.metaState,
                        )
                        dispatchNormalTouchEvent(downEvent)
                        downEvent.recycle()
                        pending.recycle()
                        pendingDown = null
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
                val handled = dispatchNormalTouchEvent(moveEvent)
                moveEvent.recycle()
                return handled
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val pointerIndex = ev.actionIndex
                if (ev.getPointerId(pointerIndex) != activePointerId) return true
                val x = ev.getX(pointerIndex)
                val y = ev.getY(pointerIndex)
                val wasDragging = isDragging
                reset()
                if (!wasDragging) return true
                val upEvent = MotionEvent.obtain(
                    ev.eventTime,
                    ev.eventTime,
                    MotionEvent.ACTION_UP,
                    x,
                    y,
                    ev.metaState,
                )
                val handled = dispatchNormalTouchEvent(upEvent)
                upEvent.recycle()
                return handled
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                val action = ev.actionMasked
                val pointerIndex = ev.findPointerIndex(activePointerId).takeIf { it >= 0 } ?: 0
                val x = ev.getX(pointerIndex)
                val y = ev.getY(pointerIndex)
                val wasDragging = isDragging
                reset()
                if (!wasDragging) return true
                val endEvent = MotionEvent.obtain(
                    ev.eventTime,
                    ev.eventTime,
                    action,
                    x,
                    y,
                    ev.metaState,
                )
                val handled = dispatchNormalTouchEvent(endEvent)
                endEvent.recycle()
                return handled
            }

            else -> return true
        }
    }

    fun reset() {
        activePointerId = MotionEvent.INVALID_POINTER_ID
        isDragging = false
        pendingDown?.recycle()
        pendingDown = null
    }
}
