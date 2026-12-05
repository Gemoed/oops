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
package com.common.lore.feature.browser.impl.components.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.common.url.LoreUrlUtils
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.browser.impl.components.chrome.TranslucentSurfaceTokens
import com.common.lore.feature.browser.impl.components.options.horizontalSegmentedShapes

private const val MAX_VISIBLE_EQUAL_PINNED_SITES = 4

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PinnedSitesRow(
    pinnedSites: List<BookmarkItem>,
    isPrivate: Boolean,
    onPinnedSiteClick: (BookmarkItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rawContainerColor = if (isPrivate) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val containerColor = rawContainerColor.copy(
        alpha = TranslucentSurfaceTokens.floatingSheetItemAlpha(
            isDarkSurface = rawContainerColor.luminance() < 0.5f,
        ),
    )
    val itemColors = ListItemDefaults.segmentedColors(
        containerColor = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (pinnedSites.size <= MAX_VISIBLE_EQUAL_PINNED_SITES) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            pinnedSites.forEachIndexed { index, bookmark ->
                PinnedSiteSegmentedItem(
                    bookmark = bookmark,
                    index = index,
                    count = pinnedSites.size,
                    colors = itemColors,
                    onClick = { onPinnedSiteClick(bookmark) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val gap = ListItemDefaults.SegmentedGap
            val itemWidth = ((maxWidth - gap * (MAX_VISIBLE_EQUAL_PINNED_SITES - 1)) / MAX_VISIBLE_EQUAL_PINNED_SITES)
                .coerceAtLeast(0.dp)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                itemsIndexed(
                    items = pinnedSites,
                    key = { _, bookmark -> bookmark.id },
                    contentType = { _, _ -> "pinned-site" },
                ) { index, bookmark ->
                    PinnedSiteSegmentedItem(
                        bookmark = bookmark,
                        index = index,
                        count = pinnedSites.size,
                        colors = itemColors,
                        onClick = { onPinnedSiteClick(bookmark) },
                        modifier = Modifier.width(itemWidth),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PinnedSiteSegmentedItem(
    bookmark: BookmarkItem,
    index: Int,
    count: Int,
    colors: ListItemColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val faviconUrl = remember(bookmark.url) {
        LoreUrlUtils.deriveDefaultFaviconUrl(bookmark.url)
    }
    SegmentedListItem(
        onClick = onClick,
        shapes = horizontalSegmentedShapes(index = index, count = count),
        modifier = modifier,
        colors = colors,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FaviconLeadingIcon(
                faviconUrl = faviconUrl,
                fallbackIcon = LoreIcons.Window,
                fallbackTint = MaterialTheme.colorScheme.onSurfaceVariant,
                iconSize = 24.dp,
            )
            Text(
                text = bookmark.title.ifBlank {
                    LoreUrlUtils.extractDisplayHost(bookmark.url)
                },
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun PinnedSitesRowPreview() {
    LoreTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            PinnedSitesRow(
                pinnedSites = LorePreviewParameterData.sampleBookmarks + BookmarkItem(
                    id = "bm-4",
                    url = "https://www.google.com/search?q=vg",
                    title = "vg - Google Search",
                    createdAtEpochMs = 1_795_740_000_000L,
                ),
                isPrivate = false,
                onPinnedSiteClick = {},
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}
