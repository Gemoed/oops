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
package com.common.lore.core.ui

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OverviewTabCardMetricsTest {

    @Test
    fun portraitPhone_preservesScreenAspectRatioAndLeavesNeighborPeekPadding() {
        val metrics = calculateOverviewTabCardMetrics(
            availableWidth = 412.dp,
            availableHeight = 760.dp,
            viewportWidth = 412.dp,
            viewportHeight = 915.dp,
        )

        val viewportRatio = 412f / 915f
        val cardRatio = metrics.cardWidth / metrics.cardHeight
        assertThat(cardRatio).isWithin(0.02f).of(viewportRatio)
        assertThat(metrics.cardWidth).isLessThan(metrics.availableOrViewportWidth())
        assertThat(metrics.cardHeight).isAtMost(708.dp)
        assertThat(metrics.cornerRadius).isAtLeast(20.dp)
        assertThat(metrics.cornerRadius).isAtMost(32.dp)
        assertThat(metrics.horizontalContentPadding).isGreaterThan(metrics.pageSpacing)
    }

    @Test
    fun landscapePhone_sizesByHeightWithoutVerticalClipping() {
        val metrics = calculateOverviewTabCardMetrics(
            availableWidth = 891.dp,
            availableHeight = 320.dp,
            viewportWidth = 891.dp,
            viewportHeight = 411.dp,
        )

        assertThat(metrics.cardHeight).isAtMost(320.dp - 52.dp)
        assertThat(metrics.cardWidth).isGreaterThan(metrics.cardHeight)
        assertThat(metrics.cardWidth).isAtMost(891.dp * 0.62f)
        assertThat(metrics.cornerRadius).isAtLeast(20.dp)
        assertThat(metrics.cornerRadius).isAtMost(32.dp)
    }

    @Test
    fun foldableUnfolded_scalesProportionallyWithinBounds() {
        val metrics = calculateOverviewTabCardMetrics(
            availableWidth = 673.dp,
            availableHeight = 720.dp,
            viewportWidth = 673.dp,
            viewportHeight = 841.dp,
        )

        val expectedRatio = 673f / 841f
        assertThat(metrics.cardWidth / metrics.cardHeight).isWithin(0.02f).of(expectedRatio)
        assertThat(metrics.cardHeight).isAtMost(720.dp - 52.dp)
        assertThat(metrics.horizontalContentPadding).isGreaterThan(40.dp)
    }

    @Test
    fun tabletLandscape_fitsComfortablyInsideAvailableBounds() {
        val metrics = calculateOverviewTabCardMetrics(
            availableWidth = 1280.dp,
            availableHeight = 700.dp,
            viewportWidth = 1280.dp,
            viewportHeight = 800.dp,
        )

        assertThat(metrics.cardWidth / metrics.cardHeight).isWithin(0.02f).of(1280f / 800f)
        assertThat(metrics.cardHeight).isAtMost(700.dp - 52.dp)
        assertThat(metrics.cardWidth).isAtMost(1280.dp * 0.62f)
        assertThat(metrics.pageSpacing).isAtMost(24.dp)
    }

    @Test
    fun extremeSplitScreen_clampsSafelyWithoutZeroOrNegativeDimensions() {
        val metrics = calculateOverviewTabCardMetrics(
            availableWidth = 320.dp,
            availableHeight = 240.dp,
            viewportWidth = 320.dp,
            viewportHeight = 900.dp,
        )

        assertThat(metrics.cardWidth).isGreaterThan(0.dp)
        assertThat(metrics.cardHeight).isGreaterThan(0.dp)
        assertThat(metrics.cardHeight).isLessThan(240.dp)
        assertThat(metrics.horizontalContentPadding).isAtLeast(16.dp)
    }

    private fun OverviewTabCardMetrics.availableOrViewportWidth() = viewportWidth
}
