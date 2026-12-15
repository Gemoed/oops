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
package com.common.oops.feature.tabs.impl.components

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TabCardGestureThresholdsTest {

    @Test
    fun `computeTabCardGestureThresholds uses proportional ~25 percent card height and safe floor`() {
        val density = 3f
        val tallCardThresholds = computeTabCardGestureThresholds(
            cardHeightPx = 1200f,
            density = density,
        )
        assertEquals(1200f, tallCardThresholds.cardHeightPx, 0.01f)
        assertEquals(300f, tallCardThresholds.singleCloseDistancePx, 0.01f)
        assertEquals(84f, tallCardThresholds.flingMinDragPx, 0.01f)
        assertEquals(-850f, tallCardThresholds.flingVelocityThresholdPxPerSec, 0.01f)
        assertEquals(336f, tallCardThresholds.clearAllDistancePx, 0.01f)
        assertEquals(0.30f, tallCardThresholds.pagerSnapPositionalThreshold, 0.001f)

        val compactCardThresholds = computeTabCardGestureThresholds(
            cardHeightPx = 200f,
            density = density,
        )
        assertEquals(72f * density, compactCardThresholds.singleCloseDistancePx, 0.01f)
        assertEquals(88f * density, compactCardThresholds.clearAllDistancePx, 0.01f)
    }

    @Test
    fun `shouldDismissTabOnRelease triggers past distance threshold regardless of low velocity`() {
        val thresholds = computeTabCardGestureThresholds(cardHeightPx = 1000f, density = 2f)

        assertFalse(shouldDismissTabOnRelease(trackedY = -249f, velocityY = 0f, thresholds = thresholds))
        assertTrue(shouldDismissTabOnRelease(trackedY = -250f, velocityY = 0f, thresholds = thresholds))
        assertTrue(shouldDismissTabOnRelease(trackedY = -300f, velocityY = 120f, thresholds = thresholds))
    }

    @Test
    fun `shouldDismissTabOnRelease triggers on upward flick only after flingMinDragPx`() {
        val thresholds = computeTabCardGestureThresholds(cardHeightPx = 1000f, density = 2f)

        // Fast flick with insufficient upward travel must not dismiss accidentally.
        assertFalse(shouldDismissTabOnRelease(trackedY = -40f, velocityY = -1200f, thresholds = thresholds))

        // Crossing flingMinDragPx (28.dp * 2 = 56f) with velocity <= -850f dismisses cleanly.
        assertTrue(shouldDismissTabOnRelease(trackedY = -56f, velocityY = -850f, thresholds = thresholds))
        assertTrue(shouldDismissTabOnRelease(trackedY = -75f, velocityY = -1100f, thresholds = thresholds))

        // Slow release past flingMinDragPx but below distance threshold snaps back.
        assertFalse(shouldDismissTabOnRelease(trackedY = -120f, velocityY = -400f, thresholds = thresholds))
    }

    @Test
    fun `shouldDismissAllOnGatherRelease triggers at or above clearAllDistancePx`() {
        val thresholds = computeTabCardGestureThresholds(cardHeightPx = 1000f, density = 2f)

        assertFalse(shouldDismissAllOnGatherRelease(gatherDragY = -279f, thresholds = thresholds))
        assertTrue(shouldDismissAllOnGatherRelease(gatherDragY = -280f, thresholds = thresholds))
        assertTrue(shouldDismissAllOnGatherRelease(gatherDragY = -360f, thresholds = thresholds))
    }
}
