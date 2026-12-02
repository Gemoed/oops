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

import kotlin.math.roundToInt

/**
 * Pixel measurements for the floating bottom bar derived once per layout pass.
 */
internal data class FloatingBottomBarConstraints(
    val totalWidthPx: Int,
    val mediumButtonPx: Int,
    val innerButtonPx: Int,
    val innerInsetPx: Int,
    val gapPx: Int,
)

/**
 * Frame geometry and alpha metrics for interpolating between `BROWSER` (`0f`) and
 * `TWO_BUTTON_OVERVIEW` (`1f`) modes.
 */
internal data class SearchToSettingsMorphMetrics(
    val progress: Float,
    val expandedPillWidthPx: Int,
    val pillWidthPx: Int,
    val pillSurfaceAlpha: Float,
    val pillTextAlpha: Float,
    val tonalButtonSizePx: Int,
    val tonalButtonX: Int,
    val tonalButtonY: Int,
    val chevronAlpha: Float,
    val settingsAlpha: Float,
    val stackedButtonX: Int,
    val stackedButtonScale: Float,
    val stackedButtonAlpha: Float,
    val plusButtonX: Int,
)

/**
 * Computes pure frame metrics for [morphProgress] in `[0f, 1f]`.
 *
 * Guarantees that the expanding tonal button stays strictly enclosed inside the shrinking search
 * pill (`tonalButtonX + tonalButtonSizePx <= pillWidthPx`), the `+` button stays anchored at
 * `totalWidthPx - mediumButtonPx`, and the stacked preview button scales on its fixed horizontal axis.
 */
internal fun computeSearchToSettingsMorphMetrics(
    constraints: FloatingBottomBarConstraints,
    morphProgress: Float,
): SearchToSettingsMorphMetrics {
    val progress = morphProgress.coerceIn(0f, 1f)
    val safeTotalWidth = constraints.totalWidthPx.coerceAtLeast(0)
    val safeMedium = constraints.mediumButtonPx.coerceAtLeast(0)
    val safeInner = constraints.innerButtonPx.coerceIn(0, safeMedium)
    val safeInset = constraints.innerInsetPx.coerceIn(0, (safeMedium - safeInner) / 2)
    val safeGap = constraints.gapPx.coerceAtLeast(0)

    val expandedPillWidthPx = (safeTotalWidth - 2 * safeMedium - 2 * safeGap)
        .coerceAtLeast(safeMedium)
    val pillWidthPx = lerpInt(expandedPillWidthPx, safeMedium, progress)
        .coerceAtLeast(safeMedium)

    val tonalButtonSizePx = lerpInt(safeInner, safeMedium, progress)
        .coerceIn(0, pillWidthPx)
    val startTonalX = (expandedPillWidthPx - safeInset - safeInner).coerceAtLeast(0)
    val maxTonalX = (pillWidthPx - tonalButtonSizePx).coerceAtLeast(0)
    val tonalButtonX = lerpInt(startTonalX, 0, progress).coerceIn(0, maxTonalX)
    val maxTonalY = (safeMedium - tonalButtonSizePx).coerceAtLeast(0)
    val tonalButtonY = lerpInt(safeInset, 0, progress).coerceIn(0, maxTonalY)

    val stackedButtonX = (safeTotalWidth - 2 * safeMedium - safeGap).coerceAtLeast(0)
    val plusButtonX = (safeTotalWidth - safeMedium).coerceAtLeast(0)

    return SearchToSettingsMorphMetrics(
        progress = progress,
        expandedPillWidthPx = expandedPillWidthPx,
        pillWidthPx = pillWidthPx,
        pillSurfaceAlpha = morphPillSurfaceAlpha(progress),
        pillTextAlpha = morphPillTextAlpha(progress),
        tonalButtonSizePx = tonalButtonSizePx,
        tonalButtonX = tonalButtonX,
        tonalButtonY = tonalButtonY,
        chevronAlpha = morphChevronAlpha(progress),
        settingsAlpha = morphSettingsAlpha(progress),
        stackedButtonX = stackedButtonX,
        stackedButtonScale = morphStackedButtonScale(progress),
        stackedButtonAlpha = morphStackedButtonAlpha(progress),
        plusButtonX = plusButtonX,
    )
}

internal fun morphPillSurfaceAlpha(morphProgress: Float): Float = 1f - smoothStep(0.75f, 1f, morphProgress.coerceIn(0f, 1f))

internal fun morphPillTextAlpha(morphProgress: Float): Float = (1f - morphProgress.coerceIn(0f, 1f) * 2.8f).coerceIn(0f, 1f)

internal fun morphChevronAlpha(morphProgress: Float): Float = (1f - morphProgress.coerceIn(0f, 1f) * 2.2f).coerceIn(0f, 1f)

internal fun morphSettingsAlpha(morphProgress: Float): Float = ((morphProgress.coerceIn(0f, 1f) - 0.35f) / 0.55f).coerceIn(0f, 1f)

internal fun morphStackedButtonScale(morphProgress: Float): Float = (1f - morphProgress.coerceIn(0f, 1f) * 1.15f).coerceIn(0f, 1f)

internal fun morphStackedButtonAlpha(morphProgress: Float): Float = (1f - morphProgress.coerceIn(0f, 1f) * 1.35f).coerceIn(0f, 1f)

private fun lerpInt(start: Int, stop: Int, fraction: Float): Int = (start + (stop - start) * fraction).roundToInt()

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
