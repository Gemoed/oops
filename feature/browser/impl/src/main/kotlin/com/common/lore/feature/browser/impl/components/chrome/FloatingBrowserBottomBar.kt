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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalTranslucentBackdrop
import com.common.lore.core.ui.TranslucentBackdropBlur
import com.common.lore.core.ui.rememberLoreChromeHaptics
import com.common.lore.feature.browser.impl.R
import kotlinx.coroutines.flow.StateFlow

internal val FloatingBarHorizontalPadding = 12.dp
internal val FloatingBarBottomMargin = 8.dp
internal val FloatingBarInterControlGap = 8.dp

/**
 * Floating bottom chrome bar supporting smooth continuous morphing between:
 * - `BROWSER` (`morphProgress = 0f`): Search pill (no leading icon, inset `40.dp` chevron-up tonal
 *   button) + medium round `56.dp` stacked tab preview button + medium round `56.dp` `+` button.
 * - `TWO_BUTTON_OVERVIEW` (`morphProgress = 1f`): Centered wide (`72.dp` x `56.dp`) `+` button
 *   + far-right medium round `56.dp` Settings tonal button.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FloatingBrowserBottomBar(
    displayHost: String,
    tabPreviews: List<TabSummary>,
    activeTabCount: Int,
    isPrivate: Boolean,
    isTwoButtonMode: Boolean,
    morphProgressProvider: () -> Float,
    onEditCurrentUrl: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenNewTabSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)? = null,
    faviconUrl: String? = null,
    searchEngineId: SearchEngineId? = null,
    isSearchQuery: Boolean = false,
    progressStateFlow: StateFlow<ActiveTabProgressState>? = null,
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin? = { null },
    sheetMorphProgressProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val mediumSize = IconButtonDefaults.mediumContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
    )
    val mediumWideSize = IconButtonDefaults.mediumContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Wide,
    )
    val smallSize = IconButtonDefaults.smallContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
    )
    val mediumButtonPx = with(density) { mediumSize.width.roundToPx() }
    val wideButtonPx = with(density) { mediumWideSize.width.roundToPx() }
    val innerButtonPx = with(density) { smallSize.width.roundToPx() }
    val innerInsetPx = ((mediumButtonPx - innerButtonPx) / 2).coerceAtLeast(0)
    val gapPx = with(density) { FloatingBarInterControlGap.roundToPx() }
    val chromeHaptics = rememberLoreChromeHaptics()

    Layout(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = FloatingBarHorizontalPadding,
                end = FloatingBarHorizontalPadding,
                bottom = FloatingBarBottomMargin,
            )
            .height(mediumSize.height),
        content = {
            FloatingSearchPillSlot(
                displayHost = displayHost,
                faviconUrl = faviconUrl,
                searchEngineId = searchEngineId,
                isSearchQuery = isSearchQuery,
                progressStateFlow = progressStateFlow,
                isPrivate = isPrivate,
                isTwoButtonMode = isTwoButtonMode,
                morphProgressProvider = morphProgressProvider,
                activeSheetOriginProvider = activeSheetOriginProvider,
                sheetMorphProgressProvider = sheetMorphProgressProvider,
                onClick = onEditCurrentUrl,
                onOpenPageOptions = onOpenPageOptions,
                onSwipeToAdjacentTab = onSwipeToAdjacentTab,
            )

            StackedTabPreviewsButton(
                tabPreviews = tabPreviews,
                totalCount = activeTabCount.coerceAtLeast(tabPreviews.size),
                isPrivate = isPrivate,
                isSettingsMode = isTwoButtonMode,
                cardsScaleProvider = { morphStackedButtonScale(morphProgressProvider()) },
                cardsAlphaProvider = { morphStackedButtonAlpha(morphProgressProvider()) },
                settingsAlphaProvider = { morphSettingsAlpha(morphProgressProvider()) },
                onClick = {
                    if (isTwoButtonMode) {
                        chromeHaptics.performSecondaryActionClick()
                        onOpenSettings()
                    } else {
                        chromeHaptics.performTabsSwitcherClick()
                        onOpenTabs()
                    }
                },
            )

            InsetPageOptionsButton(
                isPrivate = isPrivate,
                isTwoButtonMode = isTwoButtonMode,
                morphProgressProvider = morphProgressProvider,
                activeSheetOriginProvider = activeSheetOriginProvider,
                sheetMorphProgressProvider = sheetMorphProgressProvider,
                onOpenPageOptions = onOpenPageOptions,
            )

            NewTabPlusIconButton(
                isPrivate = isPrivate,
                morphProgressProvider = morphProgressProvider,
                activeSheetOriginProvider = activeSheetOriginProvider,
                sheetMorphProgressProvider = sheetMorphProgressProvider,
                onClick = {
                    chromeHaptics.performPrimaryPlusClick()
                    onOpenNewTabSearch()
                },
            )
        },
    ) { measurables, constraints ->
        val totalWidthPx = constraints.maxWidth
        val layoutConstraints = FloatingBottomBarConstraints(
            totalWidthPx = totalWidthPx,
            mediumButtonPx = mediumButtonPx,
            wideButtonPx = wideButtonPx,
            innerButtonPx = innerButtonPx,
            innerInsetPx = innerInsetPx,
            gapPx = gapPx,
        )
        val metrics = computeSearchToSettingsMorphMetrics(
            constraints = layoutConstraints,
            morphProgress = morphProgressProvider(),
        )

        val pillPlaceable = measurables[0].measure(
            Constraints.fixed(metrics.pillWidthPx, mediumButtonPx),
        )
        val stackedPlaceable = measurables[1].measure(
            Constraints.fixed(mediumButtonPx, mediumButtonPx),
        )
        val tonalPlaceable = measurables[2].measure(
            Constraints.fixed(metrics.tonalButtonSizePx, metrics.tonalButtonSizePx),
        )
        val plusPlaceable = measurables[3].measure(
            Constraints.fixed(metrics.plusButtonWidthPx, mediumButtonPx),
        )

        layout(totalWidthPx, mediumButtonPx) {
            pillPlaceable.placeRelative(metrics.pillX, 0)
            stackedPlaceable.placeRelative(metrics.stackedButtonX, 0)
            tonalPlaceable.placeRelative(metrics.tonalButtonX, metrics.tonalButtonY)
            plusPlaceable.placeRelative(metrics.plusButtonX, 0)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InsetPageOptionsButton(
    isPrivate: Boolean,
    isTwoButtonMode: Boolean,
    morphProgressProvider: () -> Float,
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin?,
    sheetMorphProgressProvider: () -> Float,
    onOpenPageOptions: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (isPrivate) cs.surfaceContainerHigh else cs.secondaryContainer,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "InsetPageOptionsContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isPrivate) cs.onSurface else cs.onSecondaryContainer,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "InsetPageOptionsContentColor",
    )
    val isDarkSurface = containerColor.luminance() < 0.5f
    val borderColor by animateColorAsState(
        targetValue = TranslucentSurfaceTokens.hairlineBorderColor(
            isDarkSurface = isDarkSurface,
            accentTint = if (isPrivate) cs.tertiary else null,
        ),
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "InsetPageOptionsBorderColor",
    )
    val pageOptionsDescription = stringResource(R.string.feature_browser_impl_page_options_button)
    val interactionSource = remember { MutableInteractionSource() }
    val frostGrainBrush = rememberLucentFrostGrainBrush()

    val interactiveModifier = if (!isTwoButtonMode) {
        Modifier
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Button,
                onClick = onOpenPageOptions,
            )
            .semantics {
                contentDescription = pageOptionsDescription
            }
    } else {
        Modifier.clearAndSetSemantics {}
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val sheetProgress = sheetMorphProgressProvider()
                val activeOrigin = activeSheetOriginProvider()
                val barProgress = morphProgressProvider()
                val suppressAnchor = sheetProgress > 0.001f &&
                    activeOrigin == FloatingSheetAnchorOrigin.SearchPill &&
                    barProgress <= 0.5f
                alpha = if (suppressAnchor) 0f else morphChevronAlpha(barProgress)
            }
            .translucentPressScale(
                interactionSource = interactionSource,
                enabled = !isTwoButtonMode,
            )
            .clip(CircleShape)
            .translucentSurfaceOverlay(
                shape = CircleShape,
                isDarkSurface = isDarkSurface,
                borderColor = borderColor,
                borderWidth = 0.85.dp,
                frostGrainBrush = frostGrainBrush,
            )
            .then(interactiveModifier),
        shape = CircleShape,
        color = containerColor.copy(
            alpha = TranslucentSurfaceTokens.floatingControlAlpha(
                isDarkSurface = isDarkSurface,
                hasLiveBlur = LocalTranslucentBackdrop.current != null,
            ),
        ),
        contentColor = contentColor,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(LoreIcons.ChevronUp),
                contentDescription = null,
                modifier = Modifier
                    .size(IconButtonDefaults.smallIconSize)
                    .graphicsLayer {
                        val scale = 0.5f + 0.5f * morphChevronAlpha(morphProgressProvider())
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NewTabPlusIconButton(
    isPrivate: Boolean,
    morphProgressProvider: () -> Float,
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin?,
    sheetMorphProgressProvider: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val description = stringResource(R.string.feature_browser_impl_new_tab_search_button)
    val baseContainerColor by animateColorAsState(
        targetValue = if (isPrivate) cs.tertiary else cs.primary,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "NewTabPlusContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isPrivate) cs.onTertiary else cs.onPrimary,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "NewTabPlusContentColor",
    )
    val isDarkSurface = baseContainerColor.luminance() < 0.5f
    val backdropState = LocalTranslucentBackdrop.current
    val resolvedContainerColor = baseContainerColor.copy(
        alpha = TranslucentSurfaceTokens.floatingPrimaryControlAlpha(
            isDarkSurface = isDarkSurface,
            hasLiveBlur = backdropState != null,
        ),
    )
    val interactionSource = remember { MutableInteractionSource() }
    val frostGrainBrush = rememberLucentFrostGrainBrush()

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val sheetProgress = sheetMorphProgressProvider()
                val activeOrigin = activeSheetOriginProvider()
                val barProgress = morphProgressProvider()
                val suppressAnchor = sheetProgress > 0.001f &&
                    activeOrigin == FloatingSheetAnchorOrigin.CenterWidePlusButton &&
                    barProgress > 0.5f
                alpha = if (suppressAnchor) 0f else 1f
            }
            .translucentPressScale(interactionSource = interactionSource)
            .clip(IconButtonDefaults.mediumRoundShape)
            .translucentSurfaceOverlay(
                shape = IconButtonDefaults.mediumRoundShape,
                isDarkSurface = isDarkSurface,
                borderColor = TranslucentSurfaceTokens.primaryControlBorderColor(contentColor),
                borderWidth = TranslucentSurfaceTokens.HairlineBorderWidth,
                frostVeilScale = 0.65f,
                frostGrainBrush = frostGrainBrush,
            )
            .semantics { contentDescription = description },
        shape = IconButtonDefaults.mediumRoundShape,
        color = Color.Transparent,
        contentColor = contentColor,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            TranslucentBackdropBlur(
                state = backdropState,
                blurRadius = TranslucentSurfaceTokens.BackdropBlurRadius,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(resolvedContainerColor),
            )
            Icon(
                painter = painterResource(LoreIcons.Plus),
                contentDescription = null,
                modifier = Modifier.size(IconButtonDefaults.mediumIconSize),
            )
        }
    }
}
