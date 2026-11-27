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
package com.common.lore.core.domain

import com.common.lore.core.data.test.repository.TestBookmarkRepository
import com.common.lore.core.data.test.repository.TestHistoryRepository
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.browser.SuggestionSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

class GetAutocompleteSuggestionsUseCaseTest {

    @Test
    fun `blank query returns empty list`() = runTest {
        val useCase = GetAutocompleteSuggestionsUseCase(
            bookmarkRepository = TestBookmarkRepository(),
            historyRepository = TestHistoryRepository(),
        )

        assertEquals(emptyList(), useCase("   ").first())
    }

    @Test
    fun `bookmarks rank first, multi-day history deduplicates by url, and list caps at limit`() = runTest {
        val bookmarkRepo = TestBookmarkRepository()
        val historyRepo = TestHistoryRepository()

        bookmarkRepo.sendBookmarks(
            listOf(
                BookmarkItem("b1", "https://kotlinlang.org", "Kotlin Docs", 5_000L),
            ),
        )
        historyRepo.sendHistory(
            listOf(
                // Same URL as bookmark -> suppressed as duplicate
                HistoryEntry("h0", "https://kotlinlang.org", "Kotlin Docs", 20_002L, 9_000L),
                // Multi-day duplicate history URL -> kept once with highest timestamp
                HistoryEntry("h1", "https://compose.dev", "Compose Day 1", 20_000L, 2_000L),
                HistoryEntry("h2", "https://compose.dev", "Compose Day 2", 20_001L, 8_000L),
                // Additional history entries to test cap of 8
                *(1..10).map { i ->
                    HistoryEntry(
                        id = "extra-$i",
                        url = "https://kotlin-$i.dev",
                        title = "Kotlin Article $i",
                        visitDayEpochDay = 20_000L,
                        lastVisitedEpochMs = 1_000L + i,
                    )
                }.toTypedArray(),
            ),
        )

        val useCase = GetAutocompleteSuggestionsUseCase(bookmarkRepo, historyRepo)
        val results = useCase("kotlin", limit = 8).first()

        assertEquals(8, results.size)
        assertEquals(SuggestionSource.BOOKMARK, results.first().source)
        assertEquals("https://kotlinlang.org", results.first().url)
        assertEquals(1, results.count { it.url == "https://kotlinlang.org" })
    }

    @Test
    fun `history deduplication keeps latest title across days`() = runTest {
        val bookmarkRepo = TestBookmarkRepository()
        val historyRepo = TestHistoryRepository()
        historyRepo.sendHistory(
            listOf(
                HistoryEntry("h1", "https://example.org", "Old Title", 20_000L, 1_000L),
                HistoryEntry("h2", "https://example.org", "Newer Title", 20_001L, 5_000L),
            ),
        )

        val useCase = GetAutocompleteSuggestionsUseCase(bookmarkRepo, historyRepo)
        val results = useCase("example").first()

        assertEquals(1, results.size)
        assertEquals("Newer Title", results.single().title)
        assertEquals(5_000L, results.single().lastVisitedEpochMs)
    }
}
