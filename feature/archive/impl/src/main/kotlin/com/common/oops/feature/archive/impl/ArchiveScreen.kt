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
package com.common.oops.feature.archive.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.ui.DevicePreviews
import com.common.oops.core.ui.OopsEmptyStatePlaceholder
import com.common.oops.core.ui.OopsEmptyStateShape
import com.common.oops.feature.archive.impl.components.ArchiveListItem
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ArchiveRoute(
    onNavigateBack: () -> Unit,
    onTabRestored: () -> Unit,
    onShowSnackbar: suspend (message: String, actionLabel: String?) -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: ArchiveViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val undoLabel = stringResource(R.string.feature_archive_impl_undo)
    val clearedMessage = stringResource(R.string.feature_archive_impl_cleared)
    val deletedFallbackMessage = stringResource(R.string.feature_archive_impl_item_deleted_fallback)
    val deletedFormat = stringResource(R.string.feature_archive_impl_item_deleted)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ArchiveEvent.OpenRestoredTab -> onTabRestored()

                is ArchiveEvent.ShowDeletedUndo -> {
                    val message = if (event.itemLabel.isNotBlank()) {
                        String.format(deletedFormat, event.itemLabel)
                    } else {
                        deletedFallbackMessage
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        val undone = withContext(NonCancellable) {
                            onShowSnackbar(message, undoLabel)
                        }
                        if (undone) {
                            viewModel.onUndoDelete()
                        }
                    }
                }

                ArchiveEvent.ShowCleared -> {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        onShowSnackbar(clearedMessage, null)
                    }
                }
            }
        }
    }

    ArchiveScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onClearSearch = viewModel::onClearSearch,
        onRestoreArchivedTab = viewModel::onRestoreArchivedTab,
        onDeleteArchivedTab = viewModel::onDeleteArchivedTab,
        onClearArchive = viewModel::onClearArchive,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ArchiveScreen(
    uiState: ArchiveUiState,
    onNavigateBack: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onRestoreArchivedTab: (String) -> Unit,
    onDeleteArchivedTab: (TabSummary) -> Unit,
    onClearArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val expandedFab by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val hasAnyArchivedTabs = (uiState as? ArchiveUiState.Ready)?.hasAnyArchivedTabs == true
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.exclude(WindowInsets.navigationBars),
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.feature_archive_impl_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = {
                    Text(
                        text = stringResource(R.string.feature_archive_impl_subtitle),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 8.dp, end = 4.dp)) {
                        FilledTonalIconButton(onClick = onNavigateBack) {
                            Icon(
                                painter = painterResource(OopsIcons.ChevronLeft),
                                contentDescription = stringResource(R.string.feature_archive_impl_back),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (hasAnyArchivedTabs) {
                ExtendedFloatingActionButton(
                    onClick = { showClearConfirmDialog = true },
                    modifier = Modifier.navigationBarsPadding(),
                    expanded = expandedFab,
                    icon = {
                        Icon(
                            painter = painterResource(OopsIcons.TrashPermanently),
                            contentDescription = stringResource(R.string.feature_archive_impl_clear_all),
                        )
                    },
                    text = {
                        Text(text = stringResource(R.string.feature_archive_impl_clear_all))
                    },
                )
            }
        },
    ) { padding ->
        when (uiState) {
            ArchiveUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is ArchiveUiState.Ready -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    if (uiState.hasAnyArchivedTabs || uiState.query.isNotEmpty()) {
                        OutlinedTextField(
                            value = uiState.query,
                            onValueChange = onSearchQueryChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            placeholder = {
                                Text(text = stringResource(R.string.feature_archive_impl_search_placeholder))
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(OopsIcons.MagnifyingGlass),
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = if (uiState.query.isNotEmpty()) {
                                {
                                    IconButton(onClick = onClearSearch) {
                                        Icon(
                                            painter = painterResource(OopsIcons.Cross),
                                            contentDescription = stringResource(R.string.feature_archive_impl_clear_search),
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }

                    if (uiState.sections.isEmpty()) {
                        val isSearchEmpty = uiState.query.isNotBlank()
                        OopsEmptyStatePlaceholder(
                            iconRes = if (isSearchEmpty) {
                                OopsIcons.PageCrossFilled
                            } else {
                                OopsIcons.ArchiveFilled
                            },
                            title = stringResource(
                                if (isSearchEmpty) {
                                    R.string.feature_archive_impl_empty_search_title
                                } else {
                                    R.string.feature_archive_impl_empty_title
                                },
                            ),
                            subtitle = stringResource(
                                if (isSearchEmpty) {
                                    R.string.feature_archive_impl_empty_search_subtitle
                                } else {
                                    R.string.feature_archive_impl_empty_subtitle
                                },
                            ),
                            badgeShape = if (isSearchEmpty) {
                                OopsEmptyStateShape.Scalloped
                            } else {
                                OopsEmptyStateShape.Clover
                            },
                        )
                    } else {
                        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        val itemColors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 8.dp,
                                end = 16.dp,
                                bottom = navBarBottom + 88.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        ) {
                            uiState.sections.forEachIndexed { sectionIndex, section ->
                                item(
                                    key = "header-${section.group.name}",
                                    contentType = "group_header",
                                ) {
                                    Text(
                                        text = stringResource(section.group.labelRes),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(
                                            start = 4.dp,
                                            top = if (sectionIndex == 0) 4.dp else 16.dp,
                                            bottom = 6.dp,
                                        ),
                                    )
                                }
                                itemsIndexed(
                                    items = section.tabs,
                                    key = { _, tab -> tab.id },
                                    contentType = { _, _ -> "archived_tab" },
                                ) { index, tab ->
                                    ArchiveListItem(
                                        tab = tab,
                                        index = index,
                                        count = section.tabs.size,
                                        colors = itemColors,
                                        onClick = { onRestoreArchivedTab(tab.id) },
                                        onDelete = { onDeleteArchivedTab(tab) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = {
                Text(text = stringResource(R.string.feature_archive_impl_clear_dialog_title))
            },
            text = {
                Text(text = stringResource(R.string.feature_archive_impl_clear_dialog_body))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearArchive()
                    },
                ) {
                    Text(text = stringResource(R.string.feature_archive_impl_clear_action))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearConfirmDialog = false }) {
                    Text(text = stringResource(R.string.feature_archive_impl_cancel_action))
                }
            },
        )
    }
}

internal class ArchiveUiStatePreviewParameterProvider : PreviewParameterProvider<ArchiveUiState> {
    override val values: Sequence<ArchiveUiState> = sequenceOf(
        ArchiveUiState.Ready(
            query = "",
            hasAnyArchivedTabs = true,
            sections = listOf(
                ArchiveTimeGroupSection(
                    group = ArchiveTimeGroup.YESTERDAY,
                    tabs = listOf(
                        TabSummary(
                            id = "1",
                            url = "https://www.theverge.com/2026/11/28/android-material-3",
                            title = "Material 3 Expressive arrives on Android",
                            createdAtEpochMs = 1L,
                            lastAccessedAtEpochMs = 1L,
                        ),
                    ),
                ),
                ArchiveTimeGroupSection(
                    group = ArchiveTimeGroup.THIS_WEEK,
                    tabs = listOf(
                        TabSummary(
                            id = "2",
                            url = "https://developer.android.com/jetpack/compose",
                            title = "Jetpack Compose Documentation",
                            createdAtEpochMs = 2L,
                            lastAccessedAtEpochMs = 2L,
                        ),
                    ),
                ),
            ),
        ),
        ArchiveUiState.Ready(
            query = "nonexistent",
            hasAnyArchivedTabs = true,
            sections = emptyList(),
        ),
        ArchiveUiState.Ready(
            query = "",
            hasAnyArchivedTabs = false,
            sections = emptyList(),
        ),
    )
}

@ThemePreviews
@Composable
private fun ArchiveScreenPreview(
    @PreviewParameter(ArchiveUiStatePreviewParameterProvider::class)
    uiState: ArchiveUiState,
) {
    OopsTheme {
        OopsBackground {
            ArchiveScreen(
                uiState = uiState,
                onNavigateBack = {},
                onSearchQueryChanged = {},
                onClearSearch = {},
                onRestoreArchivedTab = {},
                onDeleteArchivedTab = {},
                onClearArchive = {},
            )
        }
    }
}

@DevicePreviews
@Composable
private fun ArchiveScreenDevicePreview() {
    OopsTheme {
        OopsBackground {
            ArchiveScreen(
                uiState = ArchiveUiStatePreviewParameterProvider().values.first(),
                onNavigateBack = {},
                onSearchQueryChanged = {},
                onClearSearch = {},
                onRestoreArchivedTab = {},
                onDeleteArchivedTab = {},
                onClearArchive = {},
            )
        }
    }
}
