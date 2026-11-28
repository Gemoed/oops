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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.ui.DevicePreviews
import com.common.lore.feature.tabs.impl.components.ArchivedTabsSection
import com.common.lore.feature.tabs.impl.components.TabBrowsingMode
import com.common.lore.feature.tabs.impl.components.TabModeToggle
import com.common.lore.feature.tabs.impl.components.TabPreviewCard
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue

@Composable
internal fun TabsRoute(
    onDismiss: () -> Unit,
    onShowUndoSnackbar: suspend (message: String, actionLabel: String) -> Boolean,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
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
        onSelectMode = viewModel::onSelectMode,
        onToggleViewMode = viewModel::onToggleViewMode,
        onNewTabClick = viewModel::onNewTabClick,
        onClearAllTabs = viewModel::onClearAllTabsInMode,
        onOpenSettings = onOpenSettings,
        onTabClick = viewModel::onTabClick,
        onCloseTab = viewModel::onCloseTab,
        onToggleArchivedExpanded = viewModel::onToggleArchivedExpanded,
        onRestoreArchivedTab = viewModel::onRestoreArchivedTab,
        onCloseArchivedTab = viewModel::onCloseArchivedTab,
        onClearAllArchivedTabs = viewModel::onClearAllArchivedTabs,
        modifier = modifier,
    )
}

@Composable
internal fun TabsSheetScreen(
    uiState: TabsUiState,
    onDismiss: () -> Unit,
    onSelectMode: (TabBrowsingMode) -> Unit,
    onToggleViewMode: () -> Unit,
    onNewTabClick: () -> Unit,
    onClearAllTabs: () -> Unit,
    onOpenSettings: () -> Unit,
    onTabClick: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleArchivedExpanded: () -> Unit,
    onRestoreArchivedTab: (String) -> Unit,
    onCloseArchivedTab: (String) -> Unit,
    onClearAllArchivedTabs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val readyState = uiState as TabsUiState.Ready
    val isPrivateMode = readyState.selectedMode == TabBrowsingMode.PRIVATE
    val displayTabs = if (isPrivateMode) readyState.privateTabs else readyState.activeTabs
    val cs = MaterialTheme.colorScheme
    val backgroundInteraction = remember { MutableInteractionSource() }

    val gradientColors = if (isPrivateMode) {
        listOf(
            cs.tertiaryContainer.copy(alpha = 0.85f),
            cs.surface,
            cs.tertiaryContainer.copy(alpha = 0.45f),
        )
    } else {
        listOf(
            cs.primaryContainer.copy(alpha = 0.48f),
            cs.surface,
            cs.secondaryContainer.copy(alpha = 0.42f),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cs.surface)
            .background(Brush.verticalGradient(gradientColors))
            .clickable(
                interactionSource = backgroundInteraction,
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TabModeToggle(
                    selectedMode = readyState.selectedMode,
                    normalCount = readyState.activeTabs.size + readyState.archivedTabs.size,
                    privateCount = readyState.privateTabs.size,
                    onSelectMode = onSelectMode,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        painter = painterResource(LoreIcons.Settings),
                        contentDescription = stringResource(R.string.feature_tabs_impl_settings),
                        tint = cs.onSurfaceVariant,
                    )
                }
            }

            if (isPrivateMode) {
                Text(
                    text = stringResource(R.string.feature_tabs_impl_private_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                )
            } else if (readyState.archivedTabs.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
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

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (displayTabs.isEmpty()) {
                    EmptyTabsPlaceholder(isPrivateMode = isPrivateMode)
                } else if (readyState.isGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(156.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(
                            items = displayTabs,
                            key = { it.id },
                        ) { tab ->
                            TabPreviewCard(
                                tab = tab,
                                isSelected = tab.id == readyState.selectedTabId,
                                compact = true,
                                onClick = { onTabClick(tab.id) },
                                onClose = { onCloseTab(tab.id) },
                            )
                        }
                    }
                } else {
                    val startIndex = remember(isPrivateMode, displayTabs.size, readyState.selectedTabId) {
                        displayTabs.indexOfFirst { it.id == readyState.selectedTabId }.coerceAtLeast(0)
                    }
                    val pagerState = rememberPagerState(initialPage = startIndex) { displayTabs.size }

                    LaunchedEffect(isPrivateMode) {
                        if (displayTabs.isNotEmpty()) {
                            pagerState.scrollToPage(startIndex.coerceIn(0, displayTabs.lastIndex))
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 56.dp),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxSize(),
                        key = { displayTabs[it].id },
                    ) { page ->
                        val tab = displayTabs[page]
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                            .absoluteValue
                            .coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(1f - pageOffset)
                                .graphicsLayer {
                                    val scale = 1f - 0.08f * pageOffset
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = 1f - 0.35f * pageOffset
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            TabPreviewCard(
                                tab = tab,
                                isSelected = tab.id == readyState.selectedTabId,
                                compact = false,
                                onClick = { onTabClick(tab.id) },
                                onClose = { onCloseTab(tab.id) },
                            )
                        }
                    }
                }
            }

            TabSwitcherBottomBar(
                isGridView = readyState.isGridView,
                isPrivateMode = isPrivateMode,
                hasTabs = displayTabs.isNotEmpty(),
                onToggleViewMode = onToggleViewMode,
                onNewTabClick = onNewTabClick,
                onClearAllTabs = onClearAllTabs,
            )
        }
    }
}

