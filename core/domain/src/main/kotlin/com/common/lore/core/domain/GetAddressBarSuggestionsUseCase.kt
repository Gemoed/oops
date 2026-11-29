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
import com.common.lore.core.data.repository.ClipboardRepository
import com.common.lore.core.data.repository.DomainAutocompleteRepository
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.data.repository.RecentSearchRepository
import com.common.lore.core.data.repository.SearchSuggestionsRepository
import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.browser.UrlAutocompleteResult
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.UserData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.supervisorScope
import javax.inject.Inject

/**
 * Aggregated address-bar suggestion state combining recent searches, history, bookmarks,
 * clipboard link, inline URL autocompletion, and remote search engine suggestions.
 */
data class AddressBarSuggestionsResult(
    val recentSearches: List<AddressBarSuggestion.RecentSearch> = emptyList(),
    val historyMatches: List<AddressBarSuggestion.HistoryMatch> = emptyList(),
    val bookmarkMatches: List<BookmarkItem> = emptyList(),
    val clipboardLink: AddressBarSuggestion.ClipboardLink? = null,
    val searchSuggestions: List<AddressBarSuggestion.SearchSuggestion> = emptyList(),
    val urlAutocomplete: UrlAutocompleteResult? = null,
)

/**
 * Combines local recent searches, browsing history, bookmarks, clipboard URL, domain autocomplete,
 * and debounced remote search suggestions according to the user's Search settings.
 *
 * Search suggestions remain enabled in private tabs when [UserData.showSearchSuggestions] is true.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GetAddressBarSuggestionsUseCase private constructor(
    private val recentSearchRepository: RecentSearchRepository,
    private val historyRepository: HistoryRepository,
    private val bookmarkRepository: BookmarkRepository?,
    private val clipboardRepository: ClipboardRepository?,
    private val domainAutocompleteRepository: DomainAutocompleteRepository,
    private val remoteFetcher: RemoteSuggestionFetcher,
) {
    private fun interface RemoteSuggestionFetcher {
        suspend fun fetch(query: String, engineId: SearchEngineId): List<String>
    }

    @Inject
    constructor(
        recentSearchRepository: RecentSearchRepository,
        historyRepository: HistoryRepository,
        bookmarkRepository: BookmarkRepository,
        clipboardRepository: ClipboardRepository,
        domainAutocompleteRepository: DomainAutocompleteRepository,
        searchSuggestionsRepository: SearchSuggestionsRepository,
    ) : this(
        recentSearchRepository = recentSearchRepository,
        historyRepository = historyRepository,
        bookmarkRepository = bookmarkRepository,
        clipboardRepository = clipboardRepository,
        domainAutocompleteRepository = domainAutocompleteRepository,
        remoteFetcher = RemoteSuggestionFetcher { query, engineId ->
            searchSuggestionsRepository.fetchSuggestions(
                query = query,
                searchEngineId = engineId,
            )
        },
    )

    constructor(
        recentSearchRepository: RecentSearchRepository,
        historyRepository: HistoryRepository,
        domainAutocompleteRepository: DomainAutocompleteRepository,
        bookmarkRepository: BookmarkRepository? = null,
        clipboardRepository: ClipboardRepository? = null,
        fetchRemoteSuggestions: suspend (String, SearchEngineId) -> List<String> = { _, _ -> emptyList() },
    ) : this(
        recentSearchRepository = recentSearchRepository,
        historyRepository = historyRepository,
        bookmarkRepository = bookmarkRepository,
        clipboardRepository = clipboardRepository,
        domainAutocompleteRepository = domainAutocompleteRepository,
        remoteFetcher = RemoteSuggestionFetcher { query, engineId ->
            fetchRemoteSuggestions(query, engineId)
        },
    )

    operator fun invoke(
        query: String,
        isPrivate: Boolean,
        userData: UserData,
        previousQuery: String = "",
        initialSearchSuggestions: List<AddressBarSuggestion.SearchSuggestion> = emptyList(),
    ): Flow<AddressBarSuggestionsResult> {
        val trimmed = query.trim()

        val recentFlow = if (userData.showRecentSearches) {
            recentSearchRepository.observeRecentSearches()
        } else {
            flowOf(emptyList())
        }

        val historyFlow = if (userData.searchBrowsingHistory && !(trimmed.isEmpty() && isPrivate)) {
            historyRepository.observeHistory(trimmed, limit = SUGGESTION_HISTORY_LIMIT)
        } else {
            flowOf(emptyList())
        }

        val bookmarksFlow = if (userData.searchBookmarks && trimmed.isNotEmpty() && bookmarkRepository != null) {
            bookmarkRepository.searchBookmarks(trimmed, limit = SUGGESTION_BOOKMARK_LIMIT)
        } else {
            flowOf(emptyList())
        }

        val clipboardFlow: Flow<AddressBarSuggestion.ClipboardLink?> =
            if (userData.showClipboardSuggestions && trimmed.isEmpty() && clipboardRepository != null) {
                flow {
                    emit(null)
                    emit(clipboardRepository.getCopiedUrl()?.let { AddressBarSuggestion.ClipboardLink(it) })
                }
            } else {
                flowOf(null)
            }

        val remoteFlow: Flow<List<AddressBarSuggestion.SearchSuggestion>> =
            if (userData.showSearchSuggestions && trimmed.isNotEmpty()) {
                flow {
                    emit(initialSearchSuggestions)
                    delay(SUGGESTION_DEBOUNCE_MS)
                    val remote = supervisorScope {
                        async {
                            runCatching {
                                remoteFetcher.fetch(trimmed, userData.searchEngineId)
                            }.getOrDefault(emptyList())
                        }.await()
                    }
                    emit(remote.map { AddressBarSuggestion.SearchSuggestion(it) })
                }
            } else {
                flowOf(emptyList())
            }

        return combine(
            recentFlow,
            historyFlow,
            bookmarksFlow,
            clipboardFlow,
            remoteFlow,
        ) { recent, history, bookmarks, clipboardLink, remote ->
            val filteredRecent = if (trimmed.isEmpty()) {
                if (isPrivate) emptyList() else recent
            } else {
                val lowered = trimmed.lowercase()
                recent.filter { it.query.lowercase().contains(lowered) }
            }
            val dedupedHistory = deduplicateHistory(history)
            val autocomplete = DomainAutocompleteMatcher.match(
                query = query,
                previousQuery = previousQuery,
                userData = userData,
                dedupedHistory = dedupedHistory,
                domainAutocompleteRepository = domainAutocompleteRepository,
            )
            AddressBarSuggestionsResult(
                recentSearches = filteredRecent,
                historyMatches = dedupedHistory.map { AddressBarSuggestion.HistoryMatch(it) },
                bookmarkMatches = bookmarks,
                clipboardLink = clipboardLink,
                searchSuggestions = remote,
                urlAutocomplete = autocomplete,
            )
        }
    }

    private fun deduplicateHistory(entries: List<HistoryEntry>): List<HistoryEntry> {
        val seenUrls = HashSet<String>()
        return entries
            .asSequence()
            .sortedByDescending { it.lastVisitedEpochMs }
            .filter { seenUrls.add(it.url) }
            .toList()
    }

    private companion object {
        const val SUGGESTION_DEBOUNCE_MS = 150L
        const val SUGGESTION_HISTORY_LIMIT = 50
        const val SUGGESTION_BOOKMARK_LIMIT = 20
    }
}
