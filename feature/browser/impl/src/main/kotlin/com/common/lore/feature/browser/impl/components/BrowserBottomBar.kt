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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.feature.browser.impl.R
import java.io.File
import java.net.URI
import kotlin.math.abs

/** Height of the browser bottom bar, matching the standard M3 NavigationBar container height. */
internal val BrowserBottomBarHeight = 56.dp

/**
 * Arc-style three-action bottom bar featuring:
 * - Left: Stacked miniature tab previews button (hidden when no tabs are open; opens Tab Switcher)
 * - Center: Prominent `+` pill button (opens New Tab / Search Bottom Sheet)
 * - Right: Upward arrow button (opens Page Options Bottom Sheet)
 * - Gesture: Upward swipe triggers Page Options
 * - Scroll: Hides on downward scroll and reappears on upward scroll via [scrollBehavior]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowserBottomBar(
    activeTabCount: Int,
    tabPreviews: List<TabSummary>,
    isPrivate: Boolean = false,
    onOpenTabs: () -> Unit,
    onOpenNewTabSearch: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
    scrollBehavior: BottomAppBarScrollBehavior? = null,
) {
    val containerColor = if (isPrivate) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        BottomAppBarDefaults.containerColor
    }
    val contentColor = if (isPrivate) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    BottomAppBar(
        modifier = modifier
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
        containerColor = containerColor,
        contentColor = contentColor,
        tonalElevation = 3.dp,
        windowInsets = WindowInsets(0),
        scrollBehavior = scrollBehavior,
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (tabPreviews.isNotEmpty()) {
                        StackedTabPreviewsButton(
                            tabPreviews = tabPreviews,
                            totalCount = activeTabCount.coerceAtLeast(tabPreviews.size),
                            isPrivate = isPrivate,
                            onClick = onOpenTabs,
                        )
                    }
                }

                NewTabSearchPillButton(
                    isPrivate = isPrivate,
                    onClick = onOpenNewTabSearch,
                )

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    IconButton(onClick = onOpenPageOptions) {
                        Icon(
                            painter = painterResource(LoreIcons.KeyboardArrowUp),
                            contentDescription = stringResource(R.string.feature_browser_impl_page_options_button),
                            tint = contentColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StackedTabPreviewsButton(
    tabPreviews: List<TabSummary>,
    totalCount: Int,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.feature_browser_impl_tabs_button, totalCount)
    Box(
        modifier = modifier
            .height(ButtonDefaults.MinHeight)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = description
            }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (tabPreviews.size == 1) {
            MiniTabPreviewCard(
                tab = tabPreviews.first(),
                isFront = true,
                isPrivate = isPrivate,
                modifier = Modifier.graphicsLayer { rotationZ = 6f },
            )
        } else {
            MiniTabPreviewCard(
                tab = tabPreviews[0],
                isFront = false,
                isPrivate = isPrivate,
                modifier = Modifier
                    .offset(x = (-5).dp, y = 2.dp)
                    .graphicsLayer { rotationZ = -14f },
            )
            MiniTabPreviewCard(
                tab = tabPreviews[1],
                isFront = true,
                isPrivate = isPrivate,
                modifier = Modifier
                    .offset(x = 5.dp, y = (-2).dp)
                    .graphicsLayer { rotationZ = 10f },
            )
        }
    }
}

@Composable
private fun MiniTabPreviewCard(
    tab: TabSummary,
    isFront: Boolean,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val fallbackContainer = when {
        isFront && isPrivate -> cs.tertiary
        isFront -> cs.primary
        isPrivate -> cs.tertiaryContainer
        else -> cs.surfaceContainerHighest
    }
    val fallbackContent = when {
        isFront && isPrivate -> cs.onTertiary
        isFront -> cs.onPrimary
        isPrivate -> cs.onTertiaryContainer
        else -> cs.onSurfaceVariant
    }
    val borderColor = if (isFront) {
        cs.outlineVariant.copy(alpha = 0.55f)
    } else {
        cs.outlineVariant.copy(alpha = 0.35f)
    }

    Surface(
        modifier = modifier.size(width = 20.dp, height = 24.dp),
        shape = MaterialTheme.shapes.extraSmall,
        color = fallbackContainer,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (isFront) 4.dp else 1.dp,
    ) {
        val thumbPath = tab.thumbnailPath
        if (!thumbPath.isNullOrBlank()) {
            val context = LocalContext.current
            val request = remember(thumbPath) {
                ImageRequest.Builder(context)
                    .data(File(thumbPath))
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    MiniTabFallbackContent(
                        url = tab.url,
                        containerColor = fallbackContainer,
                        contentColor = fallbackContent,
                    )
                },
                error = {
                    MiniTabFallbackContent(
                        url = tab.url,
                        containerColor = fallbackContainer,
                        contentColor = fallbackContent,
                    )
                },
            )
        } else {
            MiniTabFallbackContent(
                url = tab.url,
                containerColor = fallbackContainer,
                contentColor = fallbackContent,
            )
        }
    }
}

@Composable
private fun MiniTabFallbackContent(
    url: String,
    containerColor: Color,
    contentColor: Color,
) {
    val initial = remember(url) {
        runCatching { URI(url).host }.getOrNull()
            ?.removePrefix("www.")
            ?.firstOrNull()
            ?.uppercase()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        if (!initial.isNullOrBlank()) {
            Text(
                text = initial,
                color = contentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun NewTabSearchPillButton(
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.feature_browser_impl_new_tab_search_button)
    val pillContainerColor = if (isPrivate) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val pillContentColor = if (isPrivate) {
        MaterialTheme.colorScheme.onTertiary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    val size = ButtonDefaults.MediumContainerHeight

    Button(
        onClick = onClick,
        modifier = Modifier.heightIn(size),
        contentPadding = ButtonDefaults.contentPaddingFor(size, hasStartIcon = false),
        colors = ButtonDefaults.buttonColors(
            containerColor = pillContainerColor,
            contentColor = pillContentColor,
        ),
    ) {
        Icon(
            painter = painterResource(LoreIcons.Add),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(size)),
        )
    }
//    Surface(
//        onClick = onClick,
//        modifier = modifier
//            .width(88.dp)
//            .heightIn(size)
//            .semantics {
//                role = Role.Button
//                contentDescription = description
//            },
//        shape = CircleShape,
//        color = pillContainerColor,
//        contentColor = pillContentColor,
//    ) {
//        Box(contentAlignment = Alignment.Center) {
//            Icon(
//                painter = painterResource(LoreIcons.Add),
//                contentDescription = null,
//                modifier = Modifier.size(ButtonDefaults.iconSizeFor(size)),
//            )
//        }
//    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarEmptyPreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 0,
            tabPreviews = emptyList(),
            isPrivate = false,
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarSingleTabPreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 1,
            tabPreviews = listOf(
                TabSummary(
                    id = "t1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
            ),
            isPrivate = false,
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarMultipleTabsPreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 2,
            tabPreviews = listOf(
                TabSummary(
                    id = "t1",
                    url = "https://example.org",
                    title = "Example",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
                TabSummary(
                    id = "t2",
                    url = "https://developer.android.com/compose",
                    title = "Compose",
                    createdAtEpochMs = 1_700_000_001_000L,
                    lastAccessedAtEpochMs = 1_700_000_001_000L,
                ),
            ),
            isPrivate = false,
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarPrivatePreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 2,
            tabPreviews = listOf(
                TabSummary(
                    id = "p1",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                    isPrivate = true,
                ),
                TabSummary(
                    id = "p2",
                    url = "https://wikipedia.org",
                    title = "Wikipedia",
                    createdAtEpochMs = 1_700_000_001_000L,
                    lastAccessedAtEpochMs = 1_700_000_001_000L,
                    isPrivate = true,
                ),
            ),
            isPrivate = true,
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}
