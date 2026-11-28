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

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.SearchSheetState
import com.common.lore.feature.browser.impl.SearchSheetTarget

/**
 * New Tab / Search Bottom Sheet opened from the bottom bar `+` button (or URL edit tap in Page Options).
 * Displays a search/URL pill with an optional right-side Private Mode toggle and a swipe-to-delete
 * browsing history list directly beneath it.
 */
@Composable
internal fun NewTabSearchBottomSheet(
    state: SearchSheetState,
    onDismiss: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onClearQuery: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    onSubmit: (String) -> Unit,
    onHistoryItemClick: (HistoryEntry) -> Unit,
    onDeleteHistoryItem: (HistoryEntry) -> Unit,
    onBookmarkClick: (BookmarkItem) -> Unit,
    onSelectSearchSuggestion: (String) -> Unit = onSubmit,
    onDeleteRecentSearch: (String) -> Unit = {},
    onOpenClipboardLink: (String) -> Unit = onSelectSearchSuggestion,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val isInspectionMode = LocalInspectionMode.current

    var fieldValue by remember(state.target) {
        val initialSelection = if (state.target == SearchSheetTarget.EDIT_CURRENT_TAB) {
            TextRange(0, state.query.length)
        } else {
            TextRange(state.query.length)
        }
        mutableStateOf(TextFieldValue(text = state.query, selection = initialSelection))
    }
    var lastUserTypedLength by remember(state.target) { mutableStateOf(state.query.length) }
    var isDeleting by remember(state.target) { mutableStateOf(false) }

    LaunchedEffect(state.query, state.urlAutocomplete) {
        val autocomplete = state.urlAutocomplete
        if (!isDeleting &&
            autocomplete != null &&
            autocomplete.input == state.query &&
            state.query.isNotEmpty()
        ) {
            val fullText = autocomplete.input + autocomplete.completionSuffix
            fieldValue = TextFieldValue(
                text = fullText,
                selection = TextRange(autocomplete.input.length, fullText.length),
            )
        } else if (fieldValue.text != state.query && !fieldValue.text.startsWith(state.query)) {
            fieldValue = TextFieldValue(
                text = state.query,
                selection = TextRange(state.query.length),
            )
        }
    }

    LaunchedEffect(Unit) {
        if (!isInspectionMode) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val sheetContainerColor = if (state.isPrivate) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    LoreBottomSheet(
        onDismiss = onDismiss,
        containerColor = sheetContainerColor,
        modifier = modifier,
    ) {
        SearchSheetInputPill(
            fieldValue = fieldValue,
            onValueChange = { updated ->
                val deleted = updated.text.length < lastUserTypedLength ||
                    (updated.text == state.query && fieldValue.selection.length > 0 && updated.selection.length == 0)
                isDeleting = deleted
                lastUserTypedLength = updated.text.length
                fieldValue = updated
                onQueryChanged(updated.text)
            },
            isPrivate = state.isPrivate,
            canTogglePrivate = state.canTogglePrivate,
            focusRequester = focusRequester,
            onClearQuery = {
                isDeleting = false
                lastUserTypedLength = 0
                fieldValue = TextFieldValue("")
                onClearQuery()
            },
            onTogglePrivateMode = onTogglePrivateMode,
            onSubmit = { onSubmit(fieldValue.text) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 420.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.query.isBlank()) {
                state.clipboardLink?.let { copied ->
                    item(key = "clipboard-link") {
                        SheetActionRow(
                            icon = LoreIcons.Link,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = stringResource(R.string.feature_browser_impl_clipboard_link_title),
                            subtitle = copied.url,
                            onClick = { onOpenClipboardLink(copied.url) },
                        )
                    }
                }
                if (state.recentSearches.isNotEmpty() && !state.isPrivate) {
                    item(key = "recent-searches-header") {
                        Text(
                            text = stringResource(R.string.feature_browser_impl_recent_searches_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    items(
                        items = state.recentSearches,
                        key = { "recent:${it.query}" },
                    ) { recent ->
                        RecentSearchRow(
                            query = recent.query,
                            onClick = { onSelectSearchSuggestion(recent.query) },
                            onDelete = { onDeleteRecentSearch(recent.query) },
                        )
                    }
                }
                if (state.isPrivate) {
                    item(key = "private-empty-hint") {
                        SheetEmptyState(
                            icon = LoreIcons.VisibilityOff,
                            message = stringResource(R.string.feature_browser_impl_private_sheet_hint),
                        )
                    }
                } else if (state.historyItems.isEmpty() && state.recentSearches.isEmpty()) {
                    item(key = "empty-history") {
                        SheetEmptyState(
                            icon = LoreIcons.History,
                            message = stringResource(R.string.feature_browser_impl_empty_history),
                        )
                    }
                } else if (state.historyItems.isNotEmpty()) {
                    item(key = "recent-history-header") {
                        Text(
                            text = stringResource(R.string.feature_browser_impl_recent_history_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    items(
                        items = state.historyItems,
                        key = { it.id },
                    ) { entry ->
                        SwipeableSheetHistoryRow(
                            entry = entry,
                            onClick = { onHistoryItemClick(entry) },
                            onDelete = { onDeleteHistoryItem(entry) },
                        )
                    }
                }
            } else {
                state.directNavigationUrl?.let { directUrl ->
                    item(key = "direct-url") {
                        SheetActionRow(
                            icon = LoreIcons.GlobeFilled,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = stringResource(R.string.feature_browser_impl_go_to_url, directUrl),
                            subtitle = directUrl,
                            onClick = { onSubmit(fieldValue.text) },
                        )
                    }
                }

                if (state.recentSearches.isNotEmpty()) {
                    items(
                        items = state.recentSearches,
                        key = { "recent-match:${it.query}" },
                    ) { recent ->
                        RecentSearchRow(
                            query = recent.query,
                            onClick = { onSelectSearchSuggestion(recent.query) },
                            onDelete = { onDeleteRecentSearch(recent.query) },
                        )
                    }
                }

                if (state.searchSuggestions.isNotEmpty()) {
                    items(
                        items = state.searchSuggestions,
                        key = { "suggest:${it.query}" },
                    ) { suggestion ->
                        SheetActionRow(
                            icon = LoreIcons.Search,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = suggestion.query,
                            subtitle = state.searchEngineName,
                            onClick = { onSelectSearchSuggestion(suggestion.query) },
                        )
                    }
                }

                if (state.bookmarkMatches.isNotEmpty()) {
                    items(
                        items = state.bookmarkMatches,
                        key = { "bm:${it.id}" },
                    ) { bookmark ->
                        SheetActionRow(
                            icon = LoreIcons.Bookmark,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = bookmark.title.ifBlank { bookmark.url },
                            subtitle = bookmark.url,
                            onClick = { onBookmarkClick(bookmark) },
                        )
                    }
                }

                if (state.historyItems.isNotEmpty()) {
                    items(
                        items = state.historyItems,
                        key = { "hist:${it.id}" },
                    ) { entry ->
                        SwipeableSheetHistoryRow(
                            entry = entry,
                            onClick = { onHistoryItemClick(entry) },
                            onDelete = { onDeleteHistoryItem(entry) },
                        )
                    }
                }

                item(key = "search-engine-action") {
                    SheetActionRow(
                        icon = if (state.isPrivate) LoreIcons.VisibilityOff else LoreIcons.Search,
                        iconTint = if (state.isPrivate) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        title = stringResource(
                            R.string.feature_browser_impl_search_with_engine,
                            state.searchEngineName,
                        ),
                        subtitle = state.query.trim(),
                        onClick = { onSubmit(state.query) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSheetInputPill(
    fieldValue: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    isPrivate: Boolean,
    canTogglePrivate: Boolean,
    focusRequester: FocusRequester,
    onClearQuery: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillColor = if (isPrivate) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val pillContentColor = if (isPrivate) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val hintColor = if (isPrivate) {
        MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = pillColor,
        contentColor = pillContentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(if (isPrivate) LoreIcons.VisibilityOff else LoreIcons.Search),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = hintColor,
            )
            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (fieldValue.text.isEmpty()) {
                    Text(
                        text = stringResource(
                            if (isPrivate) {
                                R.string.feature_browser_impl_search_private_placeholder
                            } else {
                                R.string.feature_browser_impl_address_bar_placeholder
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = hintColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = fieldValue,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = pillContentColor),
                    cursorBrush = SolidColor(
                        if (isPrivate) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { onSubmit() },
                        onSearch = { onSubmit() },
                        onDone = { onSubmit() },
                    ),
                )
            }

            if (fieldValue.text.isNotEmpty()) {
                IconButton(onClick = onClearQuery) {
                    Icon(
                        painter = painterResource(LoreIcons.Close),
                        contentDescription = stringResource(R.string.feature_browser_impl_clear_input),
                        tint = hintColor,
                    )
                }
            }

            if (canTogglePrivate) {
                val toggleDescription = stringResource(
                    if (isPrivate) {
                        R.string.feature_browser_impl_private_toggle_on
                    } else {
                        R.string.feature_browser_impl_private_toggle_off
                    },
                )
                IconButton(
                    onClick = onTogglePrivateMode,
                    modifier = Modifier.semantics { contentDescription = toggleDescription },
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (isPrivate) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(LoreIcons.VisibilityOff),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (isPrivate) {
                                MaterialTheme.colorScheme.onTertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentSearchRow(
    query: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(LoreIcons.History),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = query,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(LoreIcons.Close),
                    contentDescription = stringResource(R.string.feature_browser_impl_delete_recent_search),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SwipeableSheetHistoryRow(
    entry: HistoryEntry,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            onDelete()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier.fillMaxWidth(),
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    painter = painterResource(LoreIcons.Delete),
                    contentDescription = stringResource(R.string.feature_browser_impl_delete_history_item),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        SheetActionRow(
            icon = LoreIcons.History,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = entry.title.ifBlank { stringResource(R.string.feature_browser_impl_untitled_page) },
            subtitle = entry.url,
            onClick = onClick,
        )
    }
}

@Composable
private fun SheetActionRow(
    @DrawableRes icon: Int,
    iconTint: androidx.compose.ui.graphics.Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SheetEmptyState(
    @DrawableRes icon: Int,
    message: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

internal class SearchSheetPreviewParameterProvider : PreviewParameterProvider<SearchSheetState> {
    override val values: Sequence<SearchSheetState> = sequenceOf(
        SearchSheetState(
            target = SearchSheetTarget.NEW_TAB,
            query = "",
            isPrivate = false,
            canTogglePrivate = true,
            historyItems = LorePreviewParameterData.sampleHistoryEntries,
            searchEngineName = "Google",
        ),
        SearchSheetState(
            target = SearchSheetTarget.NEW_TAB,
            query = "",
            isPrivate = false,
            canTogglePrivate = true,
            historyItems = emptyList(),
            searchEngineName = "Google",
        ),
        SearchSheetState(
            target = SearchSheetTarget.NEW_TAB,
            query = "",
            isPrivate = true,
            canTogglePrivate = true,
            historyItems = emptyList(),
            searchEngineName = "DuckDuckGo",
        ),
        SearchSheetState(
            target = SearchSheetTarget.NEW_TAB,
            query = "kotlin",
            isPrivate = true,
            canTogglePrivate = true,
            historyItems = listOf(LorePreviewParameterData.sampleHistoryEntries[1]),
            bookmarkMatches = listOf(LorePreviewParameterData.sampleBookmarks.first()),
            directNavigationUrl = null,
            searchEngineName = "DuckDuckGo",
        ),
        SearchSheetState(
            target = SearchSheetTarget.EDIT_CURRENT_TAB,
            query = "https://developer.android.com/compose",
            isPrivate = false,
            canTogglePrivate = false,
            historyItems = listOf(LorePreviewParameterData.sampleHistoryEntries.first()),
            directNavigationUrl = "https://developer.android.com/compose",
            searchEngineName = "Google",
        ),
    )
}

@ThemePreviews
@Composable
private fun NewTabSearchBottomSheetPreview(
    @PreviewParameter(SearchSheetPreviewParameterProvider::class)
    state: SearchSheetState,
) {
    LoreTheme {
        NewTabSearchBottomSheet(
            state = state,
            onDismiss = {},
            onQueryChanged = {},
            onClearQuery = {},
            onTogglePrivateMode = {},
            onSubmit = {},
            onHistoryItemClick = {},
            onDeleteHistoryItem = {},
            onBookmarkClick = {},
        )
    }
}
