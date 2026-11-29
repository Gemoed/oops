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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.browser.UrlAutocompleteResult
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.core.ui.RoundedScrollingLazyColumn
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.SearchSheetState
import com.common.lore.feature.browser.impl.SearchSheetTarget
import java.net.URI

@Stable
internal class SearchInputController(
    val textFieldState: TextFieldState,
    private val onResetText: (text: String, selectAll: Boolean) -> Unit,
    private val onClearAction: () -> Unit,
) {
    fun resetText(text: String, selectAll: Boolean) = onResetText(text, selectAll)
    fun clear() = onClearAction()
}

@Composable
internal fun rememberSearchInputController(
    sessionKey: Any,
    initialQuery: String,
    selectAllOnInit: Boolean,
    syncedQuery: String,
    urlAutocomplete: UrlAutocompleteResult?,
    enabled: Boolean,
    onQueryChanged: (String) -> Unit,
    onClearQuery: () -> Unit,
): SearchInputController {
    val initialSelection = remember(sessionKey) {
        if (selectAllOnInit) {
            TextRange(0, initialQuery.length)
        } else {
            TextRange(initialQuery.length)
        }
    }
    val textFieldState = remember(sessionKey) {
        TextFieldState(initialText = initialQuery, initialSelection = initialSelection)
    }
    var lastUserTypedLength by remember(sessionKey) { mutableIntStateOf(initialQuery.length) }
    var isDeleting by remember(sessionKey) { mutableStateOf(false) }
    var programmaticText by remember(sessionKey) { mutableStateOf<String?>(initialQuery) }
    var programmaticSelection by remember(sessionKey) { mutableStateOf<TextRange?>(initialSelection) }
    val latestQuery by rememberUpdatedState(syncedQuery)
    val latestEnabled by rememberUpdatedState(enabled)

    LaunchedEffect(sessionKey) {
        var previousText = initialQuery
        var previousSelection = initialSelection
        snapshotFlow { textFieldState.text.toString() to textFieldState.selection }
            .collect { (text, selection) ->
                if (!latestEnabled) {
                    previousText = text
                    previousSelection = selection
                    return@collect
                }
                if (text == programmaticText && selection == programmaticSelection) {
                    programmaticText = null
                    programmaticSelection = null
                    previousText = text
                    previousSelection = selection
                    return@collect
                }
                val deleted = text.length < lastUserTypedLength ||
                    (text == latestQuery && previousSelection.length > 0 && selection.length == 0)
                if (text != previousText) {
                    isDeleting = deleted
                    lastUserTypedLength = text.length
                    if (text != latestQuery) {
                        onQueryChanged(text)
                    }
                } else if (deleted) {
                    isDeleting = true
                }
                previousText = text
                previousSelection = selection
            }
    }

    LaunchedEffect(enabled, syncedQuery, urlAutocomplete) {
        if (!enabled) return@LaunchedEffect
        val autocomplete = urlAutocomplete
        val currentText = textFieldState.text.toString()
        val currentSelection = textFieldState.selection
        if (!isDeleting &&
            autocomplete != null &&
            autocomplete.input == syncedQuery &&
            syncedQuery.isNotEmpty()
        ) {
            val fullText = autocomplete.input + autocomplete.completionSuffix
            val targetSelection = TextRange(autocomplete.input.length, fullText.length)
            if (currentText != fullText || currentSelection != targetSelection) {
                programmaticText = fullText
                programmaticSelection = targetSelection
                textFieldState.edit {
                    replace(0, length, fullText)
                    selection = targetSelection
                }
            }
        } else if (currentText != syncedQuery && !currentText.startsWith(syncedQuery)) {
            val targetSelection = TextRange(syncedQuery.length)
            programmaticText = syncedQuery
            programmaticSelection = targetSelection
            textFieldState.edit {
                replace(0, length, syncedQuery)
                selection = targetSelection
            }
        }
    }

    return remember(sessionKey, textFieldState) {
        SearchInputController(
            textFieldState = textFieldState,
            onResetText = { text, selectAll ->
                isDeleting = false
                lastUserTypedLength = text.length
                val targetSelection = if (selectAll) TextRange(0, text.length) else TextRange(text.length)
                programmaticText = text
                programmaticSelection = targetSelection
                textFieldState.edit {
                    replace(0, length, text)
                    selection = targetSelection
                }
            },
            onClearAction = {
                isDeleting = false
                lastUserTypedLength = 0
                programmaticText = ""
                programmaticSelection = TextRange.Zero
                textFieldState.clearText()
                onClearQuery()
            },
        )
    }
}

