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
package com.common.oops.feature.browser.impl.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.AddressBarSuggestion
import com.common.oops.core.model.browser.BookmarkItem
import com.common.oops.core.model.browser.HistoryEntry
import com.common.oops.core.model.data.BangShortcut
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.ui.OopsPreviewParameterData
import com.common.oops.feature.browser.impl.SearchSheetState
import com.common.oops.feature.browser.impl.SearchSheetTarget
import com.common.oops.feature.browser.impl.components.search.SearchSheetSuggestionsContent
import com.common.oops.feature.browser.impl.components.search.rememberSearchInputController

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
    onSelectBangSuggestion: (BangShortcut) -> Unit = {},
    onClearActiveBang: () -> Unit = {},
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    exitMode: SheetExitMode? = null,
    onExitAnimationFinished: () -> Unit = {},
    onCommitNavigation: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val pillHorizontalPadding = if (state.target == SearchSheetTarget.EDIT_CURRENT_TAB) {
        UrlEditSelectionHorizontalPadding
    } else {
        16.dp
    }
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
        activeBangKey = state.activeBang?.trigger,
    )

    val dispatchCommit: (action: () -> Unit) -> Unit = { action ->
        // Start the navigation first so IME teardown, focus clearing, and exit choreography
        // never delay the engine load dispatch on the commit critical path.
        action()
        keyboardController?.hide()
        focusManager.clearFocus()
        onCommitNavigation?.invoke()
    }

    LaunchedEffect(focusRequester, exitMode) {
        if (!isInspectionMode && exitMode == null) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    DockedBrowserModalSheet(
        onDismiss = onDismiss,
        containerColor = if (state.isPrivate) {
            MaterialTheme.colorScheme.surfaceDim
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        scrimColor = scrimColor,
        fillMaxHeightFraction = 0.7f,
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
                val raw = inputController.submissionText()
                if (raw.isNotBlank() || state.activeBang != null) {
                    dispatchCommit { onSubmit(raw) }
                }
            },
            enabled = exitMode == null,
            completionInput = inputController.completionInput,
            completionSuffix = inputController.completionSuffix,
            activeBang = state.activeBang,
            onClearActiveBang = onClearActiveBang,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = pillHorizontalPadding,
                    top = 16.dp,
                    end = pillHorizontalPadding,
                    bottom = 10.dp,
                ),
        )
        SearchSheetSuggestionsContent(
            state = state,
            textFieldTextProvider = { inputController.displayText },
            onSubmit = { raw ->
                val resolved = inputController.submissionText(raw)
                if (resolved.isNotBlank() || state.activeBang != null) {
                    dispatchCommit { onSubmit(resolved) }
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
            onSelectBangSuggestion = onSelectBangSuggestion,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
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
            pinnedSites = OopsPreviewParameterData.sampleBookmarks,
            clipboardLink = AddressBarSuggestion.ClipboardLink("https://developer.android.com/jetpack/compose"),
            recentSearches = listOf(
                AddressBarSuggestion.RecentSearch(
                    query = "jetpack compose listitem",
                    timestampMs = 1_795_778_400_000L,
                    searchEngineId = SearchEngineId.GOOGLE,
                    faviconUrl = "https://www.google.com/favicon.ico",
                ),
            ),
            historyItems = OopsPreviewParameterData.sampleHistoryEntries,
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
            historyItems = listOf(OopsPreviewParameterData.sampleHistoryEntries[1]),
            bookmarkMatches = listOf(OopsPreviewParameterData.sampleBookmarks.first()),
            directNavigationUrl = null,
            searchEngineName = "DuckDuckGo",
            searchEngineFaviconUrl = "https://duckduckgo.com/favicon.ico",
        ),
        SearchSheetState(
            target = SearchSheetTarget.EDIT_CURRENT_TAB,
            query = "https://developer.android.com/compose",
            isPrivate = false,
            canTogglePrivate = false,
            historyItems = listOf(OopsPreviewParameterData.sampleHistoryEntries.first()),
            directNavigationUrl = "https://developer.android.com/compose",
            searchEngineName = "Google",
        ),
        SearchSheetState(
            target = SearchSheetTarget.EDIT_CURRENT_TAB,
            query = "https://duckduckgo.com",
            isPrivate = true,
            canTogglePrivate = false,
            historyItems = emptyList(),
            directNavigationUrl = "https://duckduckgo.com",
            searchEngineName = "DuckDuckGo",
        ),
    )
}

@ThemePreviews
@Composable
private fun NewTabSearchBottomSheetPreview(
    @PreviewParameter(SearchSheetPreviewParameterProvider::class)
    state: SearchSheetState,
) {
    OopsTheme {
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
