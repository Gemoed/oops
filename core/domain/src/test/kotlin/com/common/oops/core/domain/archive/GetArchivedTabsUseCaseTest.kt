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
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.model.data.AutoArchiveDuration
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class GetArchivedTabsUseCaseTest {

    private val useCase = GetArchivedTabsUseCase(GetPartitionedTabsUseCase())

    private fun utcCalendar(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(2026, Calendar.DECEMBER, 13, 18, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }

    @Test
    fun `classifier assigns all five Firefox HistoryItemTimeGroup boundaries accurately`() {
        val cal = utcCalendar()
        val nowMs = cal.timeInMillis
        val classifier = ArchiveTimeBucket.Classifier(nowMs = nowMs, calendarProvider = ::utcCalendar)
        val dayMs = 86_400_000L

        assertThat(classifier.groupFor(nowMs - 3_600_000L)).isEqualTo(ArchiveTimeBucket.TODAY)
        assertThat(classifier.groupFor(nowMs - dayMs)).isEqualTo(ArchiveTimeBucket.YESTERDAY)
        assertThat(classifier.groupFor(nowMs - 4L * dayMs)).isEqualTo(ArchiveTimeBucket.THIS_WEEK)
        assertThat(classifier.groupFor(nowMs - 15L * dayMs)).isEqualTo(ArchiveTimeBucket.THIS_MONTH)
        assertThat(classifier.groupFor(nowMs - 40L * dayMs)).isEqualTo(ArchiveTimeBucket.OLDER)
    }

    @Test
    fun `use case excludes active and private tabs, filters by query, and sorts newest first`() {
        val nowMs = utcCalendar().timeInMillis
        val dayMs = 86_400_000L
        val snapshot = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "active",
                    url = "https://kotlinlang.org",
                    title = "Kotlin",
                    createdAtEpochMs = nowMs - 1_000L,
                    lastAccessedAtEpochMs = nowMs - 1_000L,
                ),
                TabSummary(
                    id = "private",
                    url = "https://kotlinlang.org/private",
                    title = "Kotlin Private",
                    isPrivate = true,
                    createdAtEpochMs = nowMs - 5L * dayMs,
                    lastAccessedAtEpochMs = nowMs - 5L * dayMs,
                ),
                TabSummary(
                    id = "kotlin-older",
                    url = "https://kotlinlang.org/docs",
                    title = "Kotlin Docs",
                    createdAtEpochMs = nowMs - 10L * dayMs,
                    lastAccessedAtEpochMs = nowMs - 10L * dayMs,
                ),
                TabSummary(
                    id = "kotlin-newer",
                    url = "https://kotlinlang.org/news",
                    title = "Kotlin News",
                    createdAtEpochMs = nowMs - 2L * dayMs,
                    lastAccessedAtEpochMs = nowMs - 2L * dayMs,
                ),
                TabSummary(
                    id = "rust",
                    url = "https://rust-lang.org",
                    title = "Rust",
                    createdAtEpochMs = nowMs - 3L * dayMs,
                    lastAccessedAtEpochMs = nowMs - 3L * dayMs,
                ),
            ),
            selectedTabId = "active",
        )

        val result = useCase(
            snapshot = snapshot,
            autoArchiveDuration = AutoArchiveDuration.HOURS_24,
            searchQuery = "kotlin",
            nowMs = nowMs,
            calendarProvider = ::utcCalendar,
        )

        assertThat(result.totalArchivedCount).isEqualTo(3)
        assertThat(result.allArchivedTabIds).containsExactly("kotlin-older", "kotlin-newer", "rust")
        assertThat(result.sections.flatMap { it.tabs.map { tab -> tab.id } })
            .containsExactly("kotlin-newer", "kotlin-older")
            .inOrder()
    }
}
