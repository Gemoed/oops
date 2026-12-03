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
 * Originating bottom-bar control bounds from which a floating sheet expands and into which it
 * collapses.
 */
internal enum class FloatingSheetAnchorOrigin {
    CenterWidePlusButton,
    SearchPill,
}

/**
 * Target floating sheet configuration and header/body transition mode.
 */
internal enum class FloatingSheetMorphMode {
    PageOptions,
    EditSearch,
    NewSearch,
}

/**
 * Pixel measurements for computing origin-anchored floating sheet morph frames once per layout
 * pass inside the overlay container.
 */
internal data class FloatingSheetMorphConstraints(
    val containerWidthPx: Int,
    val containerHeightPx: Int,
    val horizontalPaddingPx: Int,
    val bottomMarginPx: Int,
    val mediumButtonPx: Int,
    val innerButtonPx: Int,
    val innerInsetPx: Int,
    val gapPx: Int,
    val sheetInnerPaddingPx: Int,
    val targetSheetHeightPx: Int,
    val origin: FloatingSheetAnchorOrigin,
    val targetBottomMarginPx: Int = bottomMarginPx,
    val wideButtonPx: Int = mediumButtonPx,
)

/**
 * Pure frame geometry and alpha metrics for interpolating between the collapsed bottom-bar anchor
 * (`progress = 0f`) and the resting floating sheet (`progress = 1f`).
 */
internal data class FloatingSheetMorphMetrics(
    val progress: Float,
    val sheetLeftPx: Int,
    val sheetWidthPx: Int,
    val sheetHeightPx: Int,
    val sheetTopPx: Int,
    val sheetCornerRadiusPx: Float,
    val headerPillLeftPx: Int,
    val headerPillTopPx: Int,
    val headerPillWidthPx: Int,
    val bodyContentAlpha: Float,
    val trailingControlAlpha: Float,
    val pageActionsRevealAlpha: Float,
    val originChevronAlpha: Float,
    val originPlusAlpha: Float,
    val originUrlCrossfadeOutAlpha: Float,
)

/**
 * Computes pure frame metrics for [morphProgress] in `[0f, 1f]`.
 *
 * Guarantees that:
 * - At `0f`, `(sheetLeftPx, sheetTopPx, sheetWidthPx, sheetHeightPx)` and the rising header pill
 *   match the originating `CenterWidePlusButton` or `SearchPill` footprint pixel-for-pixel.
 * - At `1f`, the floating sheet spans `containerWidthPx - 2 * horizontalPaddingPx` with bottom edge
 *   anchored at `containerHeightPx - bottomMarginPx`, and the header pill spans
 *   `fullSheetWidthPx - 2 * sheetInnerPaddingPx`.
 * - Across all intermediate values, the header pill stays strictly contained horizontally inside
 *   `[sheetLeftPx, sheetLeftPx + sheetWidthPx]` and vertically inside
 *   `[sheetTopPx, sheetTopPx + sheetHeightPx]`.
 */
