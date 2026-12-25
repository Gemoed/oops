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
package com.common.oops.feature.browser.impl.components.search

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.model.browser.BookmarkItem
import com.common.oops.core.model.browser.HistoryEntry
import com.common.oops.feature.browser.impl.R
import com.common.oops.feature.browser.impl.SearchSheetState

internal fun LazyListScope.blankQuerySuggestionItems(
    contentState: SearchSheetState,
    onBookmarkClick: (BookmarkItem) -> Unit,
    onOpenClipboardLink: (String) -> Unit,
    onSelectSearchSuggestion: (String) -> Unit,
    onDeleteRecentSearch: (String) -> Unit,
    onHistoryItemClick: (HistoryEntry) -> Unit,
    onDeleteHistoryItem: (HistoryEntry) -> Unit,
) {
    var hasPreviousSection = false

    blankQuerySectionPlan(contentState).forEach { section ->
        when (section) {
            BlankQueryLocalSection.CLIPBOARD -> {
                val copied = contentState.clipboardLink ?: return@forEach
                item(key = "clipboard-link", contentType = "clipboard") {
                    SearchSheetListItem(
                        title = stringResource(R.string.feature_browser_impl_clipboard_link_title),
                        subtitle = copied.url,
                        index = 0,
                        count = 1,
                        leadingContent = {
                            LeadingDrawableIcon(
                                icon = OopsIcons.Link2,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        onClick = { onOpenClipboardLink(copied.url) },
                        isPrivate = contentState.isPrivate,
                        modifier = Modifier.animateItem(),
                    )
                }
                hasPreviousSection = true
            }

            BlankQueryLocalSection.PINNED -> {
                val topGap = if (hasPreviousSection) 16.dp else 0.dp
                item(key = "pinned-sites-header", contentType = "header") {
                    Text(
                        text = stringResource(R.string.feature_browser_impl_pinned_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = 8.dp,
                            end = 8.dp,
                            top = topGap + 2.dp,
                            bottom = 4.dp,
                        ),
                    )
                }
                item(key = "pinned-sites-row", contentType = "pinned-sites") {
                    PinnedSitesRow(
                        pinnedSites = contentState.pinnedSites,
                        isPrivate = contentState.isPrivate,
                        onPinnedSiteClick = onBookmarkClick,
                        modifier = Modifier.animateItem(),
                    )
                }
                hasPreviousSection = true
            }

            BlankQueryLocalSection.RECENT_SEARCHES -> {
                val topGap = if (hasPreviousSection) 16.dp else 0.dp
                item(key = "recent-searches-header", contentType = "header") {
                    Text(
                        text = stringResource(R.string.feature_browser_impl_recent_searches_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = 8.dp,
                            end = 8.dp,
                            top = topGap + 2.dp,
                            bottom = 4.dp,
                        ),
                    )
                }
                itemsIndexed(
                    items = contentState.recentSearches,
                    key = { _, recent -> "recent:${recent.query}" },
                    contentType = { _, _ -> "recent-search" },
                ) { index, recent ->
                    SwipeableSearchSheetListItem(
                        title = recent.query,
                        subtitle = null,
                        index = index,
                        count = contentState.recentSearches.size,
                        leadingContent = {
                            RecentSearchLeadingIcon(recent = recent)
                        },
                        onClick = { onSelectSearchSuggestion(recent.query) },
                        onDelete = { onDeleteRecentSearch(recent.query) },
                        isPrivate = contentState.isPrivate,
                        modifier = Modifier.animateItem(),
                    )
                }
                hasPreviousSection = true
            }

            BlankQueryLocalSection.RECENT_HISTORY -> {
                val topGap = if (hasPreviousSection) 16.dp else 0.dp
                item(key = "recent-history-header", contentType = "header") {
                    Text(
                        text = stringResource(R.string.feature_browser_impl_recent_history_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = 8.dp,
                            end = 8.dp,
                            top = topGap + 2.dp,
                            bottom = 4.dp,
                        ),
                    )
                }
                itemsIndexed(
                    items = contentState.historyItems,
                    key = { _, entry -> entry.id },
                    contentType = { _, _ -> "history" },
                ) { index, entry ->
                    val faviconUrl = remember(entry.url) {
                        OopsUrlUtils.deriveDefaultFaviconUrl(entry.url)
                    }
                    SwipeableSearchSheetListItem(
                        title = entry.title.ifBlank {
                            stringResource(R.string.feature_browser_impl_untitled_page)
                        },
                        subtitle = entry.url,
                        index = index,
                        count = contentState.historyItems.size,
                        leadingContent = {
                            FaviconLeadingIcon(
                                faviconUrl = faviconUrl,
                                fallbackIcon = OopsIcons.History,
                            )
                        },
                        onClick = { onHistoryItemClick(entry) },
                        onDelete = { onDeleteHistoryItem(entry) },
                        isPrivate = contentState.isPrivate,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}
