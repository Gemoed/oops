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
package com.common.oops.feature.tabs.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.TabSummary

private val ArchivedSegmentedContentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)

@Composable
internal fun ArchivedTabsRoute(
    onNavigateBack: () -> Unit,
    onTabRestored: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ArchivedTabsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ArchivedTabsEvent.OpenRestoredTab -> onTabRestored()
            }
        }
    }

    ArchivedTabsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onRestoreArchivedTab = viewModel::onRestoreArchivedTab,
        onDeleteArchivedTab = viewModel::onDeleteArchivedTab,
        onClearArchive = viewModel::onClearArchive,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ArchivedTabsScreen(
    uiState: ArchivedTabsUiState,
    onNavigateBack: () -> Unit,
    onRestoreArchivedTab: (String) -> Unit,
    onDeleteArchivedTab: (String) -> Unit,
    onClearArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val expandedFab by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val hasArchivedTabs = uiState is ArchivedTabsUiState.Success && uiState.archivedTabs.isNotEmpty()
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
                        text = stringResource(R.string.feature_tabs_impl_archived_tabs),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = {
                    Text(
                        text = stringResource(R.string.feature_tabs_impl_archived_tabs_subtitle),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 8.dp, end = 4.dp)) {
                        FilledTonalIconButton(onClick = onNavigateBack) {
                            Icon(
                                painter = painterResource(OopsIcons.ChevronLeft),
                                contentDescription = stringResource(R.string.feature_tabs_impl_archived_tabs_back),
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
            if (hasArchivedTabs) {
                ExtendedFloatingActionButton(
                    onClick = { showClearConfirmDialog = true },
                    modifier = Modifier.navigationBarsPadding(),
                    expanded = expandedFab,
                    icon = {
                        Icon(
                            painter = painterResource(OopsIcons.TrashPermanently),
                            contentDescription = stringResource(R.string.feature_tabs_impl_archived_tabs_clear_all),
                        )
                    },
                    text = {
                        Text(text = stringResource(R.string.feature_tabs_impl_archived_tabs_clear_all))
                    },
                )
            }
        },
    ) { padding ->
        when (uiState) {
            ArchivedTabsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is ArchivedTabsUiState.Success -> {
                if (uiState.archivedTabs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.feature_tabs_impl_archived_tabs_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val itemColors = ListItemDefaults.segmentedColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 12.dp,
                            end = 16.dp,
                            bottom = navBarBottom + 88.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    ) {
                        itemsIndexed(
                            items = uiState.archivedTabs,
                            key = { _, tab -> tab.id },
                            contentType = { _, _ -> "archived_tab" },
                        ) { index, tab ->
                            val domain = remember(tab.url) { OopsUrlUtils.extractDisplayHost(tab.url) }
                            val title = tab.title.ifBlank {
                                domain.ifBlank {
                                    stringResource(R.string.feature_tabs_impl_archived_tabs_untitled)
                                }
                            }
                            SegmentedListItem(
                                onClick = { onRestoreArchivedTab(tab.id) },
                                shapes = ListItemDefaults.segmentedShapes(
                                    index = index,
                                    count = uiState.archivedTabs.size,
                                ),
                                colors = itemColors,
                                contentPadding = ArchivedSegmentedContentPadding,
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
                                            painter = painterResource(OopsIcons.TrashCan),
                                            contentDescription = stringResource(
                                                R.string.feature_tabs_impl_archived_tabs_delete,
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
                Text(text = stringResource(R.string.feature_tabs_impl_archived_tabs_clear_dialog_title))
            },
            text = {
                Text(text = stringResource(R.string.feature_tabs_impl_archived_tabs_clear_dialog_body))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearArchive()
                    },
                ) {
                    Text(text = stringResource(R.string.feature_tabs_impl_archived_tabs_clear_action))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearConfirmDialog = false }) {
                    Text(text = stringResource(R.string.feature_tabs_impl_archived_tabs_cancel_action))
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
            var isLoaded by remember(faviconUrl) { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxSize()) {
                if (!isLoaded) {
                    ArchivedTabFallbackIcon()
                }
                AsyncImage(
                    model = faviconUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    onSuccess = { isLoaded = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                )
            }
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
            painter = painterResource(OopsIcons.Window),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
    }
}

@ThemePreviews
@Composable
private fun ArchivedTabsScreenPreview() {
    OopsTheme {
        OopsBackground {
            ArchivedTabsScreen(
                uiState = ArchivedTabsUiState.Success(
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
                onRestoreArchivedTab = {},
                onDeleteArchivedTab = {},
                onClearArchive = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun ArchivedTabsScreenEmptyPreview() {
    OopsTheme {
        OopsBackground {
            ArchivedTabsScreen(
                uiState = ArchivedTabsUiState.Success(archivedTabs = emptyList()),
                onNavigateBack = {},
                onRestoreArchivedTab = {},
                onDeleteArchivedTab = {},
                onClearArchive = {},
            )
        }
    }
}
