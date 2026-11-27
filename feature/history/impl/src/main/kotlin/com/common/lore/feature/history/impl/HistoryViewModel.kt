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
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.model.browser.HistoryEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HistoryUiState {
    data object Loading : HistoryUiState
    data class Ready(
        val query: String = "",
        val entries: List<HistoryEntry> = emptyList(),
    ) : HistoryUiState
}

sealed interface HistoryEvent {
    data object OpenUrl : HistoryEvent
    data object ShowDeletedUndo : HistoryEvent
    data object ShowCleared : HistoryEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val historyRepository: HistoryRepository,
    private val browserController: BrowserController,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val _events = MutableSharedFlow<HistoryEvent>(extraBufferCapacity = 16)
    val events: Flow<HistoryEvent> = _events.asSharedFlow()

    private var lastDeletedEntry: HistoryEntry? = null

    val uiState: StateFlow<HistoryUiState> = searchQuery
        .flatMapLatest { query ->
            historyRepository.observeHistory(query).map { entries ->
                HistoryUiState.Ready(query = query, entries = entries)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState.Loading,
        )

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun onClearSearch() {
        searchQuery.value = ""
    }

    fun onOpenEntry(entry: HistoryEntry) {
        browserController.openUrlInActiveOrNewTab(entry.url)
        _events.tryEmit(HistoryEvent.OpenUrl)
    }

    fun onDeleteEntry(entry: HistoryEntry) {
        lastDeletedEntry = entry
        viewModelScope.launch {
            historyRepository.deleteEntry(entry.id)
            _events.tryEmit(HistoryEvent.ShowDeletedUndo)
        }
    }

    fun onUndoDelete() {
        val entry = lastDeletedEntry ?: return
        lastDeletedEntry = null
        viewModelScope.launch {
            historyRepository.restoreEntry(entry)
        }
    }

    fun onClearAll() {
        lastDeletedEntry = null
        viewModelScope.launch {
            historyRepository.clearAll()
            _events.tryEmit(HistoryEvent.ShowCleared)
        }
    }
}
