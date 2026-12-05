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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.common.lore.core.common.url.LoreUrlUtils
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.data.BangCategory
import com.common.lore.core.model.data.BangShortcut
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.core.ui.RoundedScrollingLazyColumn
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.SearchSheetState
import com.common.lore.feature.browser.impl.SearchSheetTarget

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchSheetSuggestionsContent(
    state: SearchSheetState,
    textFieldTextProvider: () -> String,
    onSubmit: (String) -> Unit,
    onHistoryItemClick: (HistoryEntry) -> Unit,
    onDeleteHistoryItem: (HistoryEntry) -> Unit,
    onBookmarkClick: (BookmarkItem) -> Unit,
    onSelectSearchSuggestion: (String) -> Unit,
    onDeleteRecentSearch: (String) -> Unit,
    onOpenClipboardLink: (String) -> Unit,
    onSelectBangSuggestion: (BangShortcut) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var userScrolledAway by remember { mutableStateOf(false) }

    LaunchedEffect(listState) {
        snapshotFlow {
            listState.isScrollInProgress to
                (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)
        }.collect { (scrolling, offsetFromTop) ->
            if (scrolling && offsetFromTop) {
                userScrolledAway = true
            } else if (!offsetFromTop) {
                userScrolledAway = false
            }
        }
    }

    LaunchedEffect(state.query.isBlank(), state.target) {
        userScrolledAway = false
        listState.scrollToItem(0)
    }

    LaunchedEffect(
        state.query,
        state.activeBang,
        state.bangSuggestions,
        state.directNavigationUrl,
        state.pinnedSites,
        state.recentSearches,
        state.searchSuggestions,
        state.bookmarkMatches,
        state.historyItems,
    ) {
        if (!userScrolledAway && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
            listState.scrollToItem(0)
        }
    }

    val slideOffsetPx = with(LocalDensity.current) { 28.dp.roundToPx() }
    val isIncognitoEmpty = state.isPrivate && state.query.isBlank() && state.activeBang == null
    var lastNormalSheetState by remember { mutableStateOf(state) }
    LaunchedEffect(state, isIncognitoEmpty) {
        if (!isIncognitoEmpty) {
            lastNormalSheetState = state
        }
    }

    AnimatedContent(
        targetState = isIncognitoEmpty,
        modifier = modifier,
        transitionSpec = {
            (
                slideInVertically(
                    animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
                ) { slideOffsetPx } +
                    fadeIn(
                        animationSpec = tween(durationMillis = 170, easing = BrowserStandardEasing),
                    ) +
                    scaleIn(
                        initialScale = 0.90f,
                        transformOrigin = TransformOrigin.Center,
                        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
                    )
                ).togetherWith(
                slideOutVertically(
                    animationSpec = tween(durationMillis = 160, easing = BrowserExitEasing),
                ) { slideOffsetPx } +
                    fadeOut(
                        animationSpec = tween(durationMillis = 150, easing = BrowserExitEasing),
                    ) +
                    scaleOut(
                        targetScale = 0.90f,
                        transformOrigin = TransformOrigin.Center,
                        animationSpec = tween(durationMillis = 160, easing = BrowserExitEasing),
                    ),
            ).using(SizeTransform(clip = false))
        },
        label = "SearchSheetIncognitoContent",
    ) { showIncognitoEmpty ->
        if (showIncognitoEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painter = painterResource(LoreIcons.AnonymousFilled),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = stringResource(R.string.feature_browser_impl_gone_incognito_title),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            val contentState = if (isIncognitoEmpty) lastNormalSheetState else state
            val suggestionTypedColor = MaterialTheme.colorScheme.onSurface
            val suggestionSuffixColor = MaterialTheme.colorScheme.outline
            RoundedScrollingLazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = 24.dp,
                    bottomEnd = 24.dp,
                ),
                contentPadding = PaddingValues(top = 2.dp, bottom = 0.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                // Permanent zero-height top anchor prevents Compose LazyColumn key-anchoring from
                // scrolling downward when asynchronous suggestions prepend above the fallback row.
                item(key = "suggestions-top-anchor", contentType = "anchor") {
                    Spacer(modifier = Modifier.height(0.dp))
                }
                if (contentState.query.isBlank() && contentState.activeBang == null) {
                    blankQuerySuggestionItems(
                        contentState = contentState,
                        onBookmarkClick = onBookmarkClick,
                        onOpenClipboardLink = onOpenClipboardLink,
                        onSelectSearchSuggestion = onSelectSearchSuggestion,
                        onDeleteRecentSearch = onDeleteRecentSearch,
                        onHistoryItemClick = onHistoryItemClick,
                        onDeleteHistoryItem = onDeleteHistoryItem,
                    )
                } else {
                    var hasPreviousSection = false
                    if (contentState.bangSuggestions.isNotEmpty() && contentState.activeBang == null) {
                        itemsIndexed(
                            items = contentState.bangSuggestions,
                            key = { _, suggestion ->
                                "bang:${suggestion.shortcut.id}:${suggestion.shortcut.trigger}"
                            },
                            contentType = { _, _ -> "bang-suggestion" },
                        ) { index, suggestion ->
                            val shortcut = suggestion.shortcut
                            val isAi = shortcut.category == BangCategory.AI
                            val actionSubtitle = stringResource(
                                if (isAi) {
                                    R.string.feature_browser_impl_bang_ask_label
                                } else {
                                    R.string.feature_browser_impl_bang_search_label
                                },
                                shortcut.siteName,
                            )
                            SearchSheetListItem(
                                title = shortcut.siteName,
                                subtitle = actionSubtitle,
                                index = index,
                                count = contentState.bangSuggestions.size,
                                leadingContent = {
                                    LeadingDrawableIcon(
                                        icon = if (isAi) {
                                            LoreIcons.SearchIntelligence
                                        } else {
                                            LoreIcons.MagnifyingGlass
                                        },
                                        tint = if (isAi) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                    )
                                },
                                trailingContent = {
                                    BangTriggerBadge(
                                        trigger = shortcut.trigger,
                                        isAi = isAi,
                                    )
                                },
                                onClick = { onSelectBangSuggestion(shortcut) },
                                isPrivate = contentState.isPrivate,
                                modifier = Modifier.suggestionAnimateItem(this),
                            )
                        }
                        hasPreviousSection = true
                    }

                    contentState.directNavigationUrl?.let { directUrl ->
                        item(key = "direct-url", contentType = "direct-url") {
                            val faviconUrl = remember(directUrl) {
                                LoreUrlUtils.deriveDefaultFaviconUrl(directUrl)
                            }
                            SearchSheetListItem(
                                title = stringResource(R.string.feature_browser_impl_go_to_url, directUrl),
                                subtitle = directUrl,
                                index = 0,
                                count = 1,
                                leadingContent = {
                                    FaviconLeadingIcon(
                                        faviconUrl = faviconUrl,
                                        fallbackIcon = LoreIcons.History,
                                        fallbackTint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                onClick = { onSubmit(textFieldTextProvider()) },
                                isPrivate = contentState.isPrivate,
                                modifier = Modifier.suggestionAnimateItem(this),
                            )
                        }
                        hasPreviousSection = true
                    }

                    if (contentState.recentSearches.isNotEmpty()) {
                        val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                        itemsIndexed(
                            items = contentState.recentSearches,
                            key = { _, recent -> "recent-match:${recent.query}" },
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
                                modifier = Modifier
                                    .padding(top = if (index == 0) sectionGap else 0.dp)
                                    .suggestionAnimateItem(this),
                            )
                        }
                        hasPreviousSection = true
                    }

                    if (contentState.searchSuggestions.isNotEmpty()) {
                        val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                        itemsIndexed(
                            items = contentState.searchSuggestions,
                            key = { _, suggestion -> "suggest:${suggestion.query}" },
                            contentType = { _, _ -> "search-suggestion" },
                        ) { index, suggestion ->
                            val styledTitle = remember(
                                suggestion.query,
                                contentState.query,
                                suggestionTypedColor,
                                suggestionSuffixColor,
                            ) {
                                buildSearchSuggestionAnnotatedString(
                                    suggestion = suggestion.query,
                                    query = contentState.query,
                                    typedColor = suggestionTypedColor,
                                    suggestionSuffixColor = suggestionSuffixColor,
                                )
                            }
                            SearchSheetListItem(
                                title = styledTitle,
                                subtitle = null,
                                index = index,
                                count = contentState.searchSuggestions.size,
                                leadingContent = {
                                    LeadingDrawableIcon(
                                        icon = LoreIcons.MagnifyingGlass,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                onClick = { onSelectSearchSuggestion(suggestion.query) },
                                isPrivate = contentState.isPrivate,
                                modifier = Modifier
                                    .padding(top = if (index == 0) sectionGap else 0.dp)
                                    .suggestionAnimateItem(this),
                            )
                        }
                        hasPreviousSection = true
                    }

                    if (contentState.bookmarkMatches.isNotEmpty()) {
                        val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                        itemsIndexed(
                            items = contentState.bookmarkMatches,
                            key = { _, bookmark -> "bm:${bookmark.id}" },
                            contentType = { _, _ -> "bookmark" },
                        ) { index, bookmark ->
                            val faviconUrl = remember(bookmark.url) {
                                LoreUrlUtils.deriveDefaultFaviconUrl(bookmark.url)
                            }
                            SearchSheetListItem(
                                title = bookmark.title.ifBlank { bookmark.url },
                                subtitle = bookmark.url,
                                index = index,
                                count = contentState.bookmarkMatches.size,
                                leadingContent = {
                                    FaviconLeadingIcon(
                                        faviconUrl = faviconUrl,
                                        fallbackIcon = LoreIcons.Window,
                                        fallbackTint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                onClick = { onBookmarkClick(bookmark) },
                                isPrivate = contentState.isPrivate,
                                modifier = Modifier
                                    .padding(top = if (index == 0) sectionGap else 0.dp)
                                    .suggestionAnimateItem(this),
                            )
                        }
                        hasPreviousSection = true
                    }

                    if (contentState.historyItems.isNotEmpty()) {
                        val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                        itemsIndexed(
                            items = contentState.historyItems,
                            key = { _, entry -> "hist:${entry.id}" },
                            contentType = { _, _ -> "history" },
                        ) { index, entry ->
                            val faviconUrl = remember(entry.url) {
                                LoreUrlUtils.deriveDefaultFaviconUrl(entry.url)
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
                                        fallbackIcon = LoreIcons.History,
                                    )
                                },
                                onClick = { onHistoryItemClick(entry) },
                                onDelete = { onDeleteHistoryItem(entry) },
                                isPrivate = contentState.isPrivate,
                                modifier = Modifier
                                    .padding(top = if (index == 0) sectionGap else 0.dp)
                                    .suggestionAnimateItem(this),
                            )
                        }
                        hasPreviousSection = true
                    }

                    val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                    val activeBang = contentState.activeBang
                    item(key = "search-engine-action", contentType = "search-action") {
                        val isAiBang = activeBang?.category == BangCategory.AI
                        val actionTitle = when {
                            activeBang != null && isAiBang -> stringResource(
                                R.string.feature_browser_impl_bang_ask_label,
                                activeBang.siteName,
                            )

                            activeBang != null -> stringResource(
                                R.string.feature_browser_impl_bang_search_label,
                                activeBang.siteName,
                            )

                            else -> stringResource(
                                R.string.feature_browser_impl_search_with_engine,
                                contentState.searchEngineName,
                            )
                        }
                        SearchSheetListItem(
                            title = actionTitle,
                            subtitle = contentState.query.trim().ifEmpty {
                                activeBang?.let { "!${it.trigger}" }
                            },
                            index = 0,
                            count = 1,
                            leadingContent = {
                                LeadingDrawableIcon(
                                    icon = if (isAiBang) {
                                        LoreIcons.SearchIntelligence
                                    } else {
                                        LoreIcons.MagnifyingGlass
                                    },
                                    tint = if (contentState.isPrivate || isAiBang) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                            },
                            trailingContent = activeBang?.let { bang ->
                                {
                                    BangTriggerBadge(
                                        trigger = bang.trigger,
                                        isAi = isAiBang,
                                    )
                                }
                            },
                            onClick = { onSubmit(contentState.query) },
                            isPrivate = contentState.isPrivate,
                            modifier = Modifier
                                .padding(top = sectionGap)
                                .suggestionAnimateItem(this),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BangTriggerBadge(
    trigger: String,
    isAi: Boolean,
) {
    Surface(
        shape = CircleShape,
        color = if (isAi) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = if (isAi) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
    ) {
        Text(
            text = "!$trigger",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun Modifier.suggestionAnimateItem(scope: LazyItemScope): Modifier = with(scope) {
    animateItem(
        fadeInSpec = tween(durationMillis = 150, easing = BrowserStandardEasing),
        placementSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        fadeOutSpec = tween(durationMillis = 120, easing = BrowserExitEasing),
    )
}

internal fun buildSearchSuggestionAnnotatedString(
    suggestion: String,
    query: String,
    typedColor: Color,
    suggestionSuffixColor: Color,
): AnnotatedString {
    if (query.isBlank() || !suggestion.startsWith(query, ignoreCase = true) || query.length >= suggestion.length) {
        return AnnotatedString(suggestion)
    }
    return buildAnnotatedString {
        withStyle(SpanStyle(color = typedColor)) {
            append(suggestion.substring(0, query.length))
        }
        withStyle(SpanStyle(color = suggestionSuffixColor)) {
            append(suggestion.substring(query.length))
        }
    }
}

@ThemePreviews
@Composable
private fun SearchSheetSuggestionsContentPreview() {
    LoreTheme {
        SearchSheetSuggestionsContent(
            state = SearchSheetState(
                target = SearchSheetTarget.NEW_TAB,
                query = "",
                isPrivate = false,
                pinnedSites = LorePreviewParameterData.sampleBookmarks,
                historyItems = LorePreviewParameterData.sampleHistoryEntries,
            ),
            textFieldTextProvider = { "" },
            onSubmit = {},
            onHistoryItemClick = {},
            onDeleteHistoryItem = {},
            onBookmarkClick = {},
            onSelectSearchSuggestion = {},
            onDeleteRecentSearch = {},
            onOpenClipboardLink = {},
        )
    }
}

@ThemePreviews
@Composable
private fun SearchSheetSuggestionsWithQueryPreview() {
    LoreTheme {
        SearchSheetSuggestionsContent(
            state = SearchSheetState(
                target = SearchSheetTarget.NEW_TAB,
                query = "compose",
                isPrivate = false,
                searchSuggestions = listOf(
                    AddressBarSuggestion.SearchSuggestion("compose material 3"),
                    AddressBarSuggestion.SearchSuggestion("compose navigation 3"),
                    AddressBarSuggestion.SearchSuggestion("android compose"),
                ),
            ),
            textFieldTextProvider = { "compose" },
            onSubmit = {},
            onHistoryItemClick = {},
            onDeleteHistoryItem = {},
            onBookmarkClick = {},
            onSelectSearchSuggestion = {},
            onDeleteRecentSearch = {},
            onOpenClipboardLink = {},
        )
    }
}
