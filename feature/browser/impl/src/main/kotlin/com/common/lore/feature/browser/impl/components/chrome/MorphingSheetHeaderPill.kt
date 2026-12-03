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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.ActiveBangSelection
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.PageOptionsPillActions
import com.common.lore.feature.browser.impl.components.SearchInputPill

private val OriginSearchPillTextStartPadding = 20.dp
private val OriginSearchPillTextEndPadding = 56.dp

/**
 * Rising `56.dp` [CircleShape] sheet header pill driven by [metricsProvider].
 *
 * Smoothly bridges the visual identity of the originating bottom-bar control ([anchorOrigin]) into
 * [SearchInputPill] for all morph modes ([FloatingSheetMorphMode.PageOptions],
 * [FloatingSheetMorphMode.EditSearch], and [FloatingSheetMorphMode.NewSearch]) using pure Phase-2/3
 * `graphicsLayer` and `drawBehind` transforms with zero per-frame recomposition.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MorphingSheetHeaderPill(
    anchorOrigin: FloatingSheetAnchorOrigin,
    morphMode: FloatingSheetMorphMode,
    metricsProvider: () -> FloatingSheetMorphMetrics,
    textFieldState: TextFieldState,
    originDisplayHost: String,
    isPrivate: Boolean,
    canTogglePrivate: Boolean,
    focusRequester: FocusRequester,
    onClearQuery: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isEditing: Boolean = true,
    pageActions: PageOptionsPillActions? = null,
    onVoiceSearchClick: (() -> Unit)? = null,
    activeBang: ActiveBangSelection? = null,
    onClearActiveBang: () -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val pillContainerColor = if (isPrivate) {
        cs.surfaceContainerHigh
    } else {
        cs.surfaceContainerHighest
    }
    val pillBorderBaseColor = if (isPrivate) {
        cs.tertiary.copy(alpha = 0.28f)
    } else {
        cs.outlineVariant.copy(alpha = 0.42f)
    }
    val tonalButtonColor = if (isPrivate) {
        cs.surfaceContainerHigh
    } else {
        cs.secondaryContainer
    }
    val tonalContentColor = if (isPrivate) {
        cs.onSurface
    } else {
        cs.onSecondaryContainer
    }
    val plusButtonColor = if (isPrivate) {
        cs.tertiary
    } else {
        cs.primary
    }
    val plusContentColor = if (isPrivate) {
        cs.onTertiary
    } else {
        cs.onPrimary
    }
    val mediumSize = IconButtonDefaults.mediumContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
    )
    val smallSize = IconButtonDefaults.smallContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
    )

    val placeholderText = stringResource(R.string.feature_browser_impl_address_bar_placeholder)
    val hasOriginHost = originDisplayHost.isNotBlank()
    val originHostText = if (hasOriginHost) originDisplayHost else placeholderText
    val originHostColor = if (hasOriginHost) cs.onSurface else cs.onSurfaceVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(mediumSize.height)
            .clip(CircleShape)
            .drawBehind {
                val color = if (anchorOrigin == FloatingSheetAnchorOrigin.CenterWidePlusButton) {
                    val t = (metricsProvider().progress * 2.5f).coerceIn(0f, 1f)
                    lerp(plusButtonColor, pillContainerColor, t)
                } else {
                    pillContainerColor
                }
                drawRect(color)
            }
            .drawWithContent {
                drawContent()
                val progress = metricsProvider().progress
                val borderAlpha = if (anchorOrigin == FloatingSheetAnchorOrigin.CenterWidePlusButton) {
                    ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                } else {
                    1f
                }
                if (borderAlpha > 0.01f) {
                    val strokePx = 1.dp.toPx()
                    val radiusPx = size.height / 2f
                    drawRoundRect(
                        color = pillBorderBaseColor.copy(alpha = pillBorderBaseColor.alpha * borderAlpha),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = strokePx),
                    )
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        SearchInputPill(
            state = textFieldState,
            isPrivate = isPrivate,
            canTogglePrivate = canTogglePrivate,
            focusRequester = focusRequester,
            onClearQuery = onClearQuery,
            onTogglePrivateMode = onTogglePrivateMode,
            onSubmit = onSubmit,
            enabled = enabled,
            isEditing = isEditing,
            pageActions = pageActions,
            onVoiceSearchClick = onVoiceSearchClick,
            activeBang = activeBang,
            onClearActiveBang = onClearActiveBang,
            trailingActionAlphaProvider = { metricsProvider().trailingControlAlpha },
            pageActionsRevealAlphaProvider = { metricsProvider().pageActionsRevealAlpha },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val metrics = metricsProvider()
                    alpha = when {
                        anchorOrigin == FloatingSheetAnchorOrigin.CenterWidePlusButton ->
                            (1f - metrics.originPlusAlpha).coerceIn(0f, 1f)

                        morphMode == FloatingSheetMorphMode.PageOptions ||
                            morphMode == FloatingSheetMorphMode.NewSearch ->
                            (1f - metrics.originUrlCrossfadeOutAlpha).coerceIn(0f, 1f)

                        else -> 1f
                    }
                },
        )

        if (anchorOrigin == FloatingSheetAnchorOrigin.CenterWidePlusButton) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(LoreIcons.Plus),
                    contentDescription = null,
                    tint = plusContentColor,
                    modifier = Modifier
                        .size(IconButtonDefaults.mediumIconSize)
                        .graphicsLayer {
                            val a = metricsProvider().originPlusAlpha
                            alpha = a
                            val scale = 0.85f + 0.15f * a
                            scaleX = scale
                            scaleY = scale
                        },
                )
            }
        } else {
            if (morphMode == FloatingSheetMorphMode.PageOptions ||
                morphMode == FloatingSheetMorphMode.NewSearch
            ) {
                Text(
                    text = originHostText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = originHostColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = OriginSearchPillTextStartPadding,
                            end = OriginSearchPillTextEndPadding,
                        )
                        .graphicsLayer {
                            alpha = metricsProvider().originUrlCrossfadeOutAlpha
                        },
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = (mediumSize.width - smallSize.width) / 2)
                    .size(smallSize)
                    .graphicsLayer {
                        val a = metricsProvider().originChevronAlpha
                        alpha = a
                        val scale = 0.85f + 0.15f * a
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(tonalButtonColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(LoreIcons.ChevronUp),
                    contentDescription = null,
                    tint = tonalContentColor,
                    modifier = Modifier.size(IconButtonDefaults.smallIconSize),
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun MorphingSheetHeaderPillSettledPreview() {
    val state = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    val metrics = FloatingSheetMorphMetrics(
        progress = 1f,
        sheetLeftPx = 48,
        sheetWidthPx = 1000,
        sheetHeightPx = 1400,
        sheetTopPx = 576,
        sheetCornerRadiusPx = 84f,
        headerPillLeftPx = 96,
        headerPillTopPx = 624,
        headerPillWidthPx = 904,
        bodyContentAlpha = 1f,
        trailingControlAlpha = 1f,
        pageActionsRevealAlpha = 0f,
        originChevronAlpha = 0f,
        originPlusAlpha = 0f,
        originUrlCrossfadeOutAlpha = 0f,
    )
    LoreTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            MorphingSheetHeaderPill(
                anchorOrigin = FloatingSheetAnchorOrigin.CenterWidePlusButton,
                morphMode = FloatingSheetMorphMode.NewSearch,
                metricsProvider = { metrics },
                textFieldState = state,
                originDisplayHost = "kotlinlang.org",
                isPrivate = false,
                canTogglePrivate = true,
                focusRequester = focusRequester,
                onClearQuery = {},
                onTogglePrivateMode = {},
                onSubmit = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