internal fun computeFloatingSheetMorphMetrics(
    constraints: FloatingSheetMorphConstraints,
    morphProgress: Float,
    mode: FloatingSheetMorphMode,
    sheetCornerPx: Float,
): FloatingSheetMorphMetrics {
    val progress = morphProgress.coerceIn(0f, 1f)
    val safeContainerWidth = constraints.containerWidthPx.coerceAtLeast(0)
    val safeContainerHeight = constraints.containerHeightPx.coerceAtLeast(0)
    val safeHorizontalPadding = constraints.horizontalPaddingPx
        .coerceIn(0, safeContainerWidth / 2)
    val safeBottomMargin = constraints.bottomMarginPx
        .coerceIn(0, safeContainerHeight)
    val safeTargetBottomMargin = constraints.targetBottomMarginPx
        .coerceIn(0, safeContainerHeight)
    val maxBarWidth = (safeContainerWidth - 2 * safeHorizontalPadding).coerceAtLeast(0)
    val safeMedium = constraints.mediumButtonPx.coerceIn(0, maxBarWidth.coerceAtLeast(0))
        .coerceAtMost(safeContainerHeight)
    val safeInner = constraints.innerButtonPx.coerceIn(0, safeMedium)
    val safeInset = constraints.innerInsetPx.coerceIn(0, (safeMedium - safeInner) / 2)
    val safeGap = constraints.gapPx.coerceAtLeast(0)

    val fullSheetWidthPx = maxBarWidth.coerceAtLeast(safeMedium)
    val safeWide = constraints.wideButtonPx.coerceIn(safeMedium, fullSheetWidthPx)
    val safeSheetInnerPadding = constraints.sheetInnerPaddingPx
        .coerceIn(0, fullSheetWidthPx / 2)

    val expandedPillWidthPx = (maxBarWidth - 2 * safeMedium - 2 * safeGap)
        .coerceIn(safeMedium.coerceAtMost(fullSheetWidthPx), fullSheetWidthPx)

    val originWidthPx = when (constraints.origin) {
        FloatingSheetAnchorOrigin.CenterWidePlusButton -> safeWide
        FloatingSheetAnchorOrigin.SearchPill -> expandedPillWidthPx
    }

    val currentBottomMarginPx = lerpInt(safeBottomMargin, safeTargetBottomMargin, progress)
        .coerceIn(0, safeContainerHeight)
    val bottomAnchorBottomPx = (safeContainerHeight - currentBottomMarginPx).coerceAtLeast(safeMedium)
        .coerceAtMost(safeContainerHeight)
    val bottomAnchorTopPx = (bottomAnchorBottomPx - safeMedium).coerceAtLeast(0)
    val maxSheetHeightPx = bottomAnchorBottomPx.coerceAtLeast(safeMedium)
    val clampedTargetSheetHeightPx = constraints.targetSheetHeightPx
        .coerceIn(safeMedium, maxSheetHeightPx)

    val widthProgress = easeOutQuad(progress)
    val heightProgress = progress

    val sheetWidthPx = lerpInt(originWidthPx, fullSheetWidthPx, widthProgress)
        .coerceIn(originWidthPx, fullSheetWidthPx)
    val sheetLeftPx = when (constraints.origin) {
        FloatingSheetAnchorOrigin.CenterWidePlusButton ->
            (safeHorizontalPadding + ((fullSheetWidthPx - sheetWidthPx) / 2f).roundToInt())
                .coerceIn(safeHorizontalPadding, safeHorizontalPadding + fullSheetWidthPx - sheetWidthPx)

        FloatingSheetAnchorOrigin.SearchPill -> safeHorizontalPadding
    }
    val sheetHeightPx = lerpInt(safeMedium, clampedTargetSheetHeightPx, heightProgress)
        .coerceIn(safeMedium, clampedTargetSheetHeightPx)
    val sheetTopPx = (bottomAnchorBottomPx - sheetHeightPx).coerceAtLeast(0)

    val startCornerPx = safeMedium / 2f
    val sheetCornerRadiusPx = lerpFloat(startCornerPx, sheetCornerPx.coerceAtLeast(0f), progress)

    // Ease inset in proportionally with width expansion while guaranteeing containment at every step.
    val currentHorizontalInset = lerpInt(0, safeSheetInnerPadding, progress)
        .coerceIn(0, sheetWidthPx / 2)
    val headerPillLeftPx = sheetLeftPx + currentHorizontalInset
    val headerPillWidthPx = (sheetWidthPx - 2 * currentHorizontalInset)
        .coerceAtLeast(0)

    val targetHeaderPillTopPx = (sheetTopPx + safeSheetInnerPadding)
        .coerceIn(sheetTopPx, (bottomAnchorBottomPx - safeMedium).coerceAtLeast(sheetTopPx))
    val rawHeaderPillTopPx = lerpInt(bottomAnchorTopPx, targetHeaderPillTopPx, progress)
    val maxHeaderPillTopPx = (sheetTopPx + sheetHeightPx - safeMedium).coerceAtLeast(sheetTopPx)
    val headerPillTopPx = rawHeaderPillTopPx.coerceIn(sheetTopPx, maxHeaderPillTopPx)

    val bodyContentAlpha = when (mode) {
        FloatingSheetMorphMode.PageOptions -> smoothStep(0.15f, 0.95f, progress)

        FloatingSheetMorphMode.EditSearch,
        FloatingSheetMorphMode.NewSearch,
        -> smoothStep(0.28f, 0.98f, progress)
    }

    val trailingControlAlpha = when (mode) {
        FloatingSheetMorphMode.PageOptions -> 0f
        FloatingSheetMorphMode.EditSearch -> ((progress - 0.84f) / 0.16f).coerceIn(0f, 1f)
        FloatingSheetMorphMode.NewSearch -> ((progress - 0.82f) / 0.18f).coerceIn(0f, 1f)
    }

    val pageActionsRevealAlpha = when (mode) {
        FloatingSheetMorphMode.PageOptions -> smoothStep(0.18f, 0.88f, progress)

        FloatingSheetMorphMode.EditSearch,
        FloatingSheetMorphMode.NewSearch,
        -> 0f
    }

    val originChevronAlpha = 1f - smoothStep(0f, 0.34f, progress)
    val originPlusAlpha = 1f - smoothStep(0f, 0.36f, progress)
    val originUrlCrossfadeOutAlpha = 1f - smoothStep(0f, 0.38f, progress)

    return FloatingSheetMorphMetrics(
        progress = progress,
        sheetLeftPx = sheetLeftPx,
        sheetWidthPx = sheetWidthPx,
        sheetHeightPx = sheetHeightPx,
        sheetTopPx = sheetTopPx,
        sheetCornerRadiusPx = sheetCornerRadiusPx,
        headerPillLeftPx = headerPillLeftPx,
        headerPillTopPx = headerPillTopPx,
        headerPillWidthPx = headerPillWidthPx,
        bodyContentAlpha = bodyContentAlpha,
        trailingControlAlpha = trailingControlAlpha,
        pageActionsRevealAlpha = pageActionsRevealAlpha,
        originChevronAlpha = originChevronAlpha,
        originPlusAlpha = originPlusAlpha,
        originUrlCrossfadeOutAlpha = originUrlCrossfadeOutAlpha,
    )
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun easeOutQuad(t: Float): Float {
    val inv = 1f - t
    return 1f - inv * inv
}

private fun lerpInt(start: Int, stop: Int, fraction: Float): Int = (start + (stop - start) * fraction).roundToInt()

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction
