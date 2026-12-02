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

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.browser.impl.SearchSheetState
import com.common.lore.feature.browser.impl.SearchSheetTarget
import com.common.lore.feature.browser.impl.components.search.SearchSheetSuggestionsContent
import com.common.lore.feature.browser.impl.components.search.rememberSearchInputController
import com.common.lore.feature.browser.impl.components.voice.AndroidSpeechRecognizerClient
import com.common.lore.feature.browser.impl.components.voice.VoiceSearchCoordinator
import com.common.lore.feature.browser.impl.components.voice.VoiceSearchOverlay
import com.common.lore.feature.browser.impl.components.voice.VoiceSearchStatus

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
    val context = LocalContext.current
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

    val dispatchCommit: (action: () -> Unit) -> Unit = { action ->
        keyboardController?.hide()
        focusManager.clearFocus()
        onCommitNavigation?.invoke()
        action()
    }

    val voiceCoordinator = remember(context) {
        VoiceSearchCoordinator(
            client = AndroidSpeechRecognizerClient(context.applicationContext),
            onRecognizedQuery = { query ->
                dispatchCommit { onSubmit(query) }
            },
        )
    }
    DisposableEffect(voiceCoordinator) {
        onDispose { voiceCoordinator.dispose() }
    }
    val voiceState by voiceCoordinator.uiState.collectAsStateWithLifecycle()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val activity = context.findActivity()
        val rationale = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
        voiceCoordinator.onPermissionResult(
            granted = granted,
            shouldShowRationale = rationale,
        )
    }

    val startVoiceSearch: () -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus()
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        voiceCoordinator.requestStart(
            hasAudioPermission = hasPermission,
            requestPermission = {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
        )
    }

    LaunchedEffect(focusRequester, exitMode) {
        if (!isInspectionMode && exitMode == null && voiceState.status == VoiceSearchStatus.IDLE) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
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
            onVoiceSearchClick = startVoiceSearch,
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

        if (voiceState.status != VoiceSearchStatus.IDLE) {
            VoiceSearchOverlay(
                uiState = voiceState,
                rmsLevelFlow = voiceCoordinator.rmsLevelFlow,
                onRetry = startVoiceSearch,
                onStopAndFinish = voiceCoordinator::stopAndFinish,
                onOpenSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                    context.startActivity(intent)
                },
                onDismiss = voiceCoordinator::dismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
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
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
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