@Composable
private fun TabSwitcherBottomBar(
    isGridView: Boolean,
    isPrivateMode: Boolean,
    hasTabs: Boolean,
    onToggleViewMode: () -> Unit,
    onNewTabClick: () -> Unit,
    onClearAllTabs: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            IconButton(
                onClick = onToggleViewMode,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    painter = painterResource(if (isGridView) LoreIcons.ViewCarousel else LoreIcons.GridView),
                    contentDescription = stringResource(
                        if (isGridView) {
                            R.string.feature_tabs_impl_card_view
                        } else {
                            R.string.feature_tabs_impl_grid_view
                        },
                    ),
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        Surface(
            onClick = onNewTabClick,
            shape = CircleShape,
            color = if (isPrivateMode) cs.tertiary else cs.surfaceContainerHighest,
            contentColor = if (isPrivateMode) cs.onTertiary else cs.onSurface,
            modifier = Modifier
                .width(114.dp)
                .height(54.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(LoreIcons.Add),
                    contentDescription = stringResource(
                        if (isPrivateMode) {
                            R.string.feature_tabs_impl_new_private_tab
                        } else {
                            R.string.feature_tabs_impl_new_tab
                        },
                    ),
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            TextButton(
                onClick = onClearAllTabs,
                enabled = hasTabs,
            ) {
                Text(
                    text = stringResource(R.string.feature_tabs_impl_clear),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun EmptyTabsPlaceholder(isPrivateMode: Boolean) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .clip(RoundedCornerShape(34.dp))
                .background(if (isPrivateMode) cs.tertiaryContainer else cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (isPrivateMode) LoreIcons.VisibilityOff else LoreIcons.Add),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = if (isPrivateMode) cs.onTertiaryContainer else cs.onPrimaryContainer,
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(
                if (isPrivateMode) {
                    R.string.feature_tabs_impl_empty_private
                } else {
                    R.string.feature_tabs_impl_empty_active
                },
            ),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.feature_tabs_impl_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

internal class TabsUiStatePreviewParameterProvider : PreviewParameterProvider<TabsUiState> {
    private val now = 1_700_000_000_000L

    override val values: Sequence<TabsUiState> = sequenceOf(
        TabsUiState.Ready(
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
                    url = "https://developer.android.com/compose",
                    title = "Jetpack Compose",
                    createdAtEpochMs = now - 60_000L,
                    lastAccessedAtEpochMs = now - 60_000L,
                ),
                TabSummary(
                    id = "3",
                    url = "https://example.org",
                    title = "Example Domain",
                    createdAtEpochMs = now - 120_000L,
                    lastAccessedAtEpochMs = now - 120_000L,
                ),
            ),
            archivedTabs = listOf(
                TabSummary(
                    id = "a1",
                    url = "https://en.wikipedia.org",
                    title = "Wikipedia",
                    createdAtEpochMs = now - 200_000_000L,
                    lastAccessedAtEpochMs = now - 200_000_000L,
                ),
            ),
            selectedTabId = "1",
            selectedMode = TabBrowsingMode.NORMAL,
            isGridView = false,
        ),
        TabsUiState.Ready(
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
                    url = "https://developer.android.com/compose",
                    title = "Jetpack Compose",
                    createdAtEpochMs = now - 60_000L,
                    lastAccessedAtEpochMs = now - 60_000L,
                ),
                TabSummary(
                    id = "3",
                    url = "https://example.org",
                    title = "Example Domain",
                    createdAtEpochMs = now - 120_000L,
                    lastAccessedAtEpochMs = now - 120_000L,
                ),
            ),
            selectedTabId = "2",
            selectedMode = TabBrowsingMode.NORMAL,
            isGridView = true,
        ),
        TabsUiState.Ready(
            privateTabs = listOf(
                TabSummary(
                    id = "p1",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo — Private Search",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                    isPrivate = true,
                ),
            ),
            selectedTabId = "p1",
            selectedMode = TabBrowsingMode.PRIVATE,
        ),
        TabsUiState.Ready(
            selectedMode = TabBrowsingMode.PRIVATE,
        ),
    )
}

@ThemePreviews
@Composable
private fun TabsSheetScreenPreview(
    @PreviewParameter(TabsUiStatePreviewParameterProvider::class)
    uiState: TabsUiState,
) {
    LoreTheme {
        TabsSheetScreen(
            uiState = uiState,
            onDismiss = {},
            onSelectMode = {},
            onToggleViewMode = {},
            onNewTabClick = {},
            onClearAllTabs = {},
            onOpenSettings = {},
            onTabClick = {},
            onCloseTab = {},
            onToggleArchivedExpanded = {},
            onRestoreArchivedTab = {},
            onCloseArchivedTab = {},
            onClearAllArchivedTabs = {},
        )
    }
}

@DevicePreviews
@Composable
private fun TabsSheetScreenDevicePreview() {
    LoreTheme {
        TabsSheetScreen(
            uiState = TabsUiStatePreviewParameterProvider().values.first(),
            onDismiss = {},
            onSelectMode = {},
            onToggleViewMode = {},
            onNewTabClick = {},
            onClearAllTabs = {},
            onOpenSettings = {},
            onTabClick = {},
            onCloseTab = {},
            onToggleArchivedExpanded = {},
            onRestoreArchivedTab = {},
            onCloseArchivedTab = {},
            onClearAllArchivedTabs = {},
        )
    }
}
