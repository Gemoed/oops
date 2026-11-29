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
package com.common.lore.feature.settings.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.SubcomposeAsyncImage
import com.common.lore.core.data.repository.TabRepository
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.URI
import javax.inject.Inject

sealed interface ArchiveSettingsUiState {
    data object Loading : ArchiveSettingsUiState

    data class Success(
        val archivedTabs: List<TabSummary>,
    ) : ArchiveSettingsUiState
}

@HiltViewModel
class ArchiveSettingsViewModel @Inject constructor(
    private val tabRepository: TabRepository,
    userDataRepository: UserDataRepository,
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
) : ViewModel() {
    val uiState: StateFlow<ArchiveSettingsUiState> = combine(
        tabRepository.tabs,
        userDataRepository.userData,
    ) { persistedTabs, userData ->
        val summaries = persistedTabs.map { tab ->
            TabSummary(
                id = tab.id,
                url = tab.url,
                title = tab.title,
                createdAtEpochMs = tab.createdAtEpochMs,
                lastAccessedAtEpochMs = tab.lastAccessedAtEpochMs,
                parentTabId = tab.parentTabId,
                faviconUrl = tab.faviconUrl,
                thumbnailPath = tab.thumbnailPath,
            )
        }
        val snapshot = BrowserTabsSnapshot(
            tabs = summaries,
            selectedTabId = persistedTabs.firstOrNull { it.isSelected }?.id,
        )
        val partitioned = getPartitionedTabs(
            snapshot = snapshot,
            autoArchiveDuration = userData.autoArchiveDuration,
        )
        ArchiveSettingsUiState.Success(archivedTabs = partitioned.archivedTabs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArchiveSettingsUiState.Loading,
    )

    fun onDeleteArchivedTab(tabId: String) {
        viewModelScope.launch {
            tabRepository.deleteTabs(setOf(tabId))
        }
    }

    fun onClearArchive() {
        val archivedIds = (uiState.value as? ArchiveSettingsUiState.Success)
            ?.archivedTabs
            ?.map { it.id }
            ?.toSet()
            .orEmpty()
        if (archivedIds.isEmpty()) return
        viewModelScope.launch {
            tabRepository.deleteTabs(archivedIds)
        }
    }
}

@Composable
internal fun ArchiveSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ArchiveSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ArchiveSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onDeleteArchivedTab = viewModel::onDeleteArchivedTab,
        onClearArchive = viewModel::onClearArchive,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ArchiveSettingsScreen(
    uiState: ArchiveSettingsUiState,
    onNavigateBack: () -> Unit,
    onDeleteArchivedTab: (String) -> Unit,
    onClearArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val expandedFab by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val hasArchivedTabs = uiState is ArchiveSettingsUiState.Success && uiState.archivedTabs.isNotEmpty()

    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_archive),
        subtitle = stringResource(R.string.feature_settings_impl_archive_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        floatingActionButton = {
            if (hasArchivedTabs) {
                ExtendedFloatingActionButton(
                    onClick = { showClearConfirmDialog = true },
                    modifier = Modifier.navigationBarsPadding(),
                    expanded = expandedFab,
                    icon = {
                        Icon(
                            painter = painterResource(LoreIcons.TrashPermanently),
                            contentDescription = stringResource(R.string.feature_settings_impl_archive_clear_all),
                        )
                    },
                    text = {
                        Text(text = stringResource(R.string.feature_settings_impl_archive_clear_all))
                    },
                )
            }
        },
    ) { padding ->
        when (uiState) {
            ArchiveSettingsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is ArchiveSettingsUiState.Success -> {
                if (uiState.archivedTabs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.feature_settings_impl_archive_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val itemColors = settingsSegmentedColors()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = settingsLazyListContentPadding(),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    ) {
                        itemsIndexed(
                            items = uiState.archivedTabs,
                            key = { _, tab -> tab.id },
                        ) { index, tab ->
                            val domain = extractArchiveDomain(tab.url)
                            val title = tab.title.ifBlank {
                                domain.ifBlank {
                                    stringResource(R.string.feature_settings_impl_archive_untitled)
                                }
                            }
                            SegmentedListItem(
                                onClick = {},
                                shapes = ListItemDefaults.segmentedShapes(
                                    index = index,
                                    count = uiState.archivedTabs.size,
                                ),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    ArchivedTabFavicon(faviconUrl = tab.faviconUrl)
                                },
                                supportingContent = if (domain.isNotBlank()) {
                                    {
                                        Text(
                                            text = domain,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                } else {
                                    null
                                },
                                trailingContent = {
                                    IconButton(onClick = { onDeleteArchivedTab(tab.id) }) {
                                        Icon(
                                            painter = painterResource(LoreIcons.TrashCan),
                                            contentDescription = stringResource(
                                                R.string.feature_settings_impl_archive_delete,
                                            ),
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
                    }
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = {
                Text(text = stringResource(R.string.feature_settings_impl_archive_clear_dialog_title))
            },
            text = {
                Text(text = stringResource(R.string.feature_settings_impl_archive_clear_dialog_body))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearArchive()
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_clear_action))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearConfirmDialog = false }) {
                    Text(text = stringResource(R.string.feature_settings_impl_cancel_action))
                }
            },
        )
    }
}

@Composable
private fun ArchivedTabFavicon(
    faviconUrl: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        if (!faviconUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = faviconUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                error = { ArchivedTabFallbackIcon() },
                loading = { ArchivedTabFallbackIcon() },
            )
        } else {
            ArchivedTabFallbackIcon()
        }
    }
}

@Composable
private fun ArchivedTabFallbackIcon() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(LoreIcons.Window),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun extractArchiveDomain(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return ""
    return runCatching {
        URI(trimmed).host?.removePrefix("www.").orEmpty().ifBlank { trimmed }
    }.getOrDefault(trimmed)
}

@ThemePreviews
@Composable
private fun ArchiveSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            ArchiveSettingsScreen(
                uiState = ArchiveSettingsUiState.Success(
                    archivedTabs = listOf(
                        TabSummary(
                            id = "1",
                            url = "https://www.theverge.com/2026/11/28/android-material-3",
                            title = "Material 3 Expressive arrives on Android",
                            createdAtEpochMs = 1L,
                            lastAccessedAtEpochMs = 1L,
                        ),
                        TabSummary(
                            id = "2",
                            url = "https://developer.android.com/jetpack/compose",
                            title = "Jetpack Compose Documentation",
                            createdAtEpochMs = 2L,
                            lastAccessedAtEpochMs = 2L,
                        ),
                    ),
                ),
                onNavigateBack = {},
                onDeleteArchivedTab = {},
                onClearArchive = {},
            )
        }
    }
}
