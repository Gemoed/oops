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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.repository.BookmarkRepository
import com.common.lore.core.model.browser.BookmarkItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface BookmarksUiState {
    data object Loading : BookmarksUiState
    data class Ready(
        val bookmarks: List<BookmarkItem> = emptyList(),
    ) : BookmarksUiState
}

sealed interface BookmarksEvent {
    data object OpenUrl : BookmarksEvent
}

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val bookmarkRepository: BookmarkRepository,
    private val browserController: BrowserController,
) : ViewModel() {

    private val _events = MutableSharedFlow<BookmarksEvent>(extraBufferCapacity = 16)
    val events: Flow<BookmarksEvent> = _events.asSharedFlow()

    val uiState: StateFlow<BookmarksUiState> = bookmarkRepository.observeBookmarks()
        .map { BookmarksUiState.Ready(bookmarks = it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = BookmarksUiState.Loading,
        )

    fun onOpenBookmark(bookmark: BookmarkItem) {
        browserController.openUrlInActiveOrNewTab(bookmark.url)
        _events.tryEmit(BookmarksEvent.OpenUrl)
    }

    fun onDeleteBookmark(bookmark: BookmarkItem) {
        viewModelScope.launch {
            bookmarkRepository.deleteBookmark(bookmark.id)
        }
    }
}
