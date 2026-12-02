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
package com.common.lore.feature.downloads.impl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.data.downloads.DownloadRepository
import com.common.lore.core.data.repository.ClipboardRepository
import com.common.lore.core.model.browser.DownloadRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DownloadsUiState {
    data object Loading : DownloadsUiState
    data class Content(val downloads: List<DownloadRecord>) : DownloadsUiState
}

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository,
    private val clipboardRepository: ClipboardRepository,
) : ViewModel() {

    val uiState: StateFlow<DownloadsUiState> = downloadRepository.downloads
        .map { DownloadsUiState.Content(it) }
        .stateIn(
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
        viewModelScope.launch { downloadRepository.removeDownload(downloadId, deleteFile) }
    }

    fun onClearCompleted() {
        viewModelScope.launch { downloadRepository.clearCompleted() }
    }

    fun onCopyLink(url: String) {
        viewModelScope.launch { clipboardRepository.copyText("Download URL", url) }
    }
}
