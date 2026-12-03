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
    val wideButtonPx: Int,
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
    val pillX: Int,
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
    val plusButtonWidthPx: Int,
)

/**
 * Computes pure frame metrics for [morphProgress] in `[0f, 1f]`.
 *
 * - The search pill translates to the horizontal center while shrinking to
 *   [FloatingBottomBarConstraints.wideButtonPx] and fading beneath the `+` button.
 * - The `+` button moves from the far right to the horizontal center on top of the shrinking
 *   search pill while expanding from `mediumButtonPx` to `wideButtonPx`.
 * - The stacked preview button slides right into the vacated far-right `+` slot while its card
 *   content collapses into its center and the Settings gear appears at its core.
 */
internal fun computeSearchToSettingsMorphMetrics(
    constraints: FloatingBottomBarConstraints,
    morphProgress: Float,
): SearchToSettingsMorphMetrics {
    val progress = morphProgress.coerceIn(0f, 1f)
    val safeTotalWidth = constraints.totalWidthPx.coerceAtLeast(0)
    val safeMedium = constraints.mediumButtonPx.coerceAtLeast(0)
    val safeWide = constraints.wideButtonPx.coerceAtLeast(safeMedium)
        .coerceAtMost(safeTotalWidth.coerceAtLeast(safeMedium))
    val safeInner = constraints.innerButtonPx.coerceIn(0, safeMedium)
    val safeInset = constraints.innerInsetPx.coerceIn(0, (safeMedium - safeInner) / 2)
    val safeGap = constraints.gapPx.coerceAtLeast(0)

    val expandedPillWidthPx = (safeTotalWidth - 2 * safeMedium - 2 * safeGap)
        .coerceAtLeast(safeWide)
    val centerX = ((safeTotalWidth - safeWide) / 2f).roundToInt().coerceAtLeast(0)

    val pillWidthPx = lerpInt(expandedPillWidthPx, safeWide, progress)
        .coerceIn(safeWide, safeTotalWidth.coerceAtLeast(safeWide))
    val pillX = lerpInt(0, centerX, progress)
        .coerceIn(0, (safeTotalWidth - pillWidthPx).coerceAtLeast(0))

    val insetShrinkProgress = smoothStep(0f, 0.45f, progress)
    val tonalButtonSizePx = lerpInt(safeInner, 0, insetShrinkProgress)
        .coerceIn(0, pillWidthPx)
    val maxTonalX = (pillX + pillWidthPx - tonalButtonSizePx).coerceAtLeast(pillX)
    val tonalButtonX = (pillX + pillWidthPx - safeInset - tonalButtonSizePx)
        .coerceIn(pillX, maxTonalX)
    val tonalButtonY = ((safeMedium - tonalButtonSizePx) / 2f)
        .roundToInt()
        .coerceIn(0, (safeMedium - tonalButtonSizePx).coerceAtLeast(0))

    val plusStartX = (safeTotalWidth - safeMedium).coerceAtLeast(0)
    val plusButtonWidthPx = lerpInt(safeMedium, safeWide, progress)
        .coerceIn(0, safeTotalWidth.coerceAtLeast(safeMedium))
    val plusButtonX = lerpInt(plusStartX, centerX, progress)
        .coerceIn(0, (safeTotalWidth - plusButtonWidthPx).coerceAtLeast(0))

    val stackedStartX = (safeTotalWidth - 2 * safeMedium - safeGap).coerceAtLeast(0)
    val stackedButtonX = lerpInt(stackedStartX, plusStartX, progress)

    return SearchToSettingsMorphMetrics(
        progress = progress,
        expandedPillWidthPx = expandedPillWidthPx,
        pillX = pillX,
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
        plusButtonWidthPx = plusButtonWidthPx,
    )
}

internal fun morphPillSurfaceAlpha(morphProgress: Float): Float = 1f - smoothStep(0.55f, 0.95f, morphProgress.coerceIn(0f, 1f))

internal fun morphPillTextAlpha(morphProgress: Float): Float = (1f - morphProgress.coerceIn(0f, 1f) * 2.8f).coerceIn(0f, 1f)

internal fun morphChevronAlpha(morphProgress: Float): Float = (1f - morphProgress.coerceIn(0f, 1f) * 2.8f).coerceIn(0f, 1f)

internal fun morphSettingsAlpha(morphProgress: Float): Float = smoothStep(0.35f, 0.90f, morphProgress.coerceIn(0f, 1f))

internal fun morphStackedButtonScale(morphProgress: Float): Float = 1f - smoothStep(0f, 0.55f, morphProgress.coerceIn(0f, 1f))

internal fun morphStackedButtonAlpha(morphProgress: Float): Float = 1f - smoothStep(0.05f, 0.45f, morphProgress.coerceIn(0f, 1f))

private fun lerpInt(start: Int, stop: Int, fraction: Float): Int = (start + (stop - start) * fraction).roundToInt()

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
