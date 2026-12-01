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
package com.common.lore.feature.browser.impl.components.chrome

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FloatingBottomBarMorphMathTest {

    private val standardConstraints = FloatingBottomBarConstraints(
        totalWidthPx = 1000,
        mediumButtonPx = 168, // 56dp @ 3x
        innerButtonPx = 120, // 40dp @ 3x
        innerInsetPx = 24, // 8dp @ 3x
        gapPx = 24, // 8dp @ 3x
    )

    @Test
    fun `resting browser endpoint matches three-control geometry`() {
        val metrics = computeSearchToSettingsMorphMetrics(standardConstraints, morphProgress = 0f)

        val expectedExpandedWidth = 1000 - 2 * 168 - 2 * 24 // 616
        assertEquals(0f, metrics.progress)
        assertEquals(expectedExpandedWidth, metrics.expandedPillWidthPx)
        assertEquals(expectedExpandedWidth, metrics.pillWidthPx)
        assertEquals(1f, metrics.pillSurfaceAlpha)
        assertEquals(1f, metrics.pillTextAlpha)
        assertEquals(120, metrics.tonalButtonSizePx)
        assertEquals(expectedExpandedWidth - 24 - 120, metrics.tonalButtonX)
        assertEquals(24, metrics.tonalButtonY)
        assertEquals(1f, metrics.chevronAlpha)
        assertEquals(0f, metrics.settingsAlpha)
        assertEquals(1000 - 2 * 168 - 24, metrics.stackedButtonX)
        assertEquals(1f, metrics.stackedButtonScale)
        assertEquals(1f, metrics.stackedButtonAlpha)
        assertEquals(1000 - 168, metrics.plusButtonX)
    }

    @Test
    fun `resting overview endpoint matches two-button geometry`() {
        val metrics = computeSearchToSettingsMorphMetrics(standardConstraints, morphProgress = 1f)

        assertEquals(1f, metrics.progress)
        assertEquals(168, metrics.pillWidthPx)
        assertEquals(0f, metrics.pillSurfaceAlpha)
        assertEquals(0f, metrics.pillTextAlpha)
        assertEquals(168, metrics.tonalButtonSizePx)
        assertEquals(0, metrics.tonalButtonX)
        assertEquals(0, metrics.tonalButtonY)
        assertEquals(0f, metrics.chevronAlpha)
        assertEquals(1f, metrics.settingsAlpha)
        assertEquals(1000 - 2 * 168 - 24, metrics.stackedButtonX)
        assertEquals(0f, metrics.stackedButtonScale)
        assertEquals(0f, metrics.stackedButtonAlpha)
        assertEquals(1000 - 168, metrics.plusButtonX)
    }

    @Test
    fun `tonal button remains strictly contained inside shrinking pill across full range`() {
        val widths = listOf(420, 640, 1000, 1440, 2200)
        for (totalWidth in widths) {
            val constraints = standardConstraints.copy(totalWidthPx = totalWidth)
            for (step in 0..1000) {
                val progress = step / 1000f
                val metrics = computeSearchToSettingsMorphMetrics(constraints, progress)

                assertTrue(
                    metrics.tonalButtonX >= 0,
                    "tonalButtonX negative at width=$totalWidth p=$progress",
                )
                assertTrue(
                    metrics.tonalButtonX + metrics.tonalButtonSizePx <= metrics.pillWidthPx,
                    "tonal button escaped pill right edge at width=$totalWidth p=$progress: " +
                        "${metrics.tonalButtonX} + ${metrics.tonalButtonSizePx} > ${metrics.pillWidthPx}",
                )
                assertTrue(
                    metrics.tonalButtonY >= 0 &&
                        metrics.tonalButtonY + metrics.tonalButtonSizePx <= constraints.mediumButtonPx,
                    "tonal button escaped vertical bounds at width=$totalWidth p=$progress",
                )
            }
        }
    }

    @Test
    fun `plus button and stacked preview axis stay stationary across morph`() {
        val expectedPlusX = standardConstraints.totalWidthPx - standardConstraints.mediumButtonPx
        val expectedStackedX = standardConstraints.totalWidthPx -
            2 * standardConstraints.mediumButtonPx -
            standardConstraints.gapPx

        for (step in 0..100) {
            val metrics = computeSearchToSettingsMorphMetrics(standardConstraints, step / 100f)
            assertEquals(expectedPlusX, metrics.plusButtonX)
            assertEquals(expectedStackedX, metrics.stackedButtonX)
        }
    }

    @Test
    fun `narrow and wide widths clamp cleanly and out of bounds progress is clamped`() {
        val ultraNarrow = FloatingBottomBarConstraints(
            totalWidthPx = 300,
            mediumButtonPx = 168,
            innerButtonPx = 120,
            innerInsetPx = 24,
            gapPx = 24,
        )
        val narrowMetrics = computeSearchToSettingsMorphMetrics(ultraNarrow, morphProgress = -0.5f)
        assertEquals(0f, narrowMetrics.progress)
        assertEquals(168, narrowMetrics.expandedPillWidthPx)
        assertEquals(168, narrowMetrics.pillWidthPx)
        assertEquals(168 - 24 - 120, narrowMetrics.tonalButtonX)

        val wide = standardConstraints.copy(totalWidthPx = 2400)
        val wideOverMetrics = computeSearchToSettingsMorphMetrics(wide, morphProgress = 1.8f)
        assertEquals(1f, wideOverMetrics.progress)
        assertEquals(168, wideOverMetrics.pillWidthPx)
        assertEquals(2400 - 168, wideOverMetrics.plusButtonX)
    }

    @Test
    fun `text fades early before width compression and chevron exits before settings finishes`() {
        val earlyMid = computeSearchToSettingsMorphMetrics(standardConstraints, morphProgress = 0.4f)
        assertEquals(0f, earlyMid.pillTextAlpha)
        assertTrue(earlyMid.pillSurfaceAlpha > 0.9f)

        val mid = computeSearchToSettingsMorphMetrics(standardConstraints, morphProgress = 0.5f)
        assertEquals(0f, mid.chevronAlpha)
        assertTrue(mid.settingsAlpha in 0.1f..0.4f)
    }
}
