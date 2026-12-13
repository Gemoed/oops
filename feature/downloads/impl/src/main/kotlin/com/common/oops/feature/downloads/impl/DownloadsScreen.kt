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
package com.common.oops.feature.downloads.impl

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import com.common.oops.core.ui.OopsEmptyStatePlaceholder
import com.common.oops.core.ui.OopsEmptyStateShape
import com.common.oops.feature.downloads.impl.components.DeleteDownloadsDialog
import com.common.oops.feature.downloads.impl.components.DownloadDetailsBottomSheet
import com.common.oops.feature.downloads.impl.components.DownloadListItem
import com.common.oops.feature.downloads.impl.components.DownloadsFilterChipsRow
import com.common.oops.feature.downloads.impl.components.DownloadsOverflowMenu
import com.common.oops.feature.downloads.impl.components.DownloadsSelectionFloatingToolbar
import com.common.oops.feature.downloads.impl.components.DownloadsSelectionTopBar
import com.common.oops.feature.downloads.impl.components.RenameDownloadDialog
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun DownloadsRoute(
    onNavigateBack: () -> Unit,
    onOpenSourcePage: (String) -> Unit = {},
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedLinkMsg = stringResource(R.string.feature_downloads_impl_copied_link)
    val copiedLinksMsg = stringResource(R.string.feature_downloads_impl_copied_links)
    val openFailedMsg = stringResource(R.string.feature_downloads_impl_open_failed)
    val allDeletedMsg = stringResource(R.string.feature_downloads_impl_all_deleted)
    val undoLabel = stringResource(R.string.feature_downloads_impl_undo)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DownloadsEvent.ShowDeleteAllUndo -> {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        val undone = withContext(NonCancellable) {
                            onShowSnackbar(allDeletedMsg, undoLabel)
                        }
                        if (undone) {
                            viewModel.onUndoDeleteAll(event.ids)
                        } else {
                            viewModel.onCommitDeleteAll(event.ids)
                        }
                    }
                }
            }
        }
    }

    DownloadsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onPause = viewModel::onPause,
        onResume = viewModel::onResume,
        onCancel = viewModel::onCancel,
        onRetry = viewModel::onRetry,
        onDeleteDownloads = viewModel::onDeleteDownloads,
        onRenameDownload = viewModel::onRenameDownload,
        onFilterSelected = viewModel::onFilterSelected,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSearchActiveChange = viewModel::onSearchActiveChange,
        onStartSelection = viewModel::onStartSelection,
        onToggleSelection = viewModel::onToggleSelection,
        onSelectAll = viewModel::onSelectAll,
        onClearSelection = viewModel::onClearSelection,
        onPauseAllActive = viewModel::onPauseAllActive,
        onResumeAllPaused = viewModel::onResumeAllPaused,
        onClearCompleted = viewModel::onClearCompleted,
        onDeleteAll = viewModel::onDeleteAll,
        onCopyLinks = { urls ->
            viewModel.onCopyLinks(urls)
            val msg = if (urls.size > 1) copiedLinksMsg else copiedLinkMsg
            scope.launch { onShowSnackbar(msg, null) }
        },
        onOpenFile = { record ->
            if (!openDownloadUri(context, record)) {
                scope.launch { onShowSnackbar(openFailedMsg, null) }
            }
        },
        onShareFiles = { records ->
            shareDownloadUris(context, records)
        },
        onOpenSourcePage = onOpenSourcePage,
        modifier = modifier,
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)
@Composable
internal fun DownloadsScreen(
    uiState: DownloadsUiState,
    onNavigateBack: () -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDeleteDownloads: (Set<String>, Boolean) -> Unit,
    onRenameDownload: (String, String) -> Unit,
    onFilterSelected: (DownloadFilterCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onSearchActiveChange: (Boolean) -> Unit = {},
    onStartSelection: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onPauseAllActive: () -> Unit,
    onResumeAllPaused: () -> Unit,
    onClearCompleted: () -> Unit,
    onDeleteAll: () -> Unit,
    onCopyLinks: (List<String>) -> Unit,
    onOpenFile: (DownloadRecord) -> Unit,
    onShareFiles: (List<DownloadRecord>) -> Unit,
    onOpenSourcePage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentState = uiState as? DownloadsUiState.Content
    val downloads = contentState?.downloads.orEmpty()
    val sections = contentState?.sections.orEmpty()
    val totalDownloadsCount = contentState?.totalDownloadsCount ?: 0
    val selectedFilter = contentState?.selectedFilter ?: DownloadFilterCategory.ALL
    val availableFilters = contentState?.availableFilters ?: DownloadFilterCategory.entries
    val showFilterChips = contentState?.showFilterChips ?: false
    val searchQuery = contentState?.searchQuery.orEmpty()
    val isSearchActive = contentState?.isSearchActive ?: false
    val selectedIds = contentState?.selectedIds.orEmpty()
    val isSelectionMode = selectedIds.isNotEmpty()
    val hasAnyDownloads = totalDownloadsCount > 0
    val hasActive = downloads.any {
        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
    }
    val hasPaused = downloads.any { it.status == DownloadStatus.PAUSED }
    val hasCompleted = downloads.any { it.status == DownloadStatus.COMPLETED }

    val textFieldState = rememberTextFieldState(initialText = searchQuery)
    var showOverflowMenu by remember { mutableStateOf(false) }

    var sheetRecord by remember { mutableStateOf<DownloadRecord?>(null) }
    var deleteDialogIds by remember { mutableStateOf<Set<String>?>(null) }
    var renameTarget by remember { mutableStateOf<DownloadRecord?>(null) }

    val selectedRecords = remember(downloads, selectedIds) {
        downloads.filter { it.id in selectedIds }
    }

    BackHandler(enabled = isSelectionMode) {
        onClearSelection()
    }

    BackHandler(enabled = !isSelectionMode && isSearchActive) {
        onSearchActiveChange(false)
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { query ->
                if (query != searchQuery) {
                    onSearchQueryChange(query)
                }
            }
    }

    LaunchedEffect(searchQuery) {
        if (textFieldState.text.toString() != searchQuery) {
            textFieldState.setTextAndPlaceCursorAtEnd(searchQuery)
        }
    }

    LaunchedEffect(hasAnyDownloads, isSelectionMode) {
        if (!hasAnyDownloads || isSelectionMode) {
            showOverflowMenu = false
            if (isSearchActive) {
                onSearchActiveChange(false)
            }
        }
        if (isSelectionMode) {
            sheetRecord = null
        }
    }

    Scaffold(
        modifier = if (isSelectionMode || isSearchActive) {
            modifier
        } else {
            modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        },
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.exclude(WindowInsets.navigationBars),
        topBar = {
            val topBarMode = when {
                isSelectionMode -> DownloadsTopBarMode.SELECTION
                isSearchActive -> DownloadsTopBarMode.SEARCH
                else -> DownloadsTopBarMode.NORMAL
            }
            val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
            val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                targetState = topBarMode,
                transitionSpec = {
                    (fadeIn(animationSpec = effectsSpec) + slideInVertically(animationSpec = spatialSpec) { -it / 4 })
                        .togetherWith(
                            fadeOut(animationSpec = effectsSpec) +
                                slideOutVertically(animationSpec = spatialSpec) { -it / 4 },
                        )
                        .using(SizeTransform(clip = true))
                },
                label = "downloads_top_bar",
            ) { mode ->
                when (mode) {
                    DownloadsTopBarMode.SELECTION -> {
                        DownloadsSelectionTopBar(
                            selectedCount = selectedIds.size,
                            onCancelSelection = onClearSelection,
                            onSelectAll = onSelectAll,
                        )
                    }

                    DownloadsTopBarMode.SEARCH -> {
                        DownloadsInlineSearchBar(
                            textFieldState = textFieldState,
                            onCloseSearch = { onSearchActiveChange(false) },
                        )
                    }

                    DownloadsTopBarMode.NORMAL -> {
                        MediumFlexibleTopAppBar(
                            title = {
                                Text(
                                    text = stringResource(R.string.feature_downloads_impl_title),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            navigationIcon = {
                                DownloadsTooltipIconButton(
                                    iconRes = OopsIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.feature_downloads_impl_back),
                                    onClick = onNavigateBack,
                                )
                            },
                            actions = {
                                if (hasAnyDownloads) {
                                    DownloadsTooltipIconButton(
                                        iconRes = OopsIcons.Search,
                                        contentDescription = stringResource(R.string.feature_downloads_impl_search),
                                        onClick = { onSearchActiveChange(true) },
                                    )
                                    Box {
                                        DownloadsTooltipIconButton(
                                            iconRes = OopsIcons.MoreVert,
                                            contentDescription = stringResource(
                                                R.string.feature_downloads_impl_more_options,
                                            ),
                                            onClick = { showOverflowMenu = true },
                                        )
                                        DownloadsOverflowMenu(
                                            expanded = showOverflowMenu,
                                            hasActive = hasActive,
                                            hasPaused = hasPaused,
                                            hasCompleted = hasCompleted,
                                            onDismiss = { showOverflowMenu = false },
                                            onPauseAllActive = {
                                                showOverflowMenu = false
                                                onPauseAllActive()
                                            },
                                            onResumeAllPaused = {
                                                showOverflowMenu = false
                                                onResumeAllPaused()
                                            },
                                            onClearCompleted = {
                                                showOverflowMenu = false
                                                onClearCompleted()
                                            },
                                            onDeleteAll = {
                                                showOverflowMenu = false
                                                val ids = downloads.mapTo(LinkedHashSet()) { it.id }
                                                if (ids.isNotEmpty()) {
                                                    deleteDialogIds = ids
                                                }
                                            },
                                        )
                                    }
                                }
                            },
                            scrollBehavior = scrollBehavior,
                        )
                    }
                }
            }
        },
    ) { padding ->
        when (uiState) {
            DownloadsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator()
                }
            }

            is DownloadsUiState.Content -> {
                if (!hasAnyDownloads) {
                    OopsEmptyStatePlaceholder(
                        iconRes = OopsIcons.Downloads,
                        title = stringResource(R.string.feature_downloads_impl_empty_title),
                        subtitle = stringResource(R.string.feature_downloads_impl_empty_subtitle),
                        badgeShape = OopsEmptyStateShape.Hexagon,
                        modifier = Modifier.padding(padding),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                    ) {
                        // Placed first for accessibility focus order before scrolling content.
                        AnimatedVisibility(
                            visible = isSelectionMode,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut() + slideOutVertically { it / 2 },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .offset(y = -FloatingToolbarDefaults.ScreenOffset)
                                .zIndex(1f),
                        ) {
                            val hasShareable = selectedRecords.any {
                                it.status == DownloadStatus.COMPLETED && !it.destinationUri.isNullOrBlank()
                            }
                            DownloadsSelectionFloatingToolbar(
                                canShare = hasShareable,
                                onShareSelected = { onShareFiles(selectedRecords) },
                                onDeleteSelected = {
                                    deleteDialogIds = selectedIds
                                },
                            )
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 0.dp,
                                bottom = (if (isSelectionMode) 96.dp else 24.dp) + navBarPadding,
                            ),
                            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        ) {
                            stickyHeader(
                                key = "filter_chips",
                                contentType = "filter_chips",
                            ) {
                                AnimatedVisibility(
                                    visible = showFilterChips,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    DownloadsFilterChipsRow(
                                        selectedFilter = selectedFilter,
                                        onSelectFilter = onFilterSelected,
                                        availableFilters = availableFilters,
                                    )
                                }
                            }

                            if (sections.isEmpty()) {
                                item(
                                    key = "filter_empty",
                                    contentType = "filter_empty",
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillParentMaxHeight(0.72f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val isSearchEmpty = isSearchActive && searchQuery.isNotBlank()
                                        OopsEmptyStatePlaceholder(
                                            iconRes = if (isSearchEmpty) {
                                                OopsIcons.SearchOff
                                            } else {
                                                OopsIcons.FolderOff
                                            },
                                            title = stringResource(
                                                if (isSearchEmpty) {
                                                    R.string.feature_downloads_impl_search_no_results
                                                } else {
                                                    R.string.feature_downloads_impl_filter_empty_title
                                                },
                                            ),
                                            subtitle = stringResource(
                                                if (isSearchEmpty) {
                                                    R.string.feature_downloads_impl_search_no_results_subtitle
                                                } else {
                                                    R.string.feature_downloads_impl_filter_empty_subtitle
                                                },
                                            ),
                                            badgeShape = OopsEmptyStateShape.Scalloped,
                                            badgeSize = 84.dp,
                                            iconSize = 36.dp,
                                        )
                                    }
                                }
                            } else {
                                sections.forEachIndexed { sectionIndex, section ->
                                    item(
                                        key = "header-${section.key}",
                                        contentType = "date_header",
                                    ) {
                                        val headerText = when (val bucket = section.bucket) {
                                            DownloadDateBucket.Today ->
                                                stringResource(R.string.feature_downloads_impl_group_today)

                                            DownloadDateBucket.Yesterday ->
                                                stringResource(R.string.feature_downloads_impl_group_yesterday)

                                            is DownloadDateBucket.Date -> bucket.formattedLabel
                                        }
                                        Text(
                                            text = headerText,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(
                                                start = 20.dp,
                                                end = 20.dp,
                                                top = if (sectionIndex == 0) 6.dp else 16.dp,
                                                bottom = 6.dp,
                                            ),
                                        )
                                    }
                                    itemsIndexed(
                                        items = section.records,
                                        key = { _, item -> item.id },
                                        contentType = { _, _ -> "download_item" },
                                    ) { index, record ->
                                        val isSelected = record.id in selectedIds
                                        val dismissState = rememberSwipeToDismissBoxState()
                                        val itemShape = ListItemDefaults.segmentedShapes(
                                            index = index,
                                            count = section.records.size,
                                        ).shape
                                        val restColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                        val dismissColor = MaterialTheme.colorScheme.errorContainer

                                        SwipeToDismissBox(
                                            state = dismissState,
                                            gesturesEnabled = !isSelectionMode,
                                            onDismiss = {
                                                onDeleteDownloads(setOf(record.id), false)
                                            },
                                            backgroundContent = {
                                                val alignment = when (dismissState.dismissDirection) {
                                                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                                    SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                                                    SwipeToDismissBoxValue.Settled -> null
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(itemShape)
                                                        .drawBehind {
                                                            if (dismissState.dismissDirection != SwipeToDismissBoxValue.Settled) {
                                                                drawRect(
                                                                    lerp(
                                                                        restColor,
                                                                        dismissColor,
                                                                        dismissState.progress,
                                                                    ),
                                                                )
                                                            }
                                                        }
                                                        .padding(horizontal = 20.dp),
                                                ) {
                                                    if (alignment != null) {
                                                        Icon(
                                                            painter = painterResource(OopsIcons.Delete),
                                                            contentDescription = stringResource(
                                                                R.string.feature_downloads_impl_delete,
                                                            ),
                                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .wrapContentSize(alignment),
                                                        )
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .padding(horizontal = 16.dp)
                                                .animateItem(),
                                        ) {
                                            DownloadListItem(
                                                record = record,
                                                index = index,
                                                count = section.records.size,
                                                isSelected = isSelected,
                                                isSelectionMode = isSelectionMode,
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        onToggleSelection(record.id)
                                                    } else if (record.status == DownloadStatus.COMPLETED) {
                                                        onOpenFile(record)
                                                    } else {
                                                        sheetRecord = record
                                                    }
                                                },
                                                onLongClick = {
                                                    if (!isSelectionMode) {
                                                        onStartSelection(record.id)
                                                    } else {
                                                        onToggleSelection(record.id)
                                                    }
                                                },
                                                onMenuClick = { sheetRecord = record },
                                                onPause = { onPause(record.id) },
                                                onResume = { onResume(record.id) },
                                                onCancel = { onCancel(record.id) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    sheetRecord?.let { target ->
        val activeRecord = downloads.find { it.id == target.id } ?: target
        DownloadDetailsBottomSheet(
            record = activeRecord,
            onDismiss = { sheetRecord = null },
            onOpen = {
                sheetRecord = null
                onOpenFile(activeRecord)
            },
            onShare = {
                sheetRecord = null
                onShareFiles(listOf(activeRecord))
            },
            onDelete = {
                sheetRecord = null
                deleteDialogIds = setOf(activeRecord.id)
            },
            onCopyLink = {
                sheetRecord = null
                onCopyLinks(listOf(activeRecord.url))
            },
            onRename = {
                sheetRecord = null
                renameTarget = activeRecord
            },
            onOpenSourcePage = {
                sheetRecord = null
                onOpenSourcePage(activeRecord.url)
            },
            onShowFileLocation = {
                sheetRecord = null
                openDownloadsFolder(context)
            },
            onPause = { onPause(activeRecord.id) },
            onResume = { onResume(activeRecord.id) },
            onCancel = { onCancel(activeRecord.id) },
            onRetry = { onRetry(activeRecord.id) },
        )
    }

    deleteDialogIds?.let { ids ->
        val singleName = if (ids.size == 1) {
            downloads.find { it.id == ids.first() }?.fileName
        } else {
            null
        }
        DeleteDownloadsDialog(
            targetCount = ids.size,
            singleFileName = singleName,
            onConfirmDelete = { deleteFromDevice ->
                deleteDialogIds = null
                onDeleteDownloads(ids, deleteFromDevice)
            },
            onDismiss = { deleteDialogIds = null },
        )
    }

    renameTarget?.let { target ->
        RenameDownloadDialog(
            initialFileName = target.fileName,
            onConfirmRename = { newName ->
                renameTarget = null
                onRenameDownload(target.id, newName)
            },
            onDismiss = { renameTarget = null },
        )
    }
}

@Composable
private fun DownloadsInlineSearchBar(
    textFieldState: TextFieldState,
    onCloseSearch: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val hasQuery = textFieldState.text.isNotEmpty()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            TextField(
                state = textFieldState,
                lineLimits = TextFieldLineLimits.SingleLine,
                placeholder = {
                    Text(text = stringResource(R.string.feature_downloads_impl_search_placeholder))
                },
                leadingIcon = {
                    DownloadsTooltipIconButton(
                        iconRes = OopsIcons.ChevronLeft,
                        contentDescription = stringResource(R.string.feature_downloads_impl_back),
                        onClick = {
                            textFieldState.clearText()
                            onCloseSearch()
                        },
                    )
                },
                trailingIcon = if (hasQuery) {
                    {
                        IconButton(onClick = { textFieldState.clearText() }) {
                            Icon(
                                painter = painterResource(OopsIcons.CancelFilled),
                                contentDescription = stringResource(R.string.feature_downloads_impl_clear_search),
                            )
                        }
                    }
                } else {
                    null
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
    }
}

private enum class DownloadsTopBarMode {
    NORMAL,
    SEARCH,
    SELECTION,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadsTooltipIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            TooltipAnchorPosition.Below,
        ),
        tooltip = {
            PlainTooltip(
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Assertive
                    paneTitle = contentDescription
                },
            ) {
                Text(text = contentDescription)
            }
        },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        IconButton(onClick = onClick) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
            )
        }
    }
}
