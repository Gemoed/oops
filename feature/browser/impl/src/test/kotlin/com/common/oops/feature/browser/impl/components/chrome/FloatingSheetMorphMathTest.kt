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

class FloatingSheetMorphMathTest {

    private fun baseConstraints(
        containerWidthPx: Int = 1096, // 1000 + 2*48
        containerHeightPx: Int = 2000,
        targetSheetHeightPx: Int = 1400,
        origin: FloatingSheetAnchorOrigin = FloatingSheetAnchorOrigin.CenterWidePlusButton,
    ) = FloatingSheetMorphConstraints(
        containerWidthPx = containerWidthPx,
        containerHeightPx = containerHeightPx,
        horizontalPaddingPx = 48, // 16dp @ 3x
        bottomMarginPx = 24, // 8dp @ 3x
        mediumButtonPx = 168, // 56dp @ 3x
        wideButtonPx = 216, // 72dp @ 3x
        innerButtonPx = 120, // 40dp @ 3x
        innerInsetPx = 24, // 8dp @ 3x
        gapPx = 24, // 8dp @ 3x
        sheetInnerPaddingPx = 48, // 16dp @ 3x
        targetSheetHeightPx = targetSheetHeightPx,
        origin = origin,
    )

    @Test
    fun `0f endpoint matches CenterWidePlusButton origin bounds`() {
        val constraints = baseConstraints(origin = FloatingSheetAnchorOrigin.CenterWidePlusButton)
        val metrics = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 0f,
            mode = FloatingSheetMorphMode.NewSearch,
            sheetCornerPx = 84f,
        )