/**
 * New Tab / Search Bottom Sheet opened from the bottom bar `+` button (or URL edit tap in Page Options).
 * Displays a search/URL pill with an optional right-side Private Mode toggle and a swipe-to-delete
 * browsing history list directly beneath it.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    startExpanded: Boolean = false,
    exitMode: SheetExitMode? = null,
    onExitAnimationFinished: () -> Unit = {},
    onCommitNavigation: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isInspectionMode = LocalInspectionMode.current

    val inputController = rememberSearchInputController(
        sessionKey = state.target,
        initialQuery = state.query,
        selectAllOnInit = state.target == SearchSheetTarget.EDIT_CURRENT_TAB,
        syncedQuery = state.query,
        urlAutocomplete = state.urlAutocomplete,
        enabled = exitMode == null,
        onQueryChanged = onQueryChanged,
        onClearQuery = onClearQuery,
    )

    LaunchedEffect(focusRequester, exitMode) {
        if (!isInspectionMode && exitMode == null) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val dispatchCommit: (action: () -> Unit) -> Unit = { action ->
        keyboardController?.hide()
        focusManager.clearFocus()
        onCommitNavigation?.invoke()
        action()
    }

    val sheetContainerColor by animateColorAsState(
        targetValue = if (state.isPrivate) {
            MaterialTheme.colorScheme.surfaceDim
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "SearchSheetContainerColor",
    )

    LoreBottomSheet(
        onDismiss = onDismiss,
        containerColor = sheetContainerColor,
        scrimColor = scrimColor,
        startExpanded = startExpanded,
        handleBackPress = exitMode == null,
        exitMode = exitMode,
        onExitAnimationFinished = onExitAnimationFinished,
        modifier = modifier,
    ) {
        SearchInputPill(
            state = inputController.textFieldState,
            isPrivate = state.isPrivate,
            canTogglePrivate = state.canTogglePrivate,
            focusRequester = focusRequester,
            onClearQuery = inputController::clear,
            onTogglePrivateMode = onTogglePrivateMode,
            onSubmit = {
                val raw = inputController.textFieldState.text.toString()
                if (raw.isNotBlank()) {
                    dispatchCommit { onSubmit(raw) }
                }
            },
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )

        Spacer(modifier = Modifier.height(8.dp))

        SearchSheetSuggestionsContent(
            state = state,
            textFieldTextProvider = { inputController.textFieldState.text.toString() },
            onSubmit = { raw ->
                if (raw.isNotBlank()) {
                    dispatchCommit { onSubmit(raw) }
                }
            },
            onHistoryItemClick = { entry ->
                if (entry.url.isNotBlank()) {
                    dispatchCommit { onHistoryItemClick(entry) }
                }
            },
            onDeleteHistoryItem = onDeleteHistoryItem,
            onBookmarkClick = { bookmark ->
                if (bookmark.url.isNotBlank()) {
                    dispatchCommit { onBookmarkClick(bookmark) }
                }
            },
            onSelectSearchSuggestion = { query ->
                if (query.isNotBlank()) {
                    dispatchCommit { onSelectSearchSuggestion(query) }
                }
            },
            onDeleteRecentSearch = onDeleteRecentSearch,
            onOpenClipboardLink = { url ->
                if (url.isNotBlank()) {
                    dispatchCommit { onOpenClipboardLink(url) }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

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

    LaunchedEffect(state.query) {
        userScrolledAway = false
        listState.scrollToItem(0)
    }

    LaunchedEffect(
        state.directNavigationUrl,
        state.recentSearches,
        state.searchSuggestions,
        state.bookmarkMatches,
        state.historyItems,
    ) {
        if (!userScrolledAway) {
            listState.scrollToItem(0)
        }
    }

    val visibleBottomPadding = WindowInsets.navigationBars
        .union(WindowInsets.ime)
        .asPaddingValues()
        .calculateBottomPadding()
    val listBottomPadding = visibleBottomPadding + 16.dp
    val slideOffsetPx = with(LocalDensity.current) { 28.dp.roundToPx() }
    val isIncognitoEmpty = state.isPrivate && state.query.isBlank()
    var lastNormalSheetState by remember { mutableStateOf(state) }
    if (!isIncognitoEmpty) {
        lastNormalSheetState = state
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
                    .padding(horizontal = 24.dp)
                    .padding(bottom = visibleBottomPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.feature_browser_impl_gone_incognito_title),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            val contentState = if (isIncognitoEmpty) lastNormalSheetState else state
            RoundedScrollingLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = listBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                var hasPreviousSection = false

                if (contentState.query.isBlank()) {
                    contentState.clipboardLink?.let { copied ->
                        item(key = "clipboard-link") {
                            SearchSheetListItem(
                                title = stringResource(R.string.feature_browser_impl_clipboard_link_title),
                                subtitle = copied.url,
                                index = 0,
                                count = 1,
                                leadingContent = {
                                    LeadingDrawableIcon(
                                        icon = LoreIcons.ChainLink,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                onClick = { onOpenClipboardLink(copied.url) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        hasPreviousSection = true
                    }
                    if (contentState.recentSearches.isNotEmpty()) {
                        val topGap = if (hasPreviousSection) 12.dp else 0.dp
                        item(key = "recent-searches-header") {
                            Text(
                                text = stringResource(R.string.feature_browser_impl_recent_searches_header),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = topGap + 2.dp,
                                    bottom = 4.dp,
                                ),
                            )
                        }
                        itemsIndexed(
                            items = contentState.recentSearches,
                            key = { _, recent -> "recent:${recent.query}" },
                        ) { index, recent ->
                            SwipeableSearchSheetListItem(
                                title = recent.query,
                                subtitle = null,
                                index = index,
                                count = contentState.recentSearches.size,
                                leadingContent = {
                                    FaviconLeadingIcon(
                                        faviconUrl = contentState.searchEngineFaviconUrl,
                                        fallbackIcon = LoreIcons.MagnifyingGlass,
                                    )
                                },
                                onClick = { onSelectSearchSuggestion(recent.query) },
                                onDelete = { onDeleteRecentSearch(recent.query) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        hasPreviousSection = true
                    }
                    if (contentState.historyItems.isNotEmpty()) {
                        val topGap = if (hasPreviousSection) 12.dp else 0.dp
                        item(key = "recent-history-header") {
                            Text(
                                text = stringResource(R.string.feature_browser_impl_recent_history_header),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = topGap + 2.dp,
                                    bottom = 4.dp,
                                ),
                            )
                        }
                        itemsIndexed(
                            items = contentState.historyItems,
                            key = { _, entry -> entry.id },
                        ) { index, entry ->
                            SwipeableSearchSheetListItem(
                                title = entry.title.ifBlank {
                                    stringResource(R.string.feature_browser_impl_untitled_page)
                                },
                                subtitle = entry.url,
                                index = index,
                                count = contentState.historyItems.size,
                                leadingContent = {
                                    FaviconLeadingIcon(
                                        faviconUrl = deriveFaviconUrl(entry.url),
                                        fallbackIcon = LoreIcons.History,
                                    )
                                },
                                onClick = { onHistoryItemClick(entry) },
                                onDelete = { onDeleteHistoryItem(entry) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                } else {
                    contentState.directNavigationUrl?.let { directUrl ->
                        item(key = "direct-url") {
                            SearchSheetListItem(
                                title = stringResource(R.string.feature_browser_impl_go_to_url, directUrl),
                                subtitle = directUrl,
                                index = 0,
                                count = 1,
                                leadingContent = {
                                    FaviconLeadingIcon(
                                        faviconUrl = deriveFaviconUrl(directUrl),
                                        fallbackIcon = LoreIcons.History,
                                        fallbackTint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                onClick = { onSubmit(textFieldTextProvider()) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        hasPreviousSection = true
                    }

                    if (contentState.recentSearches.isNotEmpty()) {
                        val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                        itemsIndexed(
                            items = contentState.recentSearches,
                            key = { _, recent -> "recent-match:${recent.query}" },
                        ) { index, recent ->
                            SwipeableSearchSheetListItem(
                                title = recent.query,
                                subtitle = null,
                                index = index,
                                count = contentState.recentSearches.size,
                                leadingContent = {
                                    FaviconLeadingIcon(
                                        faviconUrl = contentState.searchEngineFaviconUrl,
                                        fallbackIcon = LoreIcons.MagnifyingGlass,
                                    )
                                },
                                onClick = { onSelectSearchSuggestion(recent.query) },
                                onDelete = { onDeleteRecentSearch(recent.query) },
                                modifier = Modifier
                                    .padding(top = if (index == 0) sectionGap else 0.dp)
                                    .animateItem(),
                            )
                        }
                        hasPreviousSection = true
                    }

                    if (contentState.searchSuggestions.isNotEmpty()) {
                        val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                        itemsIndexed(
                            items = contentState.searchSuggestions,
                            key = { _, suggestion -> "suggest:${suggestion.query}" },
                        ) { index, suggestion ->
                            SearchSheetListItem(
                                title = suggestion.query,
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
                                modifier = Modifier
                                    .padding(top = if (index == 0) sectionGap else 0.dp)
                                    .animateItem(),
                            )
                        }
                        hasPreviousSection = true
                    }

                    if (contentState.bookmarkMatches.isNotEmpty()) {
                        val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                        itemsIndexed(
                            items = contentState.bookmarkMatches,
                            key = { _, bookmark -> "bm:${bookmark.id}" },
                        ) { index, bookmark ->
                            SearchSheetListItem(
                                title = bookmark.title.ifBlank { bookmark.url },
                                subtitle = bookmark.url,
                                index = index,
                                count = contentState.bookmarkMatches.size,
                                leadingContent = {
                                    FaviconLeadingIcon(
                                        faviconUrl = deriveFaviconUrl(bookmark.url),
                                        fallbackIcon = LoreIcons.Window,
                                        fallbackTint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                onClick = { onBookmarkClick(bookmark) },
                                modifier = Modifier
                                    .padding(top = if (index == 0) sectionGap else 0.dp)
                                    .animateItem(),
                            )
                        }
                        hasPreviousSection = true
                    }

                    if (contentState.historyItems.isNotEmpty()) {
                        val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                        itemsIndexed(
                            items = contentState.historyItems,
                            key = { _, entry -> "hist:${entry.id}" },
                        ) { index, entry ->
                            SwipeableSearchSheetListItem(
                                title = entry.title.ifBlank {
                                    stringResource(R.string.feature_browser_impl_untitled_page)
                                },
                                subtitle = entry.url,
                                index = index,
                                count = contentState.historyItems.size,
                                leadingContent = {
                                    FaviconLeadingIcon(
                                        faviconUrl = deriveFaviconUrl(entry.url),
                                        fallbackIcon = LoreIcons.History,
                                    )
                                },
                                onClick = { onHistoryItemClick(entry) },
                                onDelete = { onDeleteHistoryItem(entry) },
                                modifier = Modifier
                                    .padding(top = if (index == 0) sectionGap else 0.dp)
                                    .animateItem(),
                            )
                        }
                        hasPreviousSection = true
                    }

                    val sectionGap = if (hasPreviousSection) 12.dp else 0.dp
                    item(key = "search-engine-action") {
                        SearchSheetListItem(
                            title = stringResource(
                                R.string.feature_browser_impl_search_with_engine,
                                contentState.searchEngineName,
                            ),
                            subtitle = contentState.query.trim(),
                            index = 0,
                            count = 1,
                            leadingContent = {
                                LeadingDrawableIcon(
                                    icon = LoreIcons.MagnifyingGlass,
                                    tint = if (contentState.isPrivate) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                            },
                            onClick = { onSubmit(contentState.query) },
                            modifier = Modifier
                                .padding(top = sectionGap)
                                .animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SwipeableSearchSheetListItem(
    title: String,
    subtitle: String?,
    index: Int,
    count: Int,
    leadingContent: @Composable () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dismissState = rememberSwipeToDismissBoxState()

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.fillMaxWidth(),
        onDismiss = { direction ->
            if (direction != SwipeToDismissBoxValue.Settled) {
                onDelete()
            }
        },
        backgroundContent = {},
    ) {
        SearchSheetListItem(
            title = title,
            subtitle = subtitle,
            index = index,
            count = count,
            leadingContent = leadingContent,
            onClick = onClick,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchSheetListItem(
    title: String,
    subtitle: String?,
    index: Int,
    count: Int,
    leadingContent: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        leadingContent = leadingContent,
        supportingContent = subtitle?.let { text ->
            {
                Text(
                    text = text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FaviconLeadingIcon(
    faviconUrl: String?,
    @DrawableRes fallbackIcon: Int,
    fallbackTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    if (faviconUrl.isNullOrBlank()) {
        LeadingDrawableIcon(icon = fallbackIcon, tint = fallbackTint)
        return
    }
    val context = LocalContext.current
    val request = remember(faviconUrl) {
        ImageRequest.Builder(context)
            .data(faviconUrl)
            .crossfade(true)
            .build()
    }
    SubcomposeAsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(6.dp)),
        loading = {
            LeadingDrawableIcon(icon = fallbackIcon, tint = fallbackTint)
        },
        error = {
            LeadingDrawableIcon(icon = fallbackIcon, tint = fallbackTint)
        },
    )
}

@Composable
private fun LeadingDrawableIcon(
    @DrawableRes icon: Int,
    tint: Color,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(24.dp),
    )
}

private fun deriveFaviconUrl(rawUrl: String): String? {
    val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase()?.takeIf { it == "http" || it == "https" } ?: return null
    val authority = uri.authority?.takeIf { it.isNotBlank() } ?: return null
    return "$scheme://$authority/favicon.ico"
}

internal class SearchSheetPreviewParameterProvider : PreviewParameterProvider<SearchSheetState> {
    override val values: Sequence<SearchSheetState> = sequenceOf(
        SearchSheetState(
            target = SearchSheetTarget.NEW_TAB,
            query = "",
            isPrivate = false,
            canTogglePrivate = true,
            clipboardLink = AddressBarSuggestion.ClipboardLink("https://developer.android.com/jetpack/compose"),
            recentSearches = listOf(
                AddressBarSuggestion.RecentSearch("jetpack compose listitem", 1_795_778_400_000L),
            ),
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
            searchSuggestions = listOf(
                AddressBarSuggestion.SearchSuggestion("kotlin coroutines"),
            ),
            historyItems = listOf(LorePreviewParameterData.sampleHistoryEntries[1]),
            bookmarkMatches = listOf(LorePreviewParameterData.sampleBookmarks.first()),
            directNavigationUrl = null,
            searchEngineName = "DuckDuckGo",
            searchEngineFaviconUrl = "https://duckduckgo.com/favicon.ico",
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
