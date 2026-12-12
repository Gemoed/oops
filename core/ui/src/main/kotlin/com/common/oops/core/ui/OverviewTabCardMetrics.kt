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
package com.common.oops.core.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Display-proportional card geometry for the horizontal tab switcher carousel, modeled after
 * system Recents / Overview card proportions across phones, foldables, tablets, and landscape.
 */
@Immutable
data class OverviewTabCardMetrics(
    val viewportWidth: Dp,
    val viewportHeight: Dp,
    val cardWidth: Dp,
    val cardHeight: Dp,
    val cornerRadius: Dp,
    val pageSpacing: Dp,
    val horizontalContentPadding: Dp,
)

private const val MIN_VIEWPORT_ASPECT_RATIO = 0.42f
private const val MAX_VIEWPORT_ASPECT_RATIO = 1.8f
private const val PORTRAIT_WIDTH_FRACTION = 0.61f
private const val PORTRAIT_MAX_WIDTH_FRACTION = 0.84f
private const val LANDSCAPE_HEIGHT_FRACTION = 0.72f
private const val LANDSCAPE_MAX_WIDTH_FRACTION = 0.62f
private const val PAGE_SPACING_FRACTION = 0.04f

/**
 * Computes [OverviewTabCardMetrics] from the current carousel container bounds ([availableWidth],
 * [availableHeight]) and device viewport proportions ([viewportWidth], [viewportHeight]).
 */
fun calculateOverviewTabCardMetrics(
    availableWidth: Dp,
    availableHeight: Dp,
    viewportWidth: Dp = availableWidth,
    viewportHeight: Dp = availableHeight,
    headerClearance: Dp = 52.dp,
): OverviewTabCardMetrics {
    val safeAvailableWidth = availableWidth.coerceAtLeast(1.dp)
    val safeAvailableHeight = availableHeight.coerceAtLeast(1.dp)
    val safeViewportWidth = viewportWidth.coerceAtLeast(1.dp)
    val safeViewportHeight = viewportHeight.coerceAtLeast(1.dp)

    val aspectRatio = (safeViewportWidth / safeViewportHeight)
        .coerceIn(MIN_VIEWPORT_ASPECT_RATIO, MAX_VIEWPORT_ASPECT_RATIO)
    val maxCardHeight = (safeAvailableHeight - headerClearance)
        .coerceAtLeast((safeAvailableHeight * 0.6f).coerceAtLeast(1.dp))

    val isPortrait = safeViewportWidth < safeViewportHeight
    var cardWidth: Dp
    var cardHeight: Dp

    if (isPortrait) {
        val targetWidth = safeAvailableWidth * PORTRAIT_WIDTH_FRACTION
        val targetHeight = targetWidth / aspectRatio
        if (targetHeight > maxCardHeight) {
            cardHeight = maxCardHeight
            cardWidth = (cardHeight * aspectRatio).coerceAtMost(safeAvailableWidth * PORTRAIT_MAX_WIDTH_FRACTION)
            cardHeight = cardWidth / aspectRatio
        } else {
            cardWidth = targetWidth
            cardHeight = targetHeight
        }
    } else {
        val targetHeight = maxCardHeight * LANDSCAPE_HEIGHT_FRACTION
        val targetWidth = targetHeight * aspectRatio
        val maxLandscapeWidth = safeAvailableWidth * LANDSCAPE_MAX_WIDTH_FRACTION
        if (targetWidth > maxLandscapeWidth) {
            cardWidth = maxLandscapeWidth
            cardHeight = (cardWidth / aspectRatio).coerceAtMost(maxCardHeight)
            cardWidth = cardHeight * aspectRatio
        } else {
            cardWidth = targetWidth
            cardHeight = targetHeight
        }
    }

    val horizontalScale = (cardWidth / safeViewportWidth).coerceIn(0.35f, 1f)
    val cornerRadius = (40.dp * horizontalScale).coerceIn(20.dp, 32.dp)
    val pageSpacing = (safeAvailableWidth * PAGE_SPACING_FRACTION).coerceIn(12.dp, 24.dp)
    val horizontalContentPadding = ((safeAvailableWidth - cardWidth) / 2f).coerceAtLeast(16.dp)

    return OverviewTabCardMetrics(
        viewportWidth = safeViewportWidth,
        viewportHeight = safeViewportHeight,
        cardWidth = cardWidth,
        cardHeight = cardHeight,
        cornerRadius = cornerRadius,
        pageSpacing = pageSpacing,
        horizontalContentPadding = horizontalContentPadding,
    )
}