        val expectedAnchorTop = 2000 - 24 - 168 // 1808
        val expectedCenterLeft = 48 + (1000 - 216) / 2 // 440
        assertEquals(0f, metrics.progress)
        assertEquals(expectedCenterLeft, metrics.sheetLeftPx)
        assertEquals(216, metrics.sheetWidthPx)
        assertEquals(168, metrics.sheetHeightPx)
        assertEquals(expectedAnchorTop, metrics.sheetTopPx)
        assertEquals(84f, metrics.sheetCornerRadiusPx)
        assertEquals(expectedCenterLeft, metrics.headerPillLeftPx)
        assertEquals(expectedAnchorTop, metrics.headerPillTopPx)
        assertEquals(216, metrics.headerPillWidthPx)
        assertEquals(0f, metrics.bodyContentAlpha)
        assertEquals(0f, metrics.trailingControlAlpha)
        assertEquals(1f, metrics.originPlusAlpha)
    }

    @Test
    fun `0f endpoint matches SearchPill expandedPillWidthPx origin bounds`() {
        val constraints = baseConstraints(origin = FloatingSheetAnchorOrigin.SearchPill)
        val metrics = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 0f,
            mode = FloatingSheetMorphMode.PageOptions,
            sheetCornerPx = 84f,
        )

        // totalBarWidth = 1096 - 96 = 1000; expandedPillWidth = 1000 - 2*168 - 2*24 = 616
        val expectedExpandedPillWidth = 616
        val expectedAnchorTop = 2000 - 24 - 168
        assertEquals(48, metrics.sheetLeftPx)
        assertEquals(expectedExpandedPillWidth, metrics.sheetWidthPx)
        assertEquals(168, metrics.sheetHeightPx)
        assertEquals(expectedAnchorTop, metrics.sheetTopPx)
        assertEquals(48, metrics.headerPillLeftPx)
        assertEquals(expectedAnchorTop, metrics.headerPillTopPx)
        assertEquals(expectedExpandedPillWidth, metrics.headerPillWidthPx)
        assertEquals(1f, metrics.originChevronAlpha)
        assertEquals(0f, metrics.pageActionsRevealAlpha)
    }

    @Test
    fun `1f endpoint matches full floating width and sheetTopPx bounds`() {
        val constraints = baseConstraints(
            targetSheetHeightPx = 1400,
            origin = FloatingSheetAnchorOrigin.SearchPill,
        )
        val metrics = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 1f,
            mode = FloatingSheetMorphMode.EditSearch,
            sheetCornerPx = 84f,
        )

        val expectedBottom = 2000 - 24 // 1976
        val expectedTop = expectedBottom - 1400 // 576
        val expectedFullWidth = 1096 - 2 * 48 // 1000
        assertEquals(1f, metrics.progress)
        assertEquals(48, metrics.sheetLeftPx)
        assertEquals(expectedFullWidth, metrics.sheetWidthPx)
        assertEquals(1400, metrics.sheetHeightPx)
        assertEquals(expectedTop, metrics.sheetTopPx)
        assertEquals(expectedBottom, metrics.sheetTopPx + metrics.sheetHeightPx)
        assertEquals(84f, metrics.sheetCornerRadiusPx)
        assertEquals(48 + 48, metrics.headerPillLeftPx)
        assertEquals(expectedTop + 48, metrics.headerPillTopPx)
        assertEquals(expectedFullWidth - 2 * 48, metrics.headerPillWidthPx)
        assertEquals(1f, metrics.bodyContentAlpha)
        assertEquals(1f, metrics.trailingControlAlpha)
        assertEquals(0f, metrics.originChevronAlpha)
        assertEquals(0f, metrics.originPlusAlpha)
        assertEquals(0f, metrics.originUrlCrossfadeOutAlpha)
    }

    @Test
    fun `CenterWidePlusButton expands symmetrically around container horizontal center`() {
        val constraints = baseConstraints(origin = FloatingSheetAnchorOrigin.CenterWidePlusButton)
        for (step in 0..100) {
            val metrics = computeFloatingSheetMorphMetrics(
                constraints = constraints,
                morphProgress = step / 100f,
                mode = FloatingSheetMorphMode.NewSearch,
                sheetCornerPx = 84f,
            )
            val leftMargin = metrics.sheetLeftPx
            val rightMargin = constraints.containerWidthPx - (metrics.sheetLeftPx + metrics.sheetWidthPx)
            assertTrue(
                kotlin.math.abs(leftMargin - rightMargin) <= 1,
                "Expected symmetric margins at step=$step, got left=$leftMargin right=$rightMargin",
            )
        }
    }

    @Test
    fun `header pill stays strictly contained inside sheet bounds across all widths and origins`() {
        val widths = listOf(420, 720, 1096, 1600, 2400)
        val origins = FloatingSheetAnchorOrigin.entries
        val modes = FloatingSheetMorphMode.entries

        for (width in widths) {
            for (origin in origins) {
                for (mode in modes) {
                    val constraints = baseConstraints(
                        containerWidthPx = width,
                        origin = origin,
                    )
                    for (step in 0..200) {
                        val progress = step / 200f
                        val metrics = computeFloatingSheetMorphMetrics(
                            constraints = constraints,
                            morphProgress = progress,
                            mode = mode,
                            sheetCornerPx = 84f,
                        )
                        assertTrue(
                            metrics.headerPillLeftPx >= metrics.sheetLeftPx,
                            "headerPillLeftPx escaped sheetLeftPx at w=$width origin=$origin p=$progress",
                        )
                        assertTrue(
                            metrics.headerPillLeftPx + metrics.headerPillWidthPx <=
                                metrics.sheetLeftPx + metrics.sheetWidthPx,
                            "headerPill escaped sheet right edge at w=$width origin=$origin p=$progress",
                        )
                        assertTrue(
                            metrics.headerPillTopPx >= metrics.sheetTopPx,
                            "headerPillTopPx escaped sheetTopPx at w=$width origin=$origin p=$progress",
                        )
                        assertTrue(
                            metrics.headerPillTopPx + constraints.mediumButtonPx <=
                                metrics.sheetTopPx + metrics.sheetHeightPx,
                            "headerPill escaped sheet bottom edge at w=$width origin=$origin p=$progress",
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `trailing control reveal is delayed until width nears completion`() {
        val constraints = baseConstraints(origin = FloatingSheetAnchorOrigin.SearchPill)

        val editEarly = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 0.80f,
            mode = FloatingSheetMorphMode.EditSearch,
            sheetCornerPx = 84f,
        )
        assertEquals(0f, editEarly.trailingControlAlpha)

        val editLate = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 0.92f,
            mode = FloatingSheetMorphMode.EditSearch,
            sheetCornerPx = 84f,
        )
        assertTrue(editLate.trailingControlAlpha in 0.45f..0.55f)

        val newEarly = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 0.80f,
            mode = FloatingSheetMorphMode.NewSearch,
            sheetCornerPx = 84f,
        )
        assertEquals(0f, newEarly.trailingControlAlpha)

        val newLate = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 0.91f,
            mode = FloatingSheetMorphMode.NewSearch,
            sheetCornerPx = 84f,
        )
        assertTrue(newLate.trailingControlAlpha in 0.45f..0.55f)
    }

    @Test
    fun `pageActionsRevealAlpha and bodyContentAlpha progress continuously in PageOptions`() {
        val constraints = baseConstraints(
            targetSheetHeightPx = 900,
            origin = FloatingSheetAnchorOrigin.SearchPill,
        )

        val start = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 0.10f,
            mode = FloatingSheetMorphMode.PageOptions,
            sheetCornerPx = 84f,
        )
        assertEquals(0f, start.pageActionsRevealAlpha)
        assertEquals(0f, start.bodyContentAlpha)

        val mid = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 0.55f,
            mode = FloatingSheetMorphMode.PageOptions,
            sheetCornerPx = 84f,
        )
        assertTrue(mid.pageActionsRevealAlpha in 0.5f..0.6f)
        assertTrue(mid.bodyContentAlpha in 0.45f..0.55f)
        assertEquals(0f, mid.originChevronAlpha)

        val settled = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 1f,
            mode = FloatingSheetMorphMode.PageOptions,
            sheetCornerPx = 84f,
        )
        assertEquals(1f, settled.pageActionsRevealAlpha)
        assertEquals(1f, settled.bodyContentAlpha)
        assertEquals(0f, settled.trailingControlAlpha)
    }

    @Test
    fun `narrow and extreme inputs clamp cleanly without negative dimensions`() {
        val ultraNarrow = baseConstraints(
            containerWidthPx = 280,
            containerHeightPx = 400,
            targetSheetHeightPx = 9999,
            origin = FloatingSheetAnchorOrigin.SearchPill,
        )
        val under = computeFloatingSheetMorphMetrics(
            constraints = ultraNarrow,
            morphProgress = -0.5f,
            mode = FloatingSheetMorphMode.NewSearch,
            sheetCornerPx = 84f,
        )
        assertEquals(0f, under.progress)
        assertTrue(under.sheetWidthPx > 0)
        assertTrue(under.sheetTopPx >= 0)

        val over = computeFloatingSheetMorphMetrics(
            constraints = ultraNarrow,
            morphProgress = 1.6f,
            mode = FloatingSheetMorphMode.NewSearch,
            sheetCornerPx = 84f,
        )
        assertEquals(1f, over.progress)
        assertTrue(over.sheetHeightPx <= ultraNarrow.containerHeightPx - ultraNarrow.bottomMarginPx)
        assertEquals(0, over.sheetTopPx)
    }

    @Test
    fun `targetBottomMarginPx lifts sheet from bar margin at 0f to symmetric resting margin at 1f`() {
        val constraints = baseConstraints(
            targetSheetHeightPx = 1200,
            origin = FloatingSheetAnchorOrigin.SearchPill,
        ).copy(
            horizontalPaddingPx = 36, // 12dp @ 3x
            bottomMarginPx = 24, // 8dp @ 3x
            targetBottomMarginPx = 36, // 12dp @ 3x
            sheetInnerPaddingPx = 36, // 12dp @ 3x
        )

        val start = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 0f,
            mode = FloatingSheetMorphMode.PageOptions,
            sheetCornerPx = 108f, // 36dp @ 3x
        )
        assertEquals(2000 - 24, start.sheetTopPx + start.sheetHeightPx)

        val end = computeFloatingSheetMorphMetrics(
            constraints = constraints,
            morphProgress = 1f,
            mode = FloatingSheetMorphMode.PageOptions,
            sheetCornerPx = 108f,
        )
        assertEquals(2000 - 36, end.sheetTopPx + end.sheetHeightPx)
        assertEquals(108f, end.sheetCornerRadiusPx)
        assertEquals(36 + 36, end.headerPillLeftPx)
        assertEquals(end.sheetTopPx + 36, end.headerPillTopPx)
    }
}
