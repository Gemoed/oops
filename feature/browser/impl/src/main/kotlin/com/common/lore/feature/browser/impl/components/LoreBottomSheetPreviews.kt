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
package com.common.lore.feature.browser.impl.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.browser.impl.components.chrome.FloatingBarHorizontalPadding
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetMorphConstraints
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetMorphMetrics
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetMorphMode
import com.common.lore.feature.browser.impl.components.chrome.TranslucentSurfaceTokens
import com.common.lore.feature.browser.impl.components.chrome.computeFloatingSheetMorphMetrics
import com.common.lore.feature.browser.impl.components.chrome.rememberLucentFrostGrainBrush
import com.common.lore.feature.browser.impl.components.chrome.translucentSurfaceOverlay
import kotlin.math.roundToInt

@Composable
internal fun FloatingBottomSheetPreviewShell(
    modifier: Modifier,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color?,
    scrimColor: Color,
    fillMaxHeightFraction: Float?,
    anchorOrigin: FloatingSheetAnchorOrigin,
    morphMode: FloatingSheetMorphMode,
    shape: Shape,
    sheetInnerPadding: Dp,
    sheetHeaderBodyGap: Dp,
    mediumButtonPx: Int,
    wideButtonPx: Int,
    innerButtonPx: Int,
    innerInsetPx: Int,
    horizontalPaddingPx: Int,
    bottomMarginPx: Int,
    gapPx: Int,
    sheetInnerPaddingPx: Int,
    sheetCornerPx: Float,
    headerContent: (@Composable (metricsProvider: () -> FloatingSheetMorphMetrics) -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val resolvedShape = if (shape == MaterialTheme.shapes.extraLarge) {
        RoundedCornerShape(LoreFloatingSheetCornerRadius)
    } else {
        shape
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(scrimColor)
            .padding(
                start = FloatingBarHorizontalPadding,
                end = FloatingBarHorizontalPadding,
                bottom = LoreFloatingSheetRestingBottomMargin,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val widthPx = with(density) { maxWidth.roundToPx() }
        val heightPx = with(density) { maxHeight.roundToPx() }
        val targetHeightPx = if (fillMaxHeightFraction != null) {
            (heightPx * fillMaxHeightFraction).roundToInt()
        } else {
            (heightPx * 0.45f).roundToInt()
        }
        val metrics = computeFloatingSheetMorphMetrics(
            constraints = FloatingSheetMorphConstraints(
                containerWidthPx = widthPx + 2 * horizontalPaddingPx,
                containerHeightPx = heightPx + bottomMarginPx,
                horizontalPaddingPx = horizontalPaddingPx,
                bottomMarginPx = bottomMarginPx,
                mediumButtonPx = mediumButtonPx,
                wideButtonPx = wideButtonPx,
                innerButtonPx = innerButtonPx,
                innerInsetPx = innerInsetPx,
                gapPx = gapPx,
                sheetInnerPaddingPx = sheetInnerPaddingPx,
                targetSheetHeightPx = targetHeightPx,
                origin = anchorOrigin,
            ),
            morphProgress = 1f,
            mode = morphMode,
            sheetCornerPx = sheetCornerPx,
        )
        val isDarkSheet = containerColor.luminance() < 0.5f
        val translucentContainerColor = containerColor.copy(
            alpha = containerColor.alpha * TranslucentSurfaceTokens.floatingSheetAlpha(isDarkSheet),
        )
        val frostGrainBrush = rememberLucentFrostGrainBrush()
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (fillMaxHeightFraction != null) {
                        Modifier.height(with(density) { targetHeightPx.toDp() })
                    } else {
                        Modifier
                    },
                )
                .clip(resolvedShape)
                .translucentSurfaceOverlay(
                    shape = resolvedShape,
                    isDarkSurface = isDarkSheet,
                    borderColor = borderColor ?: Color.Transparent,
                    frostVeilScale = 0.85f,
                    frostGrainBrush = frostGrainBrush,
                ),
            shape = resolvedShape,
            color = translucentContainerColor,
            contentColor = contentColor,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = sheetInnerPadding),
            ) {
                if (headerContent != null) {
                    Box(modifier = Modifier.padding(horizontal = sheetInnerPadding)) {
                        headerContent { metrics }
                    }
                    Spacer(modifier = Modifier.height(sheetHeaderBodyGap))
                }
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun LoreBottomSheetContentAwarePreview() {
    LoreTheme {
        LoreBottomSheet(
            onDismiss = {},
            fillMaxHeightFraction = null,
            morphMode = FloatingSheetMorphMode.PageOptions,
            headerContent = {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {}
            },
        ) {
            Text(
                text = "Page options content",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun LoreBottomSheetPartialSearchPreview() {
    LoreTheme {
        LoreBottomSheet(
            onDismiss = {},
            fillMaxHeightFraction = 0.7f,
            morphMode = FloatingSheetMorphMode.NewSearch,
            headerContent = {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {}
            },
        ) {
            Text(
                text = "Search or enter URL",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
        }
    }
}
