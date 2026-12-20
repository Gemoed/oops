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

import com.common.oops.core.domain.downloads.DownloadCategory
import com.common.oops.core.domain.downloads.DownloadDateBucket
import com.common.oops.core.domain.downloads.GetOrganizedDownloadsUseCase
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus

internal fun buildDownloadsUiState(
    downloads: List<DownloadRecord>,
    pendingIds: Set<String>,
    currentFilter: DownloadCategory,
    currentQuery: String,
    searchActive: Boolean,
    currentSelectedIds: Set<String>,
    getOrganizedDownloads: GetOrganizedDownloadsUseCase,
): DownloadsUiState.Content {
    val organized = getOrganizedDownloads(
        records = downloads,
        selectedFilter = currentFilter,
        searchQuery = if (searchActive) currentQuery else "",
        pendingDeletionIds = pendingIds,
    )
    val sections = organized.sections.map { group ->
        val key = when (val bucket = group.bucket) {
            DownloadDateBucket.Today -> "today"
            DownloadDateBucket.Yesterday -> "yesterday"
            is DownloadDateBucket.Date -> "date-${bucket.dayStartEpochMs}"
        }
        DownloadDateSection(
            key = key,
            bucket = group.bucket,
            records = group.records,
        )
    }
    var orderedRecordCount = 0
    for (section in sections) orderedRecordCount += section.records.size
    val orderedRecords = ArrayList<DownloadRecord>(orderedRecordCount)
    for (section in sections) orderedRecords.addAll(section.records)
    val activeSelectedIds = if (currentSelectedIds.isEmpty()) {
        emptySet()
    } else {
        currentSelectedIds.intersect(organized.visibleIds)
    }
    var hasActive = false
    var hasPaused = false
    var hasCompleted = false
    for (record in orderedRecords) {
        when (record.status) {
            DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> hasActive = true
            DownloadStatus.PAUSED -> hasPaused = true
            DownloadStatus.COMPLETED -> hasCompleted = true
            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> Unit
        }
        if (hasActive && hasPaused && hasCompleted) break
    }
    val chromeFlags = DownloadsListChromeFlags(
        hasActive = hasActive,
        hasPaused = hasPaused,
        hasCompleted = hasCompleted,
        hasLiveTransfers = hasActive,
    )

    return DownloadsUiState.Content(
        downloads = orderedRecords,
        sections = sections,
        totalDownloadsCount = if (organized.hasAnyDownloads) {
            downloads.size - pendingIds.size.coerceAtMost(downloads.size)
        } else {
            0
        },
        selectedFilter = organized.effectiveFilter,
        availableFilters = organized.availableFilters,
        showFilterChips = organized.showFilterChips,
        searchQuery = currentQuery,
        isSearchActive = searchActive,
        selectedIds = activeSelectedIds,
        chromeFlags = chromeFlags,
    )
}
