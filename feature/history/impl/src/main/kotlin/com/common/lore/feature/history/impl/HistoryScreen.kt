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
package com.common.lore.feature.history.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.ui.DevicePreviews
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.history.impl.components.HistoryListItem
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun HistoryRoute(
    onNavigateBack: () -> Unit,
    onOpenUrl: () -> Unit,
    onShowSnackbar: suspend (message: String, actionLabel: String?) -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val deletedMessage = stringResource(R.string.feature_history_impl_entry_deleted)
    val undoLabel = stringResource(R.string.feature_history_impl_undo)
    val clearedMessage = stringResource(R.string.feature_history_impl_history_cleared)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                HistoryEvent.OpenUrl -> onOpenUrl()

                HistoryEvent.ShowDeletedUndo -> {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        val undone = withContext(NonCancellable) {
                            onShowSnackbar(deletedMessage, undoLabel)
                        }
                        if (undone) {
                            viewModel.onUndoDelete()
                        }
                    }
                }

                HistoryEvent.ShowCleared -> {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        onShowSnackbar(clearedMessage, null)
                    }
                }
            }
        }
    }

    HistoryScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onClearSearch = viewModel::onClearSearch,
        onOpenEntry = viewModel::onOpenEntry,
        onDeleteEntry = viewModel::onDeleteEntry,
        onClearAll = viewModel::onClearAll,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryScreen(
    uiState: HistoryUiState,
    onNavigateBack: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onOpenEntry: (HistoryEntry) -> Unit,
    onDeleteEntry: (HistoryEntry) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val readyState = uiState as? HistoryUiState.Ready
    val hasEntries = readyState?.entries?.isNotEmpty() == true

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(R.string.feature_history_impl_history_title))
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painter = painterResource(LoreIcons.Plus),
                            contentDescription = stringResource(R.string.feature_history_impl_navigate_back),
                        )
                    }
                },
                actions = {
                    if (hasEntries) {
                        TextButton(onClick = onClearAll) {
                            Text(text = stringResource(R.string.feature_history_impl_clear_all))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
    ) { padding ->
        when (uiState) {
            HistoryUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is HistoryUiState.Ready -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    OutlinedTextField(
                        value = uiState.query,
                        onValueChange = onSearchQueryChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        placeholder = {
                            Text(text = stringResource(R.string.feature_history_impl_search_placeholder))
                        },
                        leadingIcon = {
                            Icon(painter = painterResource(LoreIcons.Plus), contentDescription = null)
                        },
                        trailingIcon = if (uiState.query.isNotEmpty()) {
                            {
                                IconButton(onClick = onClearSearch) {
                                    Icon(
                                        painter = painterResource(LoreIcons.Plus),
                                        contentDescription = stringResource(R.string.feature_history_impl_clear_search),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                    )

                    if (uiState.entries.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    if (uiState.query.isNotBlank()) {
                                        R.string.feature_history_impl_empty_history_search
                                    } else {
                                        R.string.feature_history_impl_empty_history
                                    },
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = uiState.entries,
                                key = { it.id },
                                contentType = { "history_item" },
                            ) { entry ->
                                HistoryListItem(
                                    entry = entry,
                                    onClick = { onOpenEntry(entry) },
                                    onDelete = { onDeleteEntry(entry) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal class HistoryUiStatePreviewParameterProvider : PreviewParameterProvider<HistoryUiState> {
    override val values: Sequence<HistoryUiState> = sequenceOf(
        HistoryUiState.Ready(
            query = "",
            entries = LorePreviewParameterData.sampleHistoryEntries,
        ),
        HistoryUiState.Ready(
            query = "compose",
            entries = listOf(LorePreviewParameterData.sampleHistoryEntries.first()),
        ),
        HistoryUiState.Ready(query = "", entries = emptyList()),
    )
}

@ThemePreviews
@Composable
private fun HistoryScreenPreview(
    @PreviewParameter(HistoryUiStatePreviewParameterProvider::class)
    uiState: HistoryUiState,
) {
    LoreTheme {
        LoreBackground {
            HistoryScreen(
                uiState = uiState,
                onNavigateBack = {},
                onSearchQueryChanged = {},
                onClearSearch = {},
                onOpenEntry = {},
                onDeleteEntry = {},
                onClearAll = {},
            )
        }
    }
}

@DevicePreviews
@Composable
private fun HistoryScreenDevicePreview() {
    LoreTheme {
        LoreBackground {
            HistoryScreen(
                uiState = HistoryUiStatePreviewParameterProvider().values.first(),
                onNavigateBack = {},
                onSearchQueryChanged = {},
                onClearSearch = {},
                onOpenEntry = {},
                onDeleteEntry = {},
                onClearAll = {},
            )
        }
    }
}
