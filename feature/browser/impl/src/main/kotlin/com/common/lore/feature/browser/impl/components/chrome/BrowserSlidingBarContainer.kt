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

import androidx.annotation.DrawableRes
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.BrowserBottomBarHeight
import kotlin.math.abs

internal val BrowserBottomBarHorizontalPadding = 20.dp
internal val BottomBarPillWidth = 84.dp
internal val BottomBarPillHeight = 48.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowserSlidingBarContainer(
    activeTabCount: Int,
    tabPreviews: List<TabSummary>,
    isPrivate: Boolean,
    navBottomPadding: Dp,
    onOpenTabs: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)?,
    scrollBehavior: BottomAppBarScrollBehavior?,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isPrivate) {
        MaterialTheme.colorScheme.surfaceDim
    } else {
        BottomAppBarDefaults.containerColor
    }
    val contentColor = MaterialTheme.colorScheme.onSurface
    val outlineColor = lerp(containerColor, contentColor, 0.1f)

    BottomAppBar(
        modifier = modifier
            .height(BrowserBottomBarHeight + navBottomPadding)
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
            },
        containerColor = Color.Transparent,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0),
        scrollBehavior = null,
        contentPadding = PaddingValues(0.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            color = containerColor,
            contentColor = contentColor,
            tonalElevation = 3.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val strokePx = 1.dp.toPx()
                        val y = strokePx * 0.5f
                        drawLine(
                            color = outlineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokePx,
                        )
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = navBottomPadding)
                        .padding(horizontal = BrowserBottomBarHorizontalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        StackedTabPreviewsButton(
                            tabPreviews = tabPreviews,
                            totalCount = activeTabCount.coerceAtLeast(tabPreviews.size),
                            isPrivate = isPrivate,
                            barContainerColor = containerColor,
                            contentColor = contentColor,
                            onClick = onOpenTabs,
                        )
                    }

                    Spacer(modifier = Modifier.width(BottomBarPillWidth))

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        BottomBarWideIconButton(
                            onClick = onOpenPageOptions,
                            iconRes = LoreIcons.ChevronUp,
                            contentDescription = stringResource(R.string.feature_browser_impl_page_options_button),
                            tint = contentColor,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BottomBarPillButton(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .width(BottomBarPillWidth)
            .height(BottomBarPillHeight)
            .semantics { this.contentDescription = contentDescription },
        shapes = ButtonDefaults.shapes(),
        contentPadding = contentPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        elevation = null,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BottomBarWideIconButton(
    onClick: () -> Unit,
    @DrawableRes iconRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier.size(
            IconButtonDefaults.smallContainerSize(
                widthOption = IconButtonDefaults.IconButtonWidthOption.Wide,
            ),
        ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint ?: LocalContentColor.current,
            modifier = Modifier.size(IconButtonDefaults.smallIconSize),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserSlidingBarContainerPreview() {
    LoreTheme {
        BrowserSlidingBarContainer(
            activeTabCount = 1,
            tabPreviews = emptyList(),
            isPrivate = false,
            navBottomPadding = 0.dp,
            onOpenTabs = {},
            onOpenPageOptions = {},
            onSwipeToAdjacentTab = null,
            scrollBehavior = null,
        )
    }
}
