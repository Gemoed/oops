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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.data.downloads.DownloadRepository
import com.common.oops.core.data.repository.ClipboardRepository
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository,
    private val clipboardRepository: ClipboardRepository,
) : ViewModel() {

    private val pendingDeletionIds = MutableStateFlow<Set<String>>(emptySet())
    private val selectedFilter = MutableStateFlow(DownloadFilterCategory.ALL)
    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)
    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _events = MutableSharedFlow<DownloadsEvent>(extraBufferCapacity = 8)
    val events: Flow<DownloadsEvent> = _events.asSharedFlow()

    val uiState: StateFlow<DownloadsUiState> = combine(
        downloadRepository.downloads,
        pendingDeletionIds,
        selectedFilter,
        searchQuery,
        isSearchActive,
        selectedIds,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val downloads = values[0] as List<DownloadRecord>

        @Suppress("UNCHECKED_CAST")
        val pendingIds = values[1] as Set<String>
        val currentFilter = values[2] as DownloadFilterCategory
        val currentQuery = values[3] as String
        val searchActive = values[4] as Boolean

        @Suppress("UNCHECKED_CAST")
        val currentSelectedIds = values[5] as Set<String>

        val visible = if (pendingIds.isEmpty()) {
            downloads
        } else {
            downloads.filterNot { it.id in pendingIds }
        }
        val presentCategories = visible.mapTo(HashSet()) { it.filterCategory() }
        val availableFilters = if (presentCategories.isEmpty()) {
            emptyList()
        } else {
            listOf(DownloadFilterCategory.ALL) +
                DownloadFilterCategory.entries.filter {
                    it != DownloadFilterCategory.ALL && it in presentCategories
                }
        }
        val effectiveFilter = if (
            currentFilter == DownloadFilterCategory.ALL ||
            currentFilter in presentCategories
        ) {
            currentFilter
        } else {
            DownloadFilterCategory.ALL
        }
        val categoryFiltered = filterDownloadsByCategory(visible, effectiveFilter)
        val queryFiltered = if (searchActive && currentQuery.isNotBlank()) {
            filterDownloadsByQuery(categoryFiltered, currentQuery)
        } else {
            categoryFiltered
        }
        val sorted = sortDownloads(queryFiltered)
        val sections = groupDownloadsByCompletionDate(queryFiltered)
        val visibleIds = queryFiltered.mapTo(HashSet(queryFiltered.size)) { it.id }
        val activeSelectedIds = currentSelectedIds.intersect(visibleIds)
        val hasCompleted = visible.any { it.status == DownloadStatus.COMPLETED }
        val hasInProgress = visible.any { it.status != DownloadStatus.COMPLETED }
        val showFilterChips =
            presentCategories.size > 1 || (hasCompleted && hasInProgress)

        DownloadsUiState.Content(
            downloads = sorted,
            sections = sections,
            totalDownloadsCount = visible.size,
            selectedFilter = effectiveFilter,
            availableFilters = availableFilters,
            showFilterChips = showFilterChips,
            searchQuery = currentQuery,
            isSearchActive = searchActive,
            selectedIds = activeSelectedIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DownloadsUiState.Loading,
    )

    fun onPause(downloadId: String) {
        viewModelScope.launch { downloadRepository.pauseDownload(downloadId) }
    }

    fun onResume(downloadId: String) {
        viewModelScope.launch { downloadRepository.resumeDownload(downloadId) }
    }

    fun onCancel(downloadId: String) {
        viewModelScope.launch { downloadRepository.cancelDownload(downloadId) }
    }

    fun onRetry(downloadId: String) {
        viewModelScope.launch { downloadRepository.retryDownload(downloadId) }
    }

    fun onDelete(downloadId: String, deleteFile: Boolean = true) {
        selectedIds.update { it - downloadId }
        viewModelScope.launch { downloadRepository.removeDownload(downloadId, deleteFile) }
    }

    fun onDeleteDownloads(ids: Set<String>, deleteFile: Boolean) {
        if (ids.isEmpty()) return
        selectedIds.update { it - ids }
        viewModelScope.launch {
            for (id in ids) {
                downloadRepository.removeDownload(id, deleteFile)
            }
        }
    }

    fun onRenameDownload(downloadId: String, newFileName: String) {
        viewModelScope.launch {
            downloadRepository.renameDownload(downloadId, newFileName)
        }
    }

    fun onFilterSelected(category: DownloadFilterCategory) {
        selectedFilter.value = category
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onSearchActiveChange(active: Boolean) {
        isSearchActive.value = active
        if (!active) {
            searchQuery.value = ""
        }
    }

    fun onStartSelection(downloadId: String) {
        selectedIds.update { it + downloadId }
    }

    fun onToggleSelection(downloadId: String) {
        selectedIds.update { current ->
            if (downloadId in current) current - downloadId else current + downloadId
        }
    }

    fun onSelectAll() {
        val currentDownloads = (uiState.value as? DownloadsUiState.Content)?.downloads ?: return
        selectedIds.value = currentDownloads.mapTo(LinkedHashSet()) { it.id }
    }

    fun onClearSelection() {
        selectedIds.value = emptySet()
    }

    fun onPauseAllActive() {
        val currentDownloads = (uiState.value as? DownloadsUiState.Content)?.downloads ?: return
        val activeIds = currentDownloads
            .filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
            .map { it.id }
        if (activeIds.isEmpty()) return
        viewModelScope.launch {
            for (id in activeIds) {
                downloadRepository.pauseDownload(id)
            }
        }
    }

    fun onResumeAllPaused() {
        val currentDownloads = (uiState.value as? DownloadsUiState.Content)?.downloads ?: return
        val pausedIds = currentDownloads
            .filter { it.status == DownloadStatus.PAUSED }
            .map { it.id }
        if (pausedIds.isEmpty()) return
        viewModelScope.launch {
            for (id in pausedIds) {
                downloadRepository.resumeDownload(id)
            }
        }
    }

    fun onClearCompleted() {
        viewModelScope.launch { downloadRepository.clearCompleted() }
    }

    fun onDeleteAll() {
        val currentDownloads = (uiState.value as? DownloadsUiState.Content)?.downloads ?: return
        val ids = currentDownloads.map { it.id }.toSet()
        if (ids.isEmpty()) return
        selectedIds.value = emptySet()
        pendingDeletionIds.update { it + ids }
        _events.tryEmit(DownloadsEvent.ShowDeleteAllUndo(ids))
    }

    fun onUndoDeleteAll(ids: Set<String>) {
        pendingDeletionIds.update { it - ids }
    }

    fun onCommitDeleteAll(ids: Set<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            withContext(NonCancellable) {
                commitIds(ids)
            }
        }
    }

    fun onCopyLink(url: String) {
        viewModelScope.launch { clipboardRepository.copyText("Download URL", url) }
    }

    fun onCopyLinks(urls: List<String>) {
        val joined = urls.filter { it.isNotBlank() }.joinToString(separator = "\n")
        if (joined.isEmpty()) return
        viewModelScope.launch { clipboardRepository.copyText("Download URLs", joined) }
    }

    override fun onCleared() {
        val remaining = pendingDeletionIds.value
        if (remaining.isNotEmpty()) {
            pendingDeletionIds.value = emptySet()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                for (id in remaining) {
                    downloadRepository.removeDownload(id, deleteFile = true)
                }
            }
        }
        super.onCleared()
    }

    private suspend fun commitIds(ids: Set<String>) {
        val toDelete = pendingDeletionIds.value.intersect(ids)
        if (toDelete.isEmpty()) return
        pendingDeletionIds.update { it - toDelete }
        for (id in toDelete) {
            downloadRepository.removeDownload(id, deleteFile = true)
        }
    }
}

internal fun sortDownloads(
    downloads: List<DownloadRecord>,
): List<DownloadRecord> = downloads.sortedByDescending { effectiveDownloadTimestampMs(it) }

internal fun filterDownloadsByQuery(
    downloads: List<DownloadRecord>,
    query: String,
): List<DownloadRecord> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return downloads
    return downloads.filter { record ->
        record.fileName.contains(trimmed, ignoreCase = true) ||
            OopsUrlUtils.extractDisplayHost(record.url).contains(trimmed, ignoreCase = true)
    }
}
