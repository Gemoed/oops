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
package com.common.lore.feature.tabs.impl

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.feature.tabs.impl.components.ActiveTabListItem
import com.common.lore.feature.tabs.impl.components.ArchivedTabsSection
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun TabsRoute(
    onDismiss: () -> Unit,
    onShowUndoSnackbar: suspend (message: String, actionLabel: String) -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: TabsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val undoLabel = stringResource(R.string.feature_tabs_impl_undo)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                TabsEvent.DismissSheet -> onDismiss()
                is TabsEvent.ShowUndoSnackbar -> {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        val undone = withContext(NonCancellable) {
                            onShowUndoSnackbar(event.message, undoLabel)
                        }
                        if (undone) {
                            viewModel.onUndoClose()
                        }
                    }
                }
            }
        }
    }

    BackHandler(onBack = onDismiss)

    TabsSheetScreen(
        uiState = uiState,
        onDismiss = onDismiss,
        onNewTabClick = viewModel::onNewTabClick,
        onTabClick = viewModel::onTabClick,
        onCloseTab = viewModel::onCloseTab,
        onToggleArchivedExpanded = viewModel::onToggleArchivedExpanded,
        onRestoreArchivedTab = viewModel::onRestoreArchivedTab,
        onCloseArchivedTab = viewModel::onCloseArchivedTab,
        onClearAllArchivedTabs = viewModel::onClearAllArchivedTabs,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TabsSheetScreen(
    uiState: TabsUiState,
    onDismiss: () -> Unit,
    onNewTabClick: () -> Unit,
    onTabClick: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleArchivedExpanded: () -> Unit,
    onRestoreArchivedTab: (String) -> Unit,
    onCloseArchivedTab: (String) -> Unit,
    onClearAllArchivedTabs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val readyState = uiState as TabsUiState.Ready
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .clickable(
                    interactionSource = sheetInteraction,
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = BottomSheetDefaults.ContainerColor,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    BottomSheetDefaults.DragHandle()
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.feature_tabs_impl_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    FilledTonalButton(onClick = onNewTabClick) {
                        Icon(
                            imageVector = LoreIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.feature_tabs_impl_new_tab))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (readyState.activeTabs.isEmpty()) {
                        item(key = "empty-active") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.feature_tabs_impl_empty_active),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(
                            items = readyState.activeTabs,
                            key = { it.id },
                        ) { tab ->
                            ActiveTabListItem(
                                tab = tab,
                                isSelected = tab.id == readyState.selectedTabId,
                                onClick = { onTabClick(tab.id) },
                                onClose = { onCloseTab(tab.id) },
                            )
                        }
                    }

                    if (readyState.archivedTabs.isNotEmpty()) {
                        item(key = "archived-section") {
                            Spacer(modifier = Modifier.height(4.dp))
                            ArchivedTabsSection(
                                archivedTabs = readyState.archivedTabs,
                                isExpanded = readyState.isArchivedExpanded,
                                onToggleExpanded = onToggleArchivedExpanded,
                                onRestoreTab = onRestoreArchivedTab,
                                onCloseArchivedTab = onCloseArchivedTab,
                                onClearAllArchived = onClearAllArchivedTabs,
                            )
                        }
                    }
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun TabsSheetScreenPreview() {
    val now = 1_700_000_000_000L
    LoreTheme {
        TabsSheetScreen(
            uiState = TabsUiState.Ready(
                activeTabs = listOf(
                    TabSummary(
                        id = "1",
                        url = "https://kotlinlang.org",
                        title = "Kotlin Programming Language",
                        createdAtEpochMs = now,
                        lastAccessedAtEpochMs = now,
                    ),
                    TabSummary(
                        id = "2",
                        url = "https://example.org",
                        title = "Example Domain",
                        createdAtEpochMs = now - 60_000L,
                        lastAccessedAtEpochMs = now - 60_000L,
                    ),
                ),
                archivedTabs = listOf(
                    TabSummary(
                        id = "3",
                        url = "https://developer.android.com",
                        title = "Android Developers",
                        createdAtEpochMs = now - 200_000_000L,
                        lastAccessedAtEpochMs = now - 200_000_000L,
                    ),
                ),
                selectedTabId = "1",
                isArchivedExpanded = true,
            ),
            onDismiss = {},
            onNewTabClick = {},
            onTabClick = {},
            onCloseTab = {},
            onToggleArchivedExpanded = {},
            onRestoreArchivedTab = {},
            onCloseArchivedTab = {},
            onClearAllArchivedTabs = {},
        )
    }
}
