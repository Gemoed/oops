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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.data.BangShortcut
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.browser.impl.SearchSheetState
import com.common.lore.feature.browser.impl.SearchSheetTarget
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetMorphMode
import com.common.lore.feature.browser.impl.components.chrome.MorphingSheetHeaderPill
import com.common.lore.feature.browser.impl.components.chrome.TranslucentSurfaceTokens
import com.common.lore.feature.browser.impl.components.search.SearchSheetSuggestionsContent
import com.common.lore.feature.browser.impl.components.search.rememberSearchInputController
import com.common.lore.feature.browser.impl.components.voice.AndroidSpeechRecognizerClient
import com.common.lore.feature.browser.impl.components.voice.VoiceSearchCoordinator
import com.common.lore.feature.browser.impl.components.voice.VoiceSearchErrorBanner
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
    onSelectBangSuggestion: (BangShortcut) -> Unit = {},
    onClearActiveBang: () -> Unit = {},
    scrimColor: Color = LoreFloatingSheetScrimColor,
    startExpanded: Boolean = false,
    anchorOrigin: FloatingSheetAnchorOrigin = FloatingSheetAnchorOrigin.CenterWidePlusButton,
    originDisplayHost: String = "",
    originFaviconUrl: String? = null,
    originSearchEngineId: SearchEngineId? = null,
    originIsSearchQuery: Boolean = false,
    exitMode: SheetExitMode? = null,
    onExitAnimationFinished: () -> Unit = {},
    onCommitNavigation: (() -> Unit)? = null,
    onMorphStateChanged: ((FloatingSheetAnchorOrigin, Float) -> Unit)? = null,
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
        activeBangKey = state.activeBang?.trigger,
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
                inputController.resetText(query, selectAll = false)
                dispatchCommit { onSubmit(query) }
            },
        )
    }
    DisposableEffect(voiceCoordinator) {
        onDispose { voiceCoordinator.dispose() }
    }
    val voiceState by voiceCoordinator.uiState.collectAsStateWithLifecycle()
    val suggestionsAlpha by animateFloatAsState(
        targetValue = if (voiceState.status.isPillVoiceActive) 0.42f else 1f,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "SearchSuggestionsVoiceDimAlpha",
    )

    LaunchedEffect(state.query) {
        if (state.query.isNotEmpty() && voiceState.status.isError) {
            voiceCoordinator.dismiss()
        }
    }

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

    val cs = MaterialTheme.colorScheme
    val sheetContainerColor by animateColorAsState(
        targetValue = if (state.isPrivate) {
            cs.surfaceContainerLow
        } else {
            cs.surfaceContainer
        },
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "SearchSheetContainerColor",
    )
    val sheetBorderColor by animateColorAsState(
        targetValue = TranslucentSurfaceTokens.hairlineBorderColor(
            isDarkSurface = sheetContainerColor.luminance() < 0.5f,
            accentTint = if (state.isPrivate) cs.tertiary else null,
        ),
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "SearchSheetBorderColor",
    )

    val morphMode = if (state.target == SearchSheetTarget.EDIT_CURRENT_TAB) {
        FloatingSheetMorphMode.EditSearch
    } else {
        FloatingSheetMorphMode.NewSearch
    }

    LoreBottomSheet(
        onDismiss = onDismiss,
        containerColor = sheetContainerColor,
        borderColor = sheetBorderColor,
        scrimColor = scrimColor,
        startExpanded = startExpanded,
        handleBackPress = exitMode == null,
        fillMaxHeightFraction = 0.7f,
        anchorOrigin = anchorOrigin,
        commitTargetOrigin = FloatingSheetAnchorOrigin.SearchPill,
        morphMode = morphMode,
        exitMode = exitMode,
        onExitAnimationFinished = onExitAnimationFinished,
        onMorphStateChanged = onMorphStateChanged,
        modifier = modifier,
        headerContent = { metricsProvider ->
            MorphingSheetHeaderPill(
                anchorOrigin = anchorOrigin,
                morphMode = morphMode,
                metricsProvider = metricsProvider,
                textFieldState = inputController.textFieldState,
                originDisplayHost = originDisplayHost,
                originFaviconUrl = originFaviconUrl,
                originSearchEngineId = originSearchEngineId,
                originIsSearchQuery = originIsSearchQuery,
                isPrivate = state.isPrivate,
                canTogglePrivate = state.canTogglePrivate,
                focusRequester = focusRequester,
                onClearQuery = {
                    if (voiceState.status.isError) {
                        voiceCoordinator.dismiss()
                    }
                    inputController.clear()
                },
                onTogglePrivateMode = {
                    if (voiceState.status.isError) {
                        voiceCoordinator.dismiss()
                    }
                    onTogglePrivateMode()
                },
                onSubmit = {
                    val raw = inputController.textFieldState.text.toString()
                    if (raw.isNotBlank() || state.activeBang != null) {
                        if (voiceState.status != VoiceSearchStatus.IDLE) {
                            voiceCoordinator.dismiss()
                        }
                        dispatchCommit { onSubmit(raw) }
                    }
                },
                enabled = exitMode == null,
                onVoiceSearchClick = startVoiceSearch,
                voiceStatus = voiceState.status,
                voiceRmsLevelFlow = voiceCoordinator.rmsLevelFlow,
                voiceHasPartialTranscript = voiceState.partialTranscript.isNotBlank(),
                onStopVoiceSearch = voiceCoordinator::stopAndFinish,
                onCancelVoiceSearch = voiceCoordinator::dismiss,
                activeBang = state.activeBang,
                onClearActiveBang = onClearActiveBang,
            )
        },
    ) {
        BackHandler(
            enabled = exitMode == null && voiceState.status != VoiceSearchStatus.IDLE,
        ) {
            voiceCoordinator.dismiss()
        }

        AnimatedVisibility(
            visible = voiceState.status.isError,
            enter = fadeIn(tween(durationMillis = 160, easing = BrowserStandardEasing)) +
                expandVertically(tween(durationMillis = 180, easing = BrowserStandardEasing)),
            exit = fadeOut(tween(durationMillis = 120, easing = BrowserExitEasing)) +
                shrinkVertically(tween(durationMillis = 150, easing = BrowserExitEasing)),
        ) {
            VoiceSearchErrorBanner(
                status = voiceState.status,
                onRetry = startVoiceSearch,
                onOpenSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                    context.startActivity(intent)
                },
                onDismiss = voiceCoordinator::dismiss,
            )
        }

        SearchSheetSuggestionsContent(
            state = state,
            textFieldTextProvider = { inputController.textFieldState.text.toString() },
            onSubmit = { raw ->
                if (raw.isNotBlank() || state.activeBang != null) {
                    if (voiceState.status != VoiceSearchStatus.IDLE) {
                        voiceCoordinator.dismiss()
                    }
                    dispatchCommit { onSubmit(raw) }
                }
            },
            onHistoryItemClick = { entry ->
                if (entry.url.isNotBlank()) {
                    if (voiceState.status != VoiceSearchStatus.IDLE) {
                        voiceCoordinator.dismiss()
                    }
                    dispatchCommit { onHistoryItemClick(entry) }
                }
            },
            onDeleteHistoryItem = onDeleteHistoryItem,
            onBookmarkClick = { bookmark ->
                if (bookmark.url.isNotBlank()) {
                    if (voiceState.status != VoiceSearchStatus.IDLE) {
                        voiceCoordinator.dismiss()
                    }
                    dispatchCommit { onBookmarkClick(bookmark) }
                }
            },
            onSelectSearchSuggestion = { query ->
                if (query.isNotBlank()) {
                    if (voiceState.status != VoiceSearchStatus.IDLE) {
                        voiceCoordinator.dismiss()
                    }
                    dispatchCommit { onSelectSearchSuggestion(query) }
                }
            },
            onDeleteRecentSearch = onDeleteRecentSearch,
            onOpenClipboardLink = { url ->
                if (url.isNotBlank()) {
                    if (voiceState.status != VoiceSearchStatus.IDLE) {
                        voiceCoordinator.dismiss()
                    }
                    dispatchCommit { onOpenClipboardLink(url) }
                }
            },
            onSelectBangSuggestion = onSelectBangSuggestion,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .graphicsLayer { alpha = suggestionsAlpha },
        )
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
            pinnedSites = LorePreviewParameterData.sampleBookmarks,
            clipboardLink = AddressBarSuggestion.ClipboardLink("https://developer.android.com/jetpack/compose"),
            recentSearches = listOf(
                AddressBarSuggestion.RecentSearch(
                    query = "jetpack compose listitem",
                    timestampMs = 1_795_778_400_000L,
                    searchEngineId = SearchEngineId.GOOGLE,
                    faviconUrl = "https://www.google.com/favicon.ico",
                ),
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
