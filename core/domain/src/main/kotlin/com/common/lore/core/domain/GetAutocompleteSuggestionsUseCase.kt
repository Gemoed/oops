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

import com.common.lore.core.data.repository.BookmarkRepository
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.model.browser.SearchSuggestion
import com.common.lore.core.model.browser.SuggestionSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/**
 * Produces fast, locally ranked autocomplete suggestions from saved bookmarks and browsing history,
 * preferring bookmark matches and deduplicating multi-day history entries by URL.
 */
class GetAutocompleteSuggestionsUseCase @Inject constructor(
    private val bookmarkRepository: BookmarkRepository,
    private val historyRepository: HistoryRepository,
) {
    operator fun invoke(
        query: String,
        limit: Int = DEFAULT_LIMIT,
    ): Flow<List<SearchSuggestion>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || limit <= 0) {
            return flowOf(emptyList())
        }
        val lowered = trimmed.lowercase()
        return combine(
            bookmarkRepository.observeBookmarks(),
            historyRepository.observeHistory(trimmed),
        ) { bookmarks, historyEntries ->
            val seenUrls = HashSet<String>()
            val results = ArrayList<SearchSuggestion>(limit)

            for (bookmark in bookmarks) {
                if (results.size >= limit) break
                val matches = bookmark.title.lowercase().contains(lowered) ||
                    bookmark.url.lowercase().contains(lowered)
                if (matches && seenUrls.add(bookmark.url)) {
                    results += SearchSuggestion(
                        url = bookmark.url,
                        title = bookmark.title.ifBlank { bookmark.url },
                        source = SuggestionSource.BOOKMARK,
                    )
                }
            }

            if (results.size < limit) {
                val dedupedHistory = historyEntries
                    .asSequence()
                    .sortedByDescending { it.lastVisitedEpochMs }
                    .filter { seenUrls.add(it.url) }
                    .take(limit - results.size)
                for (entry in dedupedHistory) {
                    results += SearchSuggestion(
                        url = entry.url,
                        title = entry.title.ifBlank { entry.url },
                        source = SuggestionSource.HISTORY,
                        lastVisitedEpochMs = entry.lastVisitedEpochMs,
                    )
                }
            }

            results
        }
    }

    companion object {
        const val DEFAULT_LIMIT = 8
    }
}
