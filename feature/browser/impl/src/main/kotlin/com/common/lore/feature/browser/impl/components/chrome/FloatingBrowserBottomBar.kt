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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.feature.browser.impl.R
import kotlin.math.abs

internal val FloatingBarHorizontalPadding = 12.dp
internal val FloatingBarBottomMargin = 8.dp
internal val FloatingBarInterControlGap = 8.dp
private val SearchPillTextStartPadding = 20.dp
private val SearchPillTextEndPadding = 56.dp
private val FloatingControlShadowElevation = 4.dp

/**
 * Floating bottom chrome bar supporting smooth continuous morphing between:
 * - `BROWSER` (`morphProgress = 0f`): Search pill (no leading icon, inset `40.dp` chevron-up tonal
 *   button) + medium round `56.dp` stacked tab preview button + medium round `56.dp` `+` button.
 * - `TWO_BUTTON_OVERVIEW` (`morphProgress = 1f`): Far-left medium round `56.dp` Settings tonal
 *   button + far-right medium round `56.dp` `+` button.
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
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin? = { null },
    sheetMorphProgressProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val mediumSize = IconButtonDefaults.mediumContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
    )
    val smallSize = IconButtonDefaults.smallContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
    )
    val mediumButtonPx = with(density) { mediumSize.width.roundToPx() }
    val innerButtonPx = with(density) { smallSize.width.roundToPx() }
    val innerInsetPx = ((mediumButtonPx - innerButtonPx) / 2).coerceAtLeast(0)
    val gapPx = with(density) { FloatingBarInterControlGap.roundToPx() }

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
                enabled = !isTwoButtonMode,
                onClick = {
                    if (!isTwoButtonMode) {
                        onOpenTabs()
                    }
                },
                modifier = Modifier
                    .graphicsLayer {
                        val progress = morphProgressProvider()
                        val scale = morphStackedButtonScale(progress)
                        scaleX = scale
                        scaleY = scale
                        alpha = morphStackedButtonAlpha(progress)
                        transformOrigin = TransformOrigin.Center
                    }
                    .shadow(
                        elevation = FloatingControlShadowElevation,
                        shape = IconButtonDefaults.mediumRoundShape,
                        clip = false,
                    )
                    .then(
                        if (isTwoButtonMode) {
                            Modifier.clearAndSetSemantics {}
                        } else {
                            Modifier
                        },
                    ),
            )

            MorphingTonalActionButton(
                isPrivate = isPrivate,
                isTwoButtonMode = isTwoButtonMode,
                morphProgressProvider = morphProgressProvider,
                activeSheetOriginProvider = activeSheetOriginProvider,
                sheetMorphProgressProvider = sheetMorphProgressProvider,
                onOpenPageOptions = onOpenPageOptions,
                onOpenSettings = onOpenSettings,
            )

            NewTabPlusIconButton(
                isPrivate = isPrivate,
                onClick = onOpenNewTabSearch,
            )
        },
    ) { measurables, constraints ->
        val totalWidthPx = constraints.maxWidth
        val layoutConstraints = FloatingBottomBarConstraints(
            totalWidthPx = totalWidthPx,
            mediumButtonPx = mediumButtonPx,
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
            Constraints.fixed(mediumButtonPx, mediumButtonPx),
        )

        layout(totalWidthPx, mediumButtonPx) {
            pillPlaceable.placeRelative(0, 0)
            stackedPlaceable.placeRelative(metrics.stackedButtonX, 0)
            tonalPlaceable.placeRelative(metrics.tonalButtonX, metrics.tonalButtonY)
            plusPlaceable.placeRelative(metrics.plusButtonX, 0)
        }
    }
}

@Composable
private fun FloatingSearchPillSlot(
    displayHost: String,
    isPrivate: Boolean,
    isTwoButtonMode: Boolean,
    morphProgressProvider: () -> Float,
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin?,
    sheetMorphProgressProvider: () -> Float,
    onClick: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)?,
) {
    val pillContainerColor = if (isPrivate) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val pillBorderColor = if (isPrivate) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
    }
    val hasDisplayHost = displayHost.isNotBlank()
    val pillText = if (hasDisplayHost) {
        displayHost
    } else {
        stringResource(R.string.feature_browser_impl_address_bar_placeholder)
    }
    val pillTextColor = if (hasDisplayHost) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val editUrlDescription = stringResource(R.string.feature_browser_impl_edit_url)

    val interactiveModifier = if (!isTwoButtonMode) {
        Modifier
            .pointerInput(onOpenPageOptions, onSwipeToAdjacentTab) {
                var totalDx = 0f
                var totalDy = 0f
                var triggered = false
                detectDragGestures(
                    onDragStart = {
                        totalDx = 0f
                        totalDy = 0f
                        triggered = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDx += dragAmount.x
                        totalDy += dragAmount.y
                        if (!triggered && totalDy < -60f && abs(totalDy) > abs(totalDx)) {
                            triggered = true
                            onOpenPageOptions()
                        } else if (!triggered &&
                            onSwipeToAdjacentTab != null &&
                            abs(totalDx) > 96f &&
                            abs(totalDx) > abs(totalDy)
                        ) {
                            triggered = true
                            onSwipeToAdjacentTab(totalDx < 0f)
                        }
                    },
                )
            }
            .clickable(
                role = Role.Button,
                onClickLabel = editUrlDescription,
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (hasDisplayHost) {
                    "$displayHost, $editUrlDescription"
                } else {
                    pillText
                }
            }
    } else {
        Modifier.clearAndSetSemantics {}
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val suppressAnchor = activeSheetOriginProvider() == FloatingSheetAnchorOrigin.SearchPill &&
                    sheetMorphProgressProvider() > 0.001f
                alpha = if (suppressAnchor) 0f else 1f
            }
            .shadow(
                elevation = FloatingControlShadowElevation,
                shape = CircleShape,
                clip = false,
            )
            .clip(CircleShape)
            .then(interactiveModifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    alpha = morphPillSurfaceAlpha(morphProgressProvider())
                }
                .background(pillContainerColor)
                .border(width = 0.75.dp, color = pillBorderColor, shape = CircleShape),
        )
        Text(
            text = pillText,
            style = MaterialTheme.typography.bodyLarge,
            color = pillTextColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SearchPillTextStartPadding, end = SearchPillTextEndPadding)
                .graphicsLayer {
                    alpha = morphPillTextAlpha(morphProgressProvider())
                },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MorphingTonalActionButton(
    isPrivate: Boolean,
    isTwoButtonMode: Boolean,
    morphProgressProvider: () -> Float,
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin?,
    sheetMorphProgressProvider: () -> Float,
    onOpenPageOptions: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val containerColor = if (isPrivate) {
        cs.surfaceContainerHigh
    } else {
        cs.secondaryContainer
    }
    val contentColor = if (isPrivate) {
        cs.onSurface
    } else {
        cs.onSecondaryContainer
    }
    val pageOptionsDescription = stringResource(R.string.feature_browser_impl_page_options_button)
    val settingsDescription = stringResource(R.string.feature_browser_impl_menu_settings)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val sheetProgress = sheetMorphProgressProvider()
                val activeOrigin = activeSheetOriginProvider()
                val barProgress = morphProgressProvider()
                val suppressAnchor = sheetProgress > 0.001f && (
                    (activeOrigin == FloatingSheetAnchorOrigin.SettingsButton && barProgress > 0.5f) ||
                        (activeOrigin == FloatingSheetAnchorOrigin.SearchPill && barProgress <= 0.5f)
                    )
                alpha = if (suppressAnchor) 0f else 1f
            }
            .clip(IconButtonDefaults.mediumRoundShape)
            .clickable(
                role = Role.Button,
                onClick = {
                    if (isTwoButtonMode) {
                        onOpenSettings()
                    } else {
                        onOpenPageOptions()
                    }
                },
            )
            .semantics {
                contentDescription = if (isTwoButtonMode) {
                    settingsDescription
                } else {
                    pageOptionsDescription
                }
            },
        shape = IconButtonDefaults.mediumRoundShape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = FloatingControlShadowElevation,
        border = BorderStroke(
            width = 0.75.dp,
            color = cs.outlineVariant.copy(alpha = 0.28f),
        ),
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
                        val chevronAlpha = morphChevronAlpha(morphProgressProvider())
                        alpha = chevronAlpha
                        val scale = 0.85f + 0.15f * chevronAlpha
                        scaleX = scale
                        scaleY = scale
                    },
            )
            Icon(
                painter = painterResource(LoreIcons.SettingsGearFilled),
                contentDescription = null,
                modifier = Modifier
                    .size(IconButtonDefaults.mediumIconSize)
                    .graphicsLayer {
                        val settingsAlpha = morphSettingsAlpha(morphProgressProvider())
                        alpha = settingsAlpha
                        val scale = 0.85f + 0.15f * settingsAlpha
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val description = stringResource(R.string.feature_browser_impl_new_tab_search_button)
    val colors = if (isPrivate) {
        IconButtonDefaults.filledIconButtonColors(
            containerColor = cs.tertiary,
            contentColor = cs.onTertiary,
        )
    } else {
        IconButtonDefaults.filledIconButtonColors()
    }

    FilledIconButton(
        onClick = onClick,
        modifier = modifier
            .size(
                IconButtonDefaults.mediumContainerSize(
                    widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
                ),
            )
            .shadow(
                elevation = FloatingControlShadowElevation,
                shape = IconButtonDefaults.mediumRoundShape,
                clip = false,
            )
            .semantics { contentDescription = description },
        shape = IconButtonDefaults.mediumRoundShape,
        colors = colors,
    ) {
        Icon(
            painter = painterResource(LoreIcons.Plus),
            contentDescription = null,
            modifier = Modifier.size(IconButtonDefaults.mediumIconSize),
        )
    }
}
