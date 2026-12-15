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
package com.common.oops.feature.browser.impl.components.chrome

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.ui.OopsMotion
import com.common.oops.feature.browser.impl.R
import com.common.oops.feature.browser.impl.components.search.FaviconLeadingIcon
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

private val SearchPillPlaceholderStartPadding = 20.dp
private val SearchPillIconStartPadding = 16.dp
private val SearchPillTextEndPadding = 56.dp
private val SearchPillLeadingIconSize = 20.dp
private val SearchPillIconTextGap = 10.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FloatingSearchPillSlot(
    displayHost: String,
    faviconUrl: String?,
    searchEngineId: SearchEngineId?,
    isSearchQuery: Boolean,
    progressStateFlow: StateFlow<ActiveTabProgressState>?,
    isPrivate: Boolean,
    isTwoButtonMode: Boolean,
    morphProgressProvider: () -> Float,
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin?,
    sheetMorphProgressProvider: () -> Float,
    onClick: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    val colorEffectsSpec = OopsMotion.expressive.fastEffectsSpec<Color>()
    val pillContainerColor by animateColorAsState(
        targetValue = if (isPrivate) cs.surfaceContainerHighest else cs.surfaceBright,
        animationSpec = colorEffectsSpec,
        label = "FloatingSearchPillContainerColor",
    )
    val hasDisplayHost = displayHost.isNotBlank()
    val pillText = if (hasDisplayHost) {
        displayHost
    } else {
        stringResource(R.string.feature_browser_impl_address_bar_placeholder)
    }
    val pillTextColor by animateColorAsState(
        targetValue = cs.onSurface,
        animationSpec = colorEffectsSpec,
        label = "FloatingSearchPillTextColor",
    )
    val editUrlDescription = stringResource(R.string.feature_browser_impl_edit_url)
    val interactionSource = remember { MutableInteractionSource() }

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
                interactionSource = interactionSource,
                indication = ripple(),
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
                alpha = if (suppressAnchor) 0f else morphPillSurfaceAlpha(morphProgressProvider())
            }
            .translucentPressScale(
                interactionSource = interactionSource,
                enabled = !isTwoButtonMode,
                pressedScale = 0.985f,
            )
            .clip(CircleShape)
            .then(interactiveModifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(pillContainerColor),
        )
        SearchPillLoadingGlow(
            progressStateFlow = progressStateFlow,
            isPrivate = isPrivate,
            enabled = hasDisplayHost && !isTwoButtonMode,
            modifier = Modifier.matchParentSize(),
        )
        if (hasDisplayHost) {
            val fallbackIcon = searchBarFallbackIcon(
                searchEngineId = searchEngineId,
                isSearchQuery = isSearchQuery,
            )
            val fallbackTint = searchBarFallbackTint(
                searchEngineId = searchEngineId,
                isPrivate = isPrivate,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = SearchPillIconStartPadding, end = SearchPillTextEndPadding)
                    .graphicsLayer {
                        alpha = morphPillTextAlpha(morphProgressProvider())
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SearchPillIconTextGap),
            ) {
                FaviconLeadingIcon(
                    faviconUrl = faviconUrl,
                    fallbackIcon = fallbackIcon,
                    fallbackTint = fallbackTint,
                    iconSize = SearchPillLeadingIconSize,
                )
                Text(
                    text = pillText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = pillTextColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Text(
                text = pillText,
                style = MaterialTheme.typography.bodyLarge,
                color = pillTextColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = SearchPillPlaceholderStartPadding, end = SearchPillTextEndPadding)
                    .graphicsLayer {
                        alpha = morphPillTextAlpha(morphProgressProvider())
                    },
            )
        }
    }
}

@DrawableRes
internal fun searchBarFallbackIcon(
    searchEngineId: SearchEngineId?,
    isSearchQuery: Boolean,
): Int = when (searchEngineId) {
    SearchEngineId.GOOGLE -> OopsIcons.LogoGoogle
    SearchEngineId.DUCKDUCKGO -> OopsIcons.LogoDuckDuckGo
    SearchEngineId.KAGI -> OopsIcons.LogoKagi
    SearchEngineId.BRAVE -> OopsIcons.LogoBrave
    SearchEngineId.PERPLEXITY -> OopsIcons.LogoPerplexity
    SearchEngineId.CUSTOM -> OopsIcons.Search
    null -> if (isSearchQuery) OopsIcons.Search else OopsIcons.Globe
}

@Composable
internal fun searchBarFallbackTint(
    searchEngineId: SearchEngineId?,
    isPrivate: Boolean = false,
): Color = when (searchEngineId) {
    SearchEngineId.GOOGLE,
    SearchEngineId.DUCKDUCKGO,
    SearchEngineId.KAGI,
    SearchEngineId.BRAVE,
    SearchEngineId.PERPLEXITY,
    -> Color.Unspecified

    SearchEngineId.CUSTOM,
    null,
    -> MaterialTheme.colorScheme.onSurface
}
