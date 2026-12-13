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
package com.common.oops.core.domain.archive

import com.common.oops.core.domain.GetPartitionedTabsUseCase
import com.common.oops.core.domain.TabLifecyclePolicy
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.model.data.AutoArchiveDuration
import java.util.Calendar
import javax.inject.Inject

/**
 * A chronological group of archived tabs under a single [ArchiveTimeBucket].
 */
data class ArchivedTabSection(
    val bucket: ArchiveTimeBucket,
    val tabs: List<TabSummary>,
)

/**
 * Result of partitioning, filtering, sorting, and grouping archived tabs.
 */
data class OrganizedArchiveResult(
    val sections: List<ArchivedTabSection>,
    val totalArchivedCount: Int,
    val allArchivedTabIds: Set<String>,
)

/**
 * Pure domain use case that partitions [BrowserTabsSnapshot], filters archived tabs by query,
 * sorts descending by last active time, and groups them into [ArchiveTimeBucket] sections.
 */
class GetArchivedTabsUseCase @Inject constructor(
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
) {
    operator fun invoke(
        snapshot: BrowserTabsSnapshot,
        autoArchiveDuration: AutoArchiveDuration = AutoArchiveDuration.HOURS_24,
        searchQuery: String = "",
        nowMs: Long = System.currentTimeMillis(),
        calendarProvider: () -> Calendar = { Calendar.getInstance() },
    ): OrganizedArchiveResult {
        val archived = getPartitionedTabs(
            snapshot = snapshot,
            autoArchiveDuration = autoArchiveDuration,
            nowEpochMs = nowMs,
        ).archivedTabs
            .sortedByDescending { tab ->
                TabLifecyclePolicy.lastActiveTime(tab.createdAtEpochMs, tab.lastAccessedAtEpochMs)
            }

        val allIds = archived.mapTo(HashSet(archived.size)) { it.id }
        val trimmedQuery = searchQuery.trim()
        val filtered = if (trimmedQuery.isEmpty()) {
            archived
        } else {
            archived.filter { tab ->
                tab.title.contains(trimmedQuery, ignoreCase = true) ||
                    tab.url.contains(trimmedQuery, ignoreCase = true)
            }
        }

        val classifier = ArchiveTimeBucket.Classifier(nowMs = nowMs, calendarProvider = calendarProvider)
        val grouped = filtered.groupBy { tab ->
            classifier.groupFor(
                TabLifecyclePolicy.lastActiveTime(tab.createdAtEpochMs, tab.lastAccessedAtEpochMs),
            )
        }
        val sections = ArchiveTimeBucket.entries.mapNotNull { bucket ->
            val items = grouped[bucket]
            if (items.isNullOrEmpty()) null else ArchivedTabSection(bucket = bucket, tabs = items)
        }

        return OrganizedArchiveResult(
            sections = sections,
            totalArchivedCount = archived.size,
            allArchivedTabIds = allIds,
        )
    }
}
