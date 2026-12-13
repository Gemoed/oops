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

import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class GetOrganizedDownloadsUseCaseTest {

    private val useCase = GetOrganizedDownloadsUseCase()

    private fun utcCalendar(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(2026, Calendar.DECEMBER, 13, 18, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }

    @Test
    fun `DownloadCategory classifies MIME types and extensions accurately`() {
        assertThat(DownloadCategory.fromRecord("application/pdf", "a.bin")).isEqualTo(DownloadCategory.DOCUMENTS)
        assertThat(DownloadCategory.fromRecord("application/zip", "bundle.zip")).isEqualTo(DownloadCategory.OTHER)
        assertThat(DownloadCategory.fromRecord(null, "photo.webp")).isEqualTo(DownloadCategory.IMAGES)
        assertThat(DownloadCategory.fromRecord("audio/mpeg", "song.mp3")).isEqualTo(DownloadCategory.AUDIO)
        assertThat(DownloadCategory.fromRecord(null, "clip.mkv")).isEqualTo(DownloadCategory.VIDEO)
        assertThat(DownloadCategory.fromRecord("application/vnd.android.package-archive", "app.apk"))
            .isEqualTo(DownloadCategory.OTHER)
    }

    @Test
    fun `use case falls back effectiveFilter to ALL when selected category has no items`() {
        val nowMs = utcCalendar().timeInMillis
        val pdf = DownloadRecord(
            id = "1",
            fileName = "doc.pdf",
            url = "https://example.org/doc.pdf",
            mimeType = "application/pdf",
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = nowMs - 1_000L,
            updatedAtEpochMs = nowMs - 1_000L,
        )

        val result = useCase(
            records = listOf(pdf),
            selectedFilter = DownloadCategory.VIDEO,
            searchQuery = "",
            pendingDeletionIds = emptySet(),
            nowMs = nowMs,
            calendarProvider = ::utcCalendar,
        )

        assertThat(result.effectiveFilter).isEqualTo(DownloadCategory.ALL)
        assertThat(result.visibleIds).containsExactly("1")
        assertThat(result.showFilterChips).isFalse()
    }

    @Test
    fun `use case buckets into Today, Yesterday, and older Date and excludes pending deletions`() {
        val nowMs = utcCalendar().timeInMillis
        val dayMs = 86_400_000L
        val today = DownloadRecord(
            id = "today",
            fileName = "today.pdf",
            url = "https://example.org/today.pdf",
            mimeType = "application/pdf",
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = nowMs - 1_000L,
            updatedAtEpochMs = nowMs - 1_000L,
        )
        val yesterday = DownloadRecord(
            id = "yesterday",
            fileName = "yesterday.png",
            url = "https://example.org/yesterday.png",
            mimeType = "image/png",
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = nowMs - dayMs,
            updatedAtEpochMs = nowMs - dayMs,
        )
        val older = DownloadRecord(
            id = "older",
            fileName = "older.mp3",
            url = "https://example.org/older.mp3",
            mimeType = "audio/mpeg",
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = nowMs - 5L * dayMs,
            updatedAtEpochMs = nowMs - 5L * dayMs,
        )

        val result = useCase(
            records = listOf(older, today, yesterday),
            selectedFilter = DownloadCategory.ALL,
            searchQuery = "",
            pendingDeletionIds = setOf("yesterday"),
            nowMs = nowMs,
            calendarProvider = ::utcCalendar,
        )

        assertThat(result.sections.map { it.bucket }).hasSize(2)
        assertThat(result.sections[0].bucket).isEqualTo(DownloadDateBucket.Today)
        assertThat(result.sections[1].bucket).isInstanceOf(DownloadDateBucket.Date::class.java)
        assertThat(result.visibleIds).containsExactly("today", "older")
        assertThat(result.showFilterChips).isTrue()
    }
}
