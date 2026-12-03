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
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.common.lore.core.common.url.LoreUrlUtils
import com.common.lore.core.domain.extensions.PageOptionsExtensionsState
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.browser.SiteSecurityInfo
import com.common.lore.core.model.data.BangShortcut
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.collectSliceWithLifecycle
import com.common.lore.feature.browser.impl.SearchSheetState
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetMorphMode
import com.common.lore.feature.browser.impl.components.chrome.MorphingSheetHeaderPill
import com.common.lore.feature.browser.impl.components.chrome.TranslucentSurfaceTokens
import com.common.lore.feature.browser.impl.components.options.PageOptionsActionGrid
import com.common.lore.feature.browser.impl.components.search.SearchSheetSuggestionsContent
import com.common.lore.feature.browser.impl.components.search.rememberSearchInputController
import kotlinx.coroutines.flow.StateFlow

/**
 * Page Options Bottom Sheet opened via the bottom bar's right Arrow button or upward swipe.
 * Displays an interactive [SearchInputPill] (with Back, Forward, centered URL, Copy Link, and
 * Reload/Stop) that morphs in place into live URL/search suggestions when tapped, above direct
 * page actions (Bookmark, Find in Page, Share, Desktop Site) and browser shortcuts.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PageOptionsBottomSheet(
    session: ActiveTabNavigationState,
    progressStateFlow: StateFlow<ActiveTabProgressState>,
    hasActivePage: Boolean,
    isCurrentPageBookmarked: Boolean,
    onDismiss: () -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onEditCurrentUrl: () -> Unit,
    onCopyLink: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onFindInPage: () -> Unit,
    onShareLink: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onNewPrivateTab: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    siteSecurityInfo: SiteSecurityInfo? = null,
    onOpenSiteSecurity: () -> Unit = {},
    onOpenTranslatePage: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onZoomIn: () -> Unit = {},
    onZoomOut: () -> Unit = {},
    onResetZoom: () -> Unit = {},
    editSheetState: SearchSheetState? = null,
    onQueryChanged: (String) -> Unit = {},
    onClearQuery: () -> Unit = {},
    onSubmitUrlOrSearch: (String) -> Unit = {},
    onHistoryItemClick: (HistoryEntry) -> Unit = {},
    onDeleteHistoryItem: (HistoryEntry) -> Unit = {},
    onBookmarkClick: (BookmarkItem) -> Unit = {},
    onSelectSearchSuggestion: (String) -> Unit = onSubmitUrlOrSearch,
    onDeleteRecentSearch: (String) -> Unit = {},
    onOpenClipboardLink: (String) -> Unit = onSelectSearchSuggestion,
    onSelectBangSuggestion: (BangShortcut) -> Unit = {},
    onClearActiveBang: () -> Unit = {},
    anchorOrigin: FloatingSheetAnchorOrigin = FloatingSheetAnchorOrigin.SearchPill,
    originDisplayHost: String? = null,
    originFaviconUrl: String? = null,
    originSearchEngineId: SearchEngineId? = null,
    originIsSearchQuery: Boolean = false,
    exitMode: SheetExitMode? = null,
    onExitAnimationFinished: () -> Unit = {},
    onCommitNavigation: (() -> Unit)? = null,
    onMorphStateChanged: ((FloatingSheetAnchorOrigin, Float) -> Unit)? = null,
    extensionsStateFlow: StateFlow<PageOptionsExtensionsState> = kotlinx.coroutines.flow.MutableStateFlow(PageOptionsExtensionsState()),
    onEnsureExtensionCatalogLoaded: () -> Unit = {},
    onTriggerExtensionAction: (extensionId: String, isPageAction: Boolean) -> Unit = { _, _ -> },
    onOpenInstalledExtension: (String) -> Unit = {},
    onOpenExtensionDetails: (String) -> Unit = {},
    onQuickInstallExtension: (Extension) -> Unit = {},
    onOpenManageExtensions: () -> Unit = {},
    onOpenDiscoverExtensions: (String) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (session.isPrivate) {
            cs.surfaceContainerLow
        } else {
            cs.surfaceContainer
        },
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "PageOptionsSheetContainerColor",
    )
    val borderColor by animateColorAsState(
        targetValue = TranslucentSurfaceTokens.hairlineBorderColor(
            isDarkSurface = containerColor.luminance() < 0.5f,
            accentTint = if (session.isPrivate) cs.tertiary else null,
        ),
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "PageOptionsSheetBorderColor",
    )

    var lastEditSheetState by remember { mutableStateOf(editSheetState) }
    LaunchedEffect(editSheetState) {
        if (editSheetState != null) {
            lastEditSheetState = editSheetState
        }
    }
    val isEditing = editSheetState != null || (exitMode == SheetExitMode.COMMIT && lastEditSheetState != null)
    val morphMode = if (isEditing) FloatingSheetMorphMode.EditSearch else FloatingSheetMorphMode.PageOptions
    val activeEditSheet = editSheetState ?: lastEditSheetState
    val displayUrl = remember(hasActivePage, session.url) {
        if (hasActivePage) LoreUrlUtils.extractDisplayHost(session.url) else ""
    }
    val resolvedOriginDisplayHost = originDisplayHost?.takeIf { it.isNotBlank() } ?: displayUrl
    val resolvedOriginFaviconUrl = remember(hasActivePage, session.url, originFaviconUrl) {
        when {
            !hasActivePage -> null
            !originFaviconUrl.isNullOrBlank() -> originFaviconUrl
            else -> LoreUrlUtils.deriveDefaultFaviconUrl(session.url)
        }
    }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isInspectionMode = LocalInspectionMode.current

    val inputController = rememberSearchInputController(
        sessionKey = "page-options",
        initialQuery = if (isEditing && activeEditSheet != null) activeEditSheet.query else displayUrl,
        selectAllOnInit = isEditing,
        syncedQuery = activeEditSheet?.query ?: displayUrl,
        urlAutocomplete = activeEditSheet?.urlAutocomplete,
        enabled = isEditing && exitMode == null,
        onQueryChanged = onQueryChanged,
        onClearQuery = onClearQuery,
        activeBangKey = activeEditSheet?.activeBang?.trigger,
    )

    LaunchedEffect(isEditing, exitMode) {
        if (editSheetState != null && exitMode == null) {
            inputController.resetText(editSheetState.query, selectAll = true)
            if (!isInspectionMode) {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    LaunchedEffect(isEditing, displayUrl, exitMode) {
        if (!isEditing && exitMode == null) {
            inputController.resetText(displayUrl, selectAll = false)
        }
    }

    val dispatchCommit: (action: () -> Unit) -> Unit = { action ->
        keyboardController?.hide()
        focusManager.clearFocus()
        onCommitNavigation?.invoke()
        action()
    }

    val slideOffsetPx = with(LocalDensity.current) { 24.dp.roundToPx() }
    val pillPinScale = remember { Animatable(1f) }
    var previousBookmarked by remember { mutableStateOf(isCurrentPageBookmarked) }

    LaunchedEffect(isCurrentPageBookmarked) {
        if (isCurrentPageBookmarked && !previousBookmarked) {
            pillPinScale.animateTo(
                targetValue = 1.045f,
                animationSpec = tween(durationMillis = 90, easing = BrowserStandardEasing),
            )
            pillPinScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        previousBookmarked = isCurrentPageBookmarked
    }

    val isLoading by progressStateFlow.collectSliceWithLifecycle { it.isLoading }

    LoreBottomSheet(
        onDismiss = onDismiss,
        containerColor = containerColor,
        borderColor = borderColor,
        fillMaxHeightFraction = if (isEditing) 0.7f else null,
        anchorOrigin = anchorOrigin,
        commitTargetOrigin = FloatingSheetAnchorOrigin.SearchPill,
        morphMode = morphMode,
        handleBackPress = exitMode == null,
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
                originDisplayHost = resolvedOriginDisplayHost,
                originFaviconUrl = resolvedOriginFaviconUrl,
                originSearchEngineId = originSearchEngineId,
                originIsSearchQuery = originIsSearchQuery,
                isPrivate = session.isPrivate,
                canTogglePrivate = false,
                focusRequester = focusRequester,
                onClearQuery = inputController::clear,
                onTogglePrivateMode = {},
                onSubmit = {
                    val raw = inputController.textFieldState.text.toString()
                    if (raw.isNotBlank() || activeEditSheet?.activeBang != null) {
                        dispatchCommit { onSubmitUrlOrSearch(raw) }
                    }
                },
                isEditing = isEditing,
                activeBang = if (isEditing) activeEditSheet?.activeBang else null,
                onClearActiveBang = onClearActiveBang,
                pageActions = PageOptionsPillActions(
                    canGoBack = hasActivePage && session.canGoBack,
                    canGoForward = hasActivePage && session.canGoForward,
                    canCopyAndReload = hasActivePage,
                    isLoading = isLoading,
                    onGoBack = onGoBack,
                    onGoForward = onGoForward,
                    onCopyLink = onCopyLink,
                    onReloadOrStop = onReloadOrStop,
                    onEnterEditMode = onEditCurrentUrl,
                ),
                modifier = Modifier.graphicsLayer {
                    scaleX = pillPinScale.value
                    scaleY = pillPinScale.value
                },
            )
        },
    ) {
        AnimatedContent(
            targetState = isEditing,
            modifier = if (isEditing) {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            } else {
                Modifier.fillMaxWidth()
            },
            transitionSpec = {
                (
                    slideInVertically(
                        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
                    ) { slideOffsetPx } +
                        fadeIn(
                            animationSpec = tween(durationMillis = 170, easing = BrowserStandardEasing),
                        ) +
                        scaleIn(
                            initialScale = 0.94f,
                            transformOrigin = TransformOrigin.Center,
                            animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
                        )
                    ).togetherWith(
                    slideOutVertically(
                        animationSpec = tween(durationMillis = 150, easing = BrowserExitEasing),
                    ) { slideOffsetPx } +
                        fadeOut(
                            animationSpec = tween(durationMillis = 140, easing = BrowserExitEasing),
                        ) +
                        scaleOut(
                            targetScale = 0.94f,
                            transformOrigin = TransformOrigin.Center,
                            animationSpec = tween(durationMillis = 150, easing = BrowserExitEasing),
                        ),
                ).using(SizeTransform(clip = false))
            },
            label = "PageOptionsMorphContent",
        ) { showSuggestions ->
            val resolvedSheetState = editSheetState ?: lastEditSheetState
            if (showSuggestions && resolvedSheetState != null) {
                SearchSheetSuggestionsContent(
                    state = resolvedSheetState,
                    textFieldTextProvider = { inputController.textFieldState.text.toString() },
                    onSubmit = { raw ->
                        if (raw.isNotBlank() || resolvedSheetState.activeBang != null) {
                            dispatchCommit { onSubmitUrlOrSearch(raw) }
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
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PageOptionsActionGrid(
                    session = session,
                    hasActivePage = hasActivePage,
                    isCurrentPageBookmarked = isCurrentPageBookmarked,
                    onToggleBookmark = onToggleBookmark,
                    onFindInPage = onFindInPage,
                    onShareLink = onShareLink,
                    onZoomOut = onZoomOut,
                    onZoomIn = onZoomIn,
                    onResetZoom = onResetZoom,
                    onToggleDesktopMode = onToggleDesktopMode,
                    siteSecurityInfo = siteSecurityInfo,
                    onOpenSiteSecurity = onOpenSiteSecurity,
                    onOpenTranslatePage = onOpenTranslatePage,
                    onOpenDownloads = onOpenDownloads,
                    extensionsStateFlow = extensionsStateFlow,
                    onEnsureExtensionCatalogLoaded = onEnsureExtensionCatalogLoaded,
                    onTriggerExtensionAction = onTriggerExtensionAction,
                    onOpenInstalledExtension = onOpenInstalledExtension,
                    onOpenExtensionDetails = onOpenExtensionDetails,
                    onQuickInstallExtension = onQuickInstallExtension,
                    onOpenManageExtensions = onOpenManageExtensions,
                    onOpenDiscoverExtensions = onOpenDiscoverExtensions,
                )
            }
        }
    }
}
