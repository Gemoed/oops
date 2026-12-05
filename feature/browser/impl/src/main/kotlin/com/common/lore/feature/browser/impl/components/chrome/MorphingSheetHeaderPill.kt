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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.ActiveBangSelection
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalTranslucentBackdrop
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.PageOptionsPillActions
import com.common.lore.feature.browser.impl.components.SearchInputPill
import com.common.lore.feature.browser.impl.components.search.FaviconLeadingIcon
import com.common.lore.feature.browser.impl.components.voice.VoiceSearchStatus
import kotlinx.coroutines.flow.StateFlow

private val OriginSearchPillPlaceholderStartPadding = 20.dp
private val OriginSearchPillIconStartPadding = 16.dp
private val OriginSearchPillTextEndPadding = 56.dp
private val OriginSearchPillLeadingIconSize = 20.dp
private val OriginSearchPillIconTextGap = 10.dp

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
    voiceStatus: VoiceSearchStatus = VoiceSearchStatus.IDLE,
    voiceRmsLevelFlow: StateFlow<Float>? = null,
    voiceHasPartialTranscript: Boolean = false,
    onStopVoiceSearch: () -> Unit = {},
    onCancelVoiceSearch: () -> Unit = {},
    activeBang: ActiveBangSelection? = null,
    onClearActiveBang: () -> Unit = {},
    originFaviconUrl: String? = null,
    originSearchEngineId: SearchEngineId? = null,
    originIsSearchQuery: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val hasLiveBlur = LocalTranslucentBackdrop.current != null
    val rawPillContainerColor by animateColorAsState(
        targetValue = if (isPrivate) cs.surfaceContainerHigh else cs.surfaceContainerHighest,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "MorphHeaderPillContainerColor",
    )
    val isDarkPill = rawPillContainerColor.luminance() < 0.5f
    val pillContainerColor = rawPillContainerColor.copy(
        alpha = TranslucentSurfaceTokens.floatingControlAlpha(
            isDarkSurface = isDarkPill,
            hasLiveBlur = hasLiveBlur,
        ),
    )
    val pillBorderColor by animateColorAsState(
        targetValue = TranslucentSurfaceTokens.hairlineBorderColor(
            isDarkSurface = isDarkPill,
            accentTint = if (isPrivate) cs.tertiary else null,
        ),
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "MorphHeaderPillBorderColor",
    )
    val rawTonalButtonColor by animateColorAsState(
        targetValue = if (isPrivate) cs.surfaceContainerHigh else cs.secondaryContainer,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "MorphHeaderTonalColor",
    )
    val isDarkTonal = rawTonalButtonColor.luminance() < 0.5f
    val tonalButtonColor = rawTonalButtonColor.copy(
        alpha = TranslucentSurfaceTokens.floatingControlAlpha(
            isDarkSurface = isDarkTonal,
            hasLiveBlur = hasLiveBlur,
        ),
    )
    val tonalContentColor by animateColorAsState(
        targetValue = if (isPrivate) cs.onSurface else cs.onSecondaryContainer,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "MorphHeaderTonalContentColor",
    )
    val rawPlusButtonColor by animateColorAsState(
        targetValue = if (isPrivate) cs.tertiary else cs.primary,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "MorphHeaderPlusColor",
    )
    val isDarkPlus = rawPlusButtonColor.luminance() < 0.5f
    val plusButtonColor = rawPlusButtonColor.copy(
        alpha = TranslucentSurfaceTokens.floatingPrimaryControlAlpha(
            isDarkSurface = isDarkPlus,
            hasLiveBlur = hasLiveBlur,
        ),
    )
    val plusContentColor by animateColorAsState(
        targetValue = if (isPrivate) cs.onTertiary else cs.onPrimary,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "MorphHeaderPlusContentColor",
    )
    val plusBorderColor = TranslucentSurfaceTokens.primaryControlBorderColor(plusContentColor)
    val frostGrainBrush = rememberLucentFrostGrainBrush()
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
                    val t = morphSmoothStep(0f, 0.42f, metricsProvider().progress)
                    lerp(plusButtonColor, pillContainerColor, t)
                } else {
                    pillContainerColor
                }
                drawRect(color)
            }
            .drawWithContent {
                drawContent()
                val progress = metricsProvider().progress
                val transitionFraction = if (anchorOrigin == FloatingSheetAnchorOrigin.CenterWidePlusButton) {
                    morphSmoothStep(0f, 0.42f, progress)
                } else {
                    1f
                }
                val resolvedBorderColor = if (anchorOrigin == FloatingSheetAnchorOrigin.CenterWidePlusButton) {
                    lerp(plusBorderColor, pillBorderColor, transitionFraction)
                } else {
                    pillBorderColor
                }
                val resolvedVeilScale = if (anchorOrigin == FloatingSheetAnchorOrigin.CenterWidePlusButton) {
                    0.65f + 0.35f * transitionFraction
                } else {
                    1f
                }
                drawTranslucentRoundedOverlay(
                    radiusPx = size.height * 0.5f,
                    strokePx = TranslucentSurfaceTokens.HairlineBorderWidth.toPx(),
                    isDarkSurface = if (transitionFraction < 0.5f) isDarkPlus else isDarkPill,
                    borderColor = resolvedBorderColor,
                    frostVeilScale = resolvedVeilScale,
                    frostGrainBrush = frostGrainBrush,
                    overlayAlpha = 1f,
                    borderAlpha = 1f,
                )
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
            voiceStatus = voiceStatus,
            voiceRmsLevelFlow = voiceRmsLevelFlow,
            voiceHasPartialTranscript = voiceHasPartialTranscript,
            onStopVoiceSearch = onStopVoiceSearch,
            onCancelVoiceSearch = onCancelVoiceSearch,
            activeBang = activeBang,
            onClearActiveBang = onClearActiveBang,
            containerColorOverride = Color.Transparent,
            trailingActionAlphaProvider = { metricsProvider().trailingControlAlpha },
            pageActionsRevealAlphaProvider = { metricsProvider().pageActionsRevealAlpha },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val metrics = metricsProvider()
                    alpha = if (anchorOrigin == FloatingSheetAnchorOrigin.CenterWidePlusButton) {
                        (1f - metrics.originPlusAlpha).coerceIn(0f, 1f)
                    } else {
                        (1f - metrics.originUrlCrossfadeOutAlpha).coerceIn(0f, 1f)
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
            if (hasOriginHost) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = OriginSearchPillIconStartPadding,
                            end = OriginSearchPillTextEndPadding,
                        )
                        .graphicsLayer {
                            alpha = metricsProvider().originUrlCrossfadeOutAlpha
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OriginSearchPillIconTextGap),
                ) {
                    FaviconLeadingIcon(
                        faviconUrl = originFaviconUrl,
                        fallbackIcon = searchBarFallbackIcon(
                            searchEngineId = originSearchEngineId,
                            isSearchQuery = originIsSearchQuery,
                        ),
                        fallbackTint = searchBarFallbackTint(searchEngineId = originSearchEngineId),
                        iconSize = OriginSearchPillLeadingIconSize,
                    )
                    Text(
                        text = originHostText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = originHostColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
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
                            start = OriginSearchPillPlaceholderStartPadding,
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

private fun morphSmoothStep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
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
