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
package com.common.oops.feature.browser.impl.components.chrome

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FloatingBottomBarMorphMathTest {

    private val standardConstraints = FloatingBottomBarConstraints(
        totalWidthPx = 1000,
        mediumButtonPx = 168, // 56dp @ 3x
        wideButtonPx = 216, // 72dp @ 3x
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
        assertEquals(0, metrics.pillX)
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
        assertEquals(168, metrics.plusButtonWidthPx)
    }

    @Test
    fun `resting overview endpoint matches centered wide plus and right settings geometry`() {
        val metrics = computeSearchToSettingsMorphMetrics(standardConstraints, morphProgress = 1f)

        val expectedCenterX = (1000 - 216) / 2 // 392
        assertEquals(1f, metrics.progress)
        assertEquals(expectedCenterX, metrics.pillX)
        assertEquals(216, metrics.pillWidthPx)
        assertEquals(0f, metrics.pillSurfaceAlpha)
        assertEquals(0f, metrics.pillTextAlpha)
        assertEquals(0, metrics.tonalButtonSizePx)
        assertEquals(0f, metrics.chevronAlpha)
        assertEquals(1f, metrics.settingsAlpha)
        assertEquals(1000 - 168, metrics.stackedButtonX)
        assertEquals(0f, metrics.stackedButtonScale)
        assertEquals(0f, metrics.stackedButtonAlpha)
        assertEquals(expectedCenterX, metrics.plusButtonX)
        assertEquals(216, metrics.plusButtonWidthPx)
    }

    @Test
    fun `inset chevron stays strictly contained inside shrinking pill across full range`() {
        val widths = listOf(420, 640, 1000, 1440, 2200)
        for (totalWidth in widths) {
            val constraints = standardConstraints.copy(totalWidthPx = totalWidth)
            for (step in 0..1000) {
                val progress = step / 1000f
                val metrics = computeSearchToSettingsMorphMetrics(constraints, progress)

                assertTrue(
                    metrics.pillX >= 0 && metrics.pillX + metrics.pillWidthPx <= totalWidth,
                    "pill escaped bar bounds at width=$totalWidth p=$progress",
                )
                assertTrue(
                    metrics.tonalButtonX >= metrics.pillX,
                    "tonalButtonX escaped pill left edge at width=$totalWidth p=$progress",
                )
                assertTrue(
                    metrics.tonalButtonX + metrics.tonalButtonSizePx <= metrics.pillX + metrics.pillWidthPx,
                    "tonal button escaped pill right edge at width=$totalWidth p=$progress",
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
    fun `search pill shrinks to center under wide plus while stacked moves right and reveals settings`() {
        val stackedStartX = standardConstraints.totalWidthPx -
            2 * standardConstraints.mediumButtonPx -
            standardConstraints.gapPx
        val plusStartX = standardConstraints.totalWidthPx - standardConstraints.mediumButtonPx
        val centerX = (standardConstraints.totalWidthPx - standardConstraints.wideButtonPx) / 2

        val mid = computeSearchToSettingsMorphMetrics(standardConstraints, morphProgress = 0.5f)
        assertTrue(mid.pillX in 1..<centerX)
        assertTrue(mid.pillWidthPx in (standardConstraints.wideButtonPx + 1)..<mid.expandedPillWidthPx)
        assertTrue(mid.pillSurfaceAlpha > 0.9f)
        assertTrue(mid.plusButtonX in (centerX + 1)..<plusStartX)
        assertTrue(mid.plusButtonWidthPx in (standardConstraints.mediumButtonPx + 1)..<standardConstraints.wideButtonPx)
        assertTrue(mid.stackedButtonX in (stackedStartX + 1)..<plusStartX)
        assertEquals(0f, mid.stackedButtonAlpha)
        assertTrue(mid.stackedButtonScale < 0.1f)
        assertTrue(mid.settingsAlpha in 0.1f..0.4f)

        val widths = listOf(640, 1000, 1440, 2200)
        for (totalWidth in widths) {
            val constraints = standardConstraints.copy(totalWidthPx = totalWidth)
            for (step in 0..100) {
                val metrics = computeSearchToSettingsMorphMetrics(constraints, step / 100f)
                assertTrue(metrics.plusButtonX >= 0)
                assertTrue(metrics.plusButtonX + metrics.plusButtonWidthPx <= totalWidth)
                assertTrue(metrics.stackedButtonX >= 0)
                assertTrue(metrics.stackedButtonX + constraints.mediumButtonPx <= totalWidth)
            }
            val settled = computeSearchToSettingsMorphMetrics(constraints, 1f)
            assertTrue(
                settled.plusButtonX + settled.plusButtonWidthPx + constraints.gapPx <= settled.stackedButtonX,
                "centered plus button overlapped right settings button at width=$totalWidth",
            )
        }
    }

    @Test
    fun `narrow and wide widths clamp cleanly and out of bounds progress is clamped`() {
        val ultraNarrow = FloatingBottomBarConstraints(
            totalWidthPx = 300,
            mediumButtonPx = 168,
            wideButtonPx = 216,
            innerButtonPx = 120,
            innerInsetPx = 24,
            gapPx = 24,
        )
        val narrowMetrics = computeSearchToSettingsMorphMetrics(ultraNarrow, morphProgress = -0.5f)
        assertEquals(0f, narrowMetrics.progress)
        assertEquals(216, narrowMetrics.expandedPillWidthPx)
        assertEquals(216, narrowMetrics.pillWidthPx)
        assertEquals(216 - 24 - 120, narrowMetrics.tonalButtonX)
        assertEquals(168, narrowMetrics.plusButtonWidthPx)

        val wide = standardConstraints.copy(totalWidthPx = 2400)
        val wideOverMetrics = computeSearchToSettingsMorphMetrics(wide, morphProgress = 1.8f)
        assertEquals(1f, wideOverMetrics.progress)
        assertEquals((2400 - 216) / 2, wideOverMetrics.pillX)
        assertEquals(216, wideOverMetrics.pillWidthPx)
        assertEquals((2400 - 216) / 2, wideOverMetrics.plusButtonX)
        assertEquals(216, wideOverMetrics.plusButtonWidthPx)
        assertEquals(2400 - 168, wideOverMetrics.stackedButtonX)
    }

    @Test
    fun `text and chevron fade early while pill surface fades as plus settles on top`() {
        val earlyMid = computeSearchToSettingsMorphMetrics(standardConstraints, morphProgress = 0.4f)
        assertEquals(0f, earlyMid.pillTextAlpha)
        assertEquals(0f, earlyMid.chevronAlpha)
        assertTrue(earlyMid.pillSurfaceAlpha > 0.9f)

        val late = computeSearchToSettingsMorphMetrics(standardConstraints, morphProgress = 0.8f)
        assertTrue(late.pillSurfaceAlpha in 0.1f..0.4f)
        assertTrue(late.settingsAlpha > 0.8f)
    }
}
