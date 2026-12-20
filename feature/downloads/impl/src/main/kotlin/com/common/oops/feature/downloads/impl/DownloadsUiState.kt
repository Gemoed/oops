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

import androidx.compose.runtime.Immutable
import com.common.oops.core.domain.downloads.DownloadCategory
import com.common.oops.core.domain.downloads.DownloadDateBucket
import com.common.oops.core.model.browser.DownloadRecord

typealias DownloadFilterCategory = DownloadCategory

@Immutable
data class DownloadDateSection(
    val key: String,
    val bucket: DownloadDateBucket,
    val records: List<DownloadRecord>,
)

@Immutable
data class DownloadsListChromeFlags(
    val hasActive: Boolean = false,
    val hasPaused: Boolean = false,
    val hasCompleted: Boolean = false,
    val hasLiveTransfers: Boolean = false,
)

@Immutable
sealed interface DownloadsUiState {
    data object Loading : DownloadsUiState

    @Immutable
    data class Content(
        val downloads: List<DownloadRecord>,
        val sections: List<DownloadDateSection> = emptyList(),
        val totalDownloadsCount: Int = downloads.size,
        val selectedFilter: DownloadFilterCategory = DownloadFilterCategory.ALL,
        val availableFilters: List<DownloadFilterCategory> = emptyList(),
        val showFilterChips: Boolean = false,
        val searchQuery: String = "",
        val isSearchActive: Boolean = false,
        val selectedIds: Set<String> = emptySet(),
        val chromeFlags: DownloadsListChromeFlags = DownloadsListChromeFlags(),
    ) : DownloadsUiState {
        val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    }
}

sealed interface DownloadsEvent {
    data class ShowDeleteUndo(val ids: Set<String>, val fileName: String) : DownloadsEvent
}

internal fun DownloadRecord.filterCategory(): DownloadCategory = DownloadCategory.fromRecord(this)

internal fun filterDownloadsByCategory(
    downloads: List<DownloadRecord>,
    category: DownloadFilterCategory,
): List<DownloadRecord> = if (category == DownloadFilterCategory.ALL) {
    downloads
} else {
    downloads.filter { it.filterCategory() == category }
}
