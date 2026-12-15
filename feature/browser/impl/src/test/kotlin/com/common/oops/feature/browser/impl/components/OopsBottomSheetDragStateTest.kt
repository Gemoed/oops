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
package com.common.oops.feature.browser.impl.components

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OopsBottomSheetDragStateTest {

    @Test
    fun `constants match retuned 84dp dismiss threshold and 650f flick threshold`() {
        assertEquals(84f, SheetDragDismissThreshold.value, 0.001f)
        assertEquals(18f, SheetFlickMinDrag.value, 0.001f)
        assertEquals(650f, SHEET_FLICK_VELOCITY_THRESHOLD_PX_PER_SEC, 0.001f)
    }

    @Test
    fun `shouldDismissBottomSheetOnRelease triggers past 84dp threshold even with zero velocity`() {
        val density = 2f
        val dismissThresholdPx = SheetDragDismissThreshold.value * density
        val flickMinDragPx = SheetFlickMinDrag.value * density

        assertFalse(
            shouldDismissBottomSheetOnRelease(
                dragOffsetPx = dismissThresholdPx,
                velocityY = 0f,
                dismissThresholdPx = dismissThresholdPx,
                flickMinDragPx = flickMinDragPx,
            ),
        )
        assertTrue(
            shouldDismissBottomSheetOnRelease(
                dragOffsetPx = dismissThresholdPx + 1f,
                velocityY = 0f,
                dismissThresholdPx = dismissThresholdPx,
                flickMinDragPx = flickMinDragPx,
            ),
        )
    }

    @Test
    fun `shouldDismissBottomSheetOnRelease triggers on 650f flick past 18dp min drag`() {
        val density = 2f
        val dismissThresholdPx = SheetDragDismissThreshold.value * density
        val flickMinDragPx = SheetFlickMinDrag.value * density

        // Below 18.dp min drag: fast flick must not dismiss.
        assertFalse(
            shouldDismissBottomSheetOnRelease(
                dragOffsetPx = flickMinDragPx,
                velocityY = 900f,
                dismissThresholdPx = dismissThresholdPx,
                flickMinDragPx = flickMinDragPx,
            ),
        )

        // Past 18.dp min drag and > 650f velocity: dismisses cleanly.
        assertTrue(
            shouldDismissBottomSheetOnRelease(
                dragOffsetPx = flickMinDragPx + 1f,
                velocityY = 651f,
                dismissThresholdPx = dismissThresholdPx,
                flickMinDragPx = flickMinDragPx,
            ),
        )

        // At or below 650f velocity and below 84.dp drag: snaps back.
        assertFalse(
            shouldDismissBottomSheetOnRelease(
                dragOffsetPx = flickMinDragPx + 20f,
                velocityY = 650f,
                dismissThresholdPx = dismissThresholdPx,
                flickMinDragPx = flickMinDragPx,
            ),
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `OopsBottomSheetDragState settle invokes onRequestCancel past retuned thresholds`() = runTest {
        val frameClock = object : MonotonicFrameClock {
            private var frameTimeNanos = 0L
            override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
                delay(16L)
                frameTimeNanos += 16_000_000L
                return onFrame(frameTimeNanos)
            }
        }
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + frameClock)
        var cancelCount = 0
        val dragState = OopsBottomSheetDragState(
            morphProgress = Animatable(1f),
            dismissThresholdPx = 168f,
            flickMinDragPx = 36f,
            scope = scope,
            onRequestCancel = { cancelCount++ },
        )

        // Small drag below 84.dp (168px @2x) and slow velocity snaps back without dismissing.
        dragState.applyDragDelta(delta = 40f, isExiting = false)
        dragState.settle(velocityY = 400f, isExiting = false)
        advanceUntilIdle()
        assertEquals(0, cancelCount)
        assertEquals(0f, dragState.currentDragOffset(), 0.01f)

        // Fast flick (> 650f) past 18.dp (36px @2x) dismisses immediately.
        dragState.applyDragDelta(delta = 50f, isExiting = false)
        dragState.settle(velocityY = 700f, isExiting = false)
        advanceUntilIdle()
        assertEquals(1, cancelCount)

        // Drag past 84.dp (168px @2x) dismisses even with 0 velocity.
        dragState.applyDragDelta(delta = 175f, isExiting = false)
        dragState.settle(velocityY = 0f, isExiting = false)
        advanceUntilIdle()
        assertEquals(2, cancelCount)
    }
}
