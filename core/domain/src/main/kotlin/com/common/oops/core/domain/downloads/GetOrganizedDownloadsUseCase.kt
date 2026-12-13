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
package com.common.oops.core.domain.downloads

import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import java.util.Calendar
import javax.inject.Inject

/**
 * A chronological group of downloads under a single [DownloadDateBucket].
 */
data class DownloadDateGroup(
    val bucket: DownloadDateBucket,
    val records: List<DownloadRecord>,
)

/**
 * Result of filtering, sorting, and date-bucketing download records.
 */
data class OrganizedDownloadsResult(
    val sections: List<DownloadDateGroup>,
    val availableFilters: List<DownloadCategory>,
    val effectiveFilter: DownloadCategory,
    val showFilterChips: Boolean,
    val visibleIds: Set<String>,
    val hasAnyDownloads: Boolean,
    val hasActiveDownloads: Boolean,
    val hasPausedDownloads: Boolean,
    val hasCompletedDownloads: Boolean,
)

/**
 * Pure domain use case that filters downloads by pending deletions, [DownloadCategory], and
 * search query, sorts newest-first, and groups into [DownloadDateBucket] sections.
 */
class GetOrganizedDownloadsUseCase @Inject constructor() {
    operator fun invoke(
        records: List<DownloadRecord>,
        selectedFilter: DownloadCategory,
        searchQuery: String,
        pendingDeletionIds: Set<String>,
        nowMs: Long = System.currentTimeMillis(),
        calendarProvider: () -> Calendar = { Calendar.getInstance() },
    ): OrganizedDownloadsResult {
        val visible = if (pendingDeletionIds.isEmpty()) {
            records
        } else {
            records.filterNot { it.id in pendingDeletionIds }
        }

        val presentCategories = visible.mapTo(HashSet()) { DownloadCategory.fromRecord(it) }
        val availableFilters = if (presentCategories.isEmpty()) {
            emptyList()
        } else {
            listOf(DownloadCategory.ALL) +
                DownloadCategory.entries.filter {
                    it != DownloadCategory.ALL && it in presentCategories
                }
        }

        val effectiveFilter = if (
            selectedFilter == DownloadCategory.ALL ||
            selectedFilter in presentCategories
        ) {
            selectedFilter
        } else {
            DownloadCategory.ALL
        }

        val categoryFiltered = if (effectiveFilter == DownloadCategory.ALL) {
            visible
        } else {
            visible.filter { DownloadCategory.fromRecord(it) == effectiveFilter }
        }

        val trimmedQuery = searchQuery.trim()
        val queryFiltered = if (trimmedQuery.isEmpty()) {
            categoryFiltered
        } else {
            categoryFiltered.filter { record ->
                record.fileName.contains(trimmedQuery, ignoreCase = true) ||
                    OopsUrlUtils.extractDisplayHost(record.url).contains(trimmedQuery, ignoreCase = true)
            }
        }

        val classifier = DownloadDateBucket.Classifier(nowMs = nowMs, calendarProvider = calendarProvider)
        val grouped = queryFiltered.groupBy { record ->
            classifier.dayStartFor(effectiveDownloadTimestampMs(record))
        }
        val sections = grouped.entries
            .sortedByDescending { it.key }
            .map { (dayStartMs, items) ->
                DownloadDateGroup(
                    bucket = classifier.bucketForDayStart(dayStartMs),
                    records = items.sortedByDescending { effectiveDownloadTimestampMs(it) },
                )
            }

        val visibleIds = queryFiltered.mapTo(HashSet(queryFiltered.size)) { it.id }
        val hasActiveDownloads = visible.any {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
        }
        val hasPausedDownloads = visible.any { it.status == DownloadStatus.PAUSED }
        val hasCompletedDownloads = visible.any { it.status == DownloadStatus.COMPLETED }
        val hasInProgress = visible.any { it.status != DownloadStatus.COMPLETED }
        val showFilterChips = presentCategories.size > 1 || (hasCompletedDownloads && hasInProgress)

        return OrganizedDownloadsResult(
            sections = sections,
            availableFilters = availableFilters,
            effectiveFilter = effectiveFilter,
            showFilterChips = showFilterChips,
            visibleIds = visibleIds,
            hasAnyDownloads = visible.isNotEmpty(),
            hasActiveDownloads = hasActiveDownloads,
            hasPausedDownloads = hasPausedDownloads,
            hasCompletedDownloads = hasCompletedDownloads,
        )
    }

    companion object {
        fun effectiveDownloadTimestampMs(record: DownloadRecord): Long = when {
            record.status == DownloadStatus.COMPLETED && record.updatedAtEpochMs > 0L -> record.updatedAtEpochMs
            record.createdAtEpochMs > 0L -> record.createdAtEpochMs
            else -> record.updatedAtEpochMs
        }
    }
}
