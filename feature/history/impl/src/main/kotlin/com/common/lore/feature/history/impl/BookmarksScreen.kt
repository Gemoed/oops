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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.ui.DevicePreviews
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.history.impl.components.BookmarkListItem

@Composable
internal fun BookmarksRoute(
    onNavigateBack: () -> Unit,
    onOpenUrl: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BookmarksViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                BookmarksEvent.OpenUrl -> onOpenUrl()
            }
        }
    }

    BookmarksScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onOpenBookmark = viewModel::onOpenBookmark,
        onDeleteBookmark = viewModel::onDeleteBookmark,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookmarksScreen(
    uiState: BookmarksUiState,
    onNavigateBack: () -> Unit,
    onOpenBookmark: (BookmarkItem) -> Unit,
    onDeleteBookmark: (BookmarkItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(R.string.feature_history_impl_bookmarks_title))
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painter = painterResource(LoreIcons.Plus),
                            contentDescription = stringResource(R.string.feature_history_impl_navigate_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
    ) { padding ->
        when (uiState) {
            BookmarksUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is BookmarksUiState.Ready -> {
                if (uiState.bookmarks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.feature_history_impl_empty_bookmarks),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = uiState.bookmarks,
                            key = { it.id },
                            contentType = { "bookmark_item" },
                        ) { bookmark ->
                            BookmarkListItem(
                                bookmark = bookmark,
                                onClick = { onOpenBookmark(bookmark) },
                                onDelete = { onDeleteBookmark(bookmark) },
                            )
                        }
                    }
                }
            }
        }
    }
}

internal class BookmarksUiStatePreviewParameterProvider : PreviewParameterProvider<BookmarksUiState> {
    override val values: Sequence<BookmarksUiState> = sequenceOf(
        BookmarksUiState.Ready(bookmarks = LorePreviewParameterData.sampleBookmarks),
        BookmarksUiState.Ready(bookmarks = emptyList()),
    )
}

@ThemePreviews
@Composable
private fun BookmarksScreenPreview(
    @PreviewParameter(BookmarksUiStatePreviewParameterProvider::class)
    uiState: BookmarksUiState,
) {
    LoreTheme {
        LoreBackground {
            BookmarksScreen(
                uiState = uiState,
                onNavigateBack = {},
                onOpenBookmark = {},
                onDeleteBookmark = {},
            )
        }
    }
}

@DevicePreviews
@Composable
private fun BookmarksScreenDevicePreview() {
    LoreTheme {
        LoreBackground {
            BookmarksScreen(
                uiState = BookmarksUiStatePreviewParameterProvider().values.first(),
                onNavigateBack = {},
                onOpenBookmark = {},
                onDeleteBookmark = {},
            )
        }
    }
}
