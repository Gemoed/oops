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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.SearchSheetState
import com.common.lore.feature.browser.impl.SearchSheetTarget
import java.net.URI

/**
 * Page Options Bottom Sheet opened via the bottom bar's right Arrow button or upward swipe.
 * Displays an interactive [SearchInputPill] (with Back, Forward, centered URL, Copy Link, and
 * Reload/Stop) that morphs in place into live URL/search suggestions when tapped, above direct
 * page actions (Bookmark, Find in Page, Share, Desktop Site) and browser shortcuts.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PageOptionsBottomSheet(
    session: BrowserSessionState,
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
    exitMode: SheetExitMode? = null,
    onExitAnimationFinished: () -> Unit = {},
    onCommitNavigation: (() -> Unit)? = null,
) {
    val containerColor = if (session.isPrivate) {
        MaterialTheme.colorScheme.surfaceDim
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    var lastEditSheetState by remember { mutableStateOf(editSheetState) }
    if (editSheetState != null) {
        lastEditSheetState = editSheetState
    }
    val isEditing = editSheetState != null || (exitMode == SheetExitMode.COMMIT_UP && lastEditSheetState != null)
    val activeEditSheet = editSheetState ?: lastEditSheetState
    val displayUrl = remember(hasActivePage, session.currentUrl) {
        if (hasActivePage) formatUrlForHeader(session.currentUrl) else ""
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
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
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

    LoreBottomSheet(
        onDismiss = onDismiss,
        containerColor = containerColor,
        fillMaxHeightFraction = if (isEditing) 0.7f else null,
        handleBackPress = exitMode == null,
        exitMode = exitMode,
        onExitAnimationFinished = onExitAnimationFinished,
        modifier = modifier,
    ) {
        SearchInputPill(
            state = inputController.textFieldState,
            isPrivate = session.isPrivate,
            canTogglePrivate = false,
            focusRequester = focusRequester,
            onClearQuery = inputController::clear,
            onTogglePrivateMode = {},
            onSubmit = {
                val raw = inputController.textFieldState.text.toString()
                if (raw.isNotBlank()) {
                    dispatchCommit { onSubmitUrlOrSearch(raw) }
                }
            },
            isEditing = isEditing,
            pageActions = PageOptionsPillActions(
                canGoBack = hasActivePage && session.canGoBack,
                canGoForward = hasActivePage && session.canGoForward,
                canCopyAndReload = hasActivePage,
                isLoading = session.isLoading,
                onGoBack = onGoBack,
                onGoForward = onGoForward,
                onCopyLink = onCopyLink,
                onReloadOrStop = onReloadOrStop,
                onEnterEditMode = onEditCurrentUrl,
            ),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .graphicsLayer {
                    scaleX = pillPinScale.value
                    scaleY = pillPinScale.value
                },
        )

        Spacer(modifier = Modifier.height(8.dp))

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
                        if (raw.isNotBlank()) {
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
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val tileColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.38f),
                    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    disabledLeadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                )
                val rowItemColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTrailingContentColor = MaterialTheme.colorScheme.primary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.38f),
                    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    disabledSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    disabledLeadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    disabledTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    ) {
                        HorizontalSegmentedActionItem(
                            icon = if (isCurrentPageBookmarked) LoreIcons.PinFilled else LoreIcons.Pin,
                            label = stringResource(
                                if (isCurrentPageBookmarked) {
                                    R.string.feature_browser_impl_action_pinned
                                } else {
                                    R.string.feature_browser_impl_action_pin
                                },
                            ),
                            index = 0,
                            count = 3,
                            enabled = hasActivePage,
                            selected = isCurrentPageBookmarked,
                            colors = tileColors,
                            onClick = onToggleBookmark,
                            modifier = Modifier.weight(1f),
                        )
                        HorizontalSegmentedActionItem(
                            icon = LoreIcons.PageSearch,
                            label = stringResource(R.string.feature_browser_impl_action_find),
                            index = 1,
                            count = 3,
                            enabled = hasActivePage,
                            selected = session.findInPage.isActive,
                            colors = tileColors,
                            onClick = onFindInPage,
                            modifier = Modifier.weight(1f),
                        )
                        HorizontalSegmentedActionItem(
                            icon = LoreIcons.ShareAndroid,
                            label = stringResource(R.string.feature_browser_impl_action_share),
                            index = 2,
                            count = 3,
                            enabled = hasActivePage,
                            selected = false,
                            colors = tileColors,
                            onClick = onShareLink,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    ) {
                        SegmentedShortcutRow(
                            icon = LoreIcons.ArrowsZoom,
                            label = stringResource(R.string.feature_browser_impl_menu_zoom),
                            index = 0,
                            count = 2,
                            colors = rowItemColors,
                            enabled = hasActivePage,
                            selected = session.zoomPercent != 100,
                            supportingContent = {
                                Text(
                                    text = stringResource(
                                        R.string.feature_browser_impl_zoom_percent,
                                        session.zoomPercent,
                                    ),
                                )
                            },
                            trailingContent = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ZoomControlIconButton(
                                        icon = LoreIcons.Minus,
                                        contentDescription = stringResource(R.string.feature_browser_impl_zoom_out),
                                        enabled = hasActivePage && session.zoomPercent > 30,
                                        onClick = onZoomOut,
                                    )
                                    ZoomControlIconButton(
                                        icon = LoreIcons.Plus,
                                        contentDescription = stringResource(R.string.feature_browser_impl_zoom_in),
                                        enabled = hasActivePage && session.zoomPercent < 300,
                                        onClick = onZoomIn,
                                    )
                                }
                            },
                            onClick = onResetZoom,
                        )
                        SegmentedShortcutRow(
                            icon = LoreIcons.StudioDisplay,
                            label = stringResource(R.string.feature_browser_impl_menu_desktop_site),
                            index = 1,
                            count = 2,
                            colors = rowItemColors,
                            enabled = hasActivePage,
                            selected = session.isDesktopMode,
                            trailingContent = {
                                Switch(
                                    checked = session.isDesktopMode,
                                    onCheckedChange = null,
                                    enabled = hasActivePage,
                                    thumbContent = {
                                        Icon(
                                            painter = painterResource(
                                                if (session.isDesktopMode) LoreIcons.Checkmark else LoreIcons.Cross,
                                            ),
                                            contentDescription = null,
                                            tint = if (session.isDesktopMode) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                LocalContentColor.current
                                            },
                                            modifier = Modifier.size(SwitchDefaults.IconSize),
                                        )
                                    },
                                )
                            },
                            onClick = onToggleDesktopMode,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp + navBarBottomPadding))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HorizontalSegmentedActionItem(
    @DrawableRes icon: Int,
    label: String,
    index: Int,
    count: Int,
    enabled: Boolean,
    selected: Boolean,
    colors: ListItemColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        selected = selected,
        onClick = onClick,
        shapes = horizontalSegmentedShapes(index = index, count = count),
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun horizontalSegmentedShapes(
    index: Int,
    count: Int,
): ListItemShapes {
    val defaultShapes = ListItemDefaults.shapes()
    val outerRadius = 16.dp
    val innerRadius = 4.dp
    val baseShape = when {
        count <= 1 -> RoundedCornerShape(outerRadius)

        index == 0 -> RoundedCornerShape(
            topStart = outerRadius,
            bottomStart = outerRadius,
            topEnd = innerRadius,
            bottomEnd = innerRadius,
        )

        index == count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            bottomStart = innerRadius,
            topEnd = outerRadius,
            bottomEnd = outerRadius,
        )

        else -> RoundedCornerShape(innerRadius)
    }
    val activeShape = RoundedCornerShape(12.dp)
    return defaultShapes.copy(
        shape = baseShape,
        selectedShape = activeShape,
        pressedShape = activeShape,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ZoomControlIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(
            shape = IconButtonDefaults.smallRoundShape,
            pressedShape = IconButtonDefaults.smallPressedShape,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(IconButtonDefaults.smallContainerSize()),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(IconButtonDefaults.smallIconSize),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SegmentedShortcutRow(
    @DrawableRes icon: Int,
    label: String,
    index: Int,
    count: Int,
    colors: ListItemColors,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
    supportingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    SegmentedListItem(
        selected = selected,
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        colors = colors,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        leadingContent = {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        supportingContent = supportingContent,
        trailingContent = trailingContent,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun formatUrlForHeader(rawUrl: String): String {
    val host = runCatching { URI(rawUrl).host }.getOrNull()?.removePrefix("www.")
    return host?.takeIf { it.isNotBlank() } ?: rawUrl
}

internal data class PageOptionsPreviewData(
    val session: BrowserSessionState,
    val hasActivePage: Boolean,
    val isCurrentPageBookmarked: Boolean,
    val editSheetState: SearchSheetState? = null,
)

internal class PageOptionsPreviewParameterProvider : PreviewParameterProvider<PageOptionsPreviewData> {
    override val values: Sequence<PageOptionsPreviewData> = sequenceOf(
        PageOptionsPreviewData(
            session = BrowserSessionState(
                currentUrl = "https://developer.android.com/jetpack/compose",
                title = "Jetpack Compose",
                isLoading = false,
                canGoBack = true,
                canGoForward = false,
                isSecure = true,
                isDesktopMode = false,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
        ),
        PageOptionsPreviewData(
            session = BrowserSessionState(
                currentUrl = "https://kotlinlang.org/docs/home.html",
                title = "Kotlin Docs",
                isLoading = false,
                canGoBack = true,
                canGoForward = true,
                isSecure = true,
                isDesktopMode = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = true,
        ),
        PageOptionsPreviewData(
            session = BrowserSessionState(
                currentUrl = "https://example.org",
                title = "Loading...",
                isLoading = true,
                progress = 45,
                canGoBack = false,
                canGoForward = false,
                isSecure = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
        ),
        PageOptionsPreviewData(
            session = BrowserSessionState(),
            hasActivePage = false,
            isCurrentPageBookmarked = false,
        ),
        PageOptionsPreviewData(
            session = BrowserSessionState(
                currentUrl = "https://developer.android.com/jetpack/compose",
                title = "Jetpack Compose",
                isLoading = false,
                canGoBack = true,
                canGoForward = false,
                isSecure = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
            editSheetState = SearchSheetState(
                target = SearchSheetTarget.EDIT_CURRENT_TAB,
                query = "https://developer.android.com/jetpack/compose",
                isPrivate = false,
                canTogglePrivate = false,
                historyItems = LorePreviewParameterData.sampleHistoryEntries,
                directNavigationUrl = "https://developer.android.com/jetpack/compose",
                searchEngineName = "Google",
            ),
        ),
    )
}

@ThemePreviews
@Composable
private fun PageOptionsBottomSheetPreview(
    @PreviewParameter(PageOptionsPreviewParameterProvider::class)
    data: PageOptionsPreviewData,
) {
    LoreTheme {
        PageOptionsBottomSheet(
            session = data.session,
            hasActivePage = data.hasActivePage,
            isCurrentPageBookmarked = data.isCurrentPageBookmarked,
            onDismiss = {},
            onGoBack = {},
            onGoForward = {},
            onEditCurrentUrl = {},
            onCopyLink = {},
            onReloadOrStop = {},
            onToggleBookmark = {},
            onFindInPage = {},
            onShareLink = {},
            onToggleDesktopMode = {},
            onNewPrivateTab = {},
            onOpenHistory = {},
            onOpenBookmarks = {},
            onOpenSettings = {},
            editSheetState = data.editSheetState,
        )
    }
}
