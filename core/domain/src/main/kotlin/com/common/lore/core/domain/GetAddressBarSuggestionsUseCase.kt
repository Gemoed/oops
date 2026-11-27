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

import com.common.lore.core.data.repository.DomainAutocompleteRepository
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.data.repository.RecentSearchRepository
import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.browser.UrlAutocompleteResult
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.UserData
import com.common.lore.core.network.SearchSuggestionsNetworkDataSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/**
 * Aggregated address-bar suggestion state combining recent searches, history, inline URL
 * autocompletion, and remote search engine suggestions (without trending queries).
 */
data class AddressBarSuggestionsResult(
    val recentSearches: List<AddressBarSuggestion.RecentSearch> = emptyList(),
    val historyMatches: List<AddressBarSuggestion.HistoryMatch> = emptyList(),
    val searchSuggestions: List<AddressBarSuggestion.SearchSuggestion> = emptyList(),
    val urlAutocomplete: UrlAutocompleteResult? = null,
)

/**
 * Combines local recent searches, browsing history, domain autocomplete, and debounced
 * remote search suggestions according to the user's Search settings.
 *
 * Search suggestions remain enabled in private tabs when [UserData.showSearchSuggestions] is true.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GetAddressBarSuggestionsUseCase internal constructor(
    private val recentSearchRepository: RecentSearchRepository,
    private val historyRepository: HistoryRepository,
    private val domainAutocompleteRepository: DomainAutocompleteRepository,
    private val fetchRemoteSuggestions: suspend (String, SearchEngineId) -> List<String>,
) {
    @Inject
    constructor(
        recentSearchRepository: RecentSearchRepository,
        historyRepository: HistoryRepository,
        domainAutocompleteRepository: DomainAutocompleteRepository,
        searchSuggestionsNetworkDataSource: SearchSuggestionsNetworkDataSource,
    ) : this(
        recentSearchRepository = recentSearchRepository,
        historyRepository = historyRepository,
        domainAutocompleteRepository = domainAutocompleteRepository,
        fetchRemoteSuggestions = { query, engineId ->
            searchSuggestionsNetworkDataSource.fetchSuggestions(
                query = query,
                searchEngineId = engineId,
            )
        },
    )

    constructor(
        recentSearchRepository: RecentSearchRepository,
        historyRepository: HistoryRepository,
        domainAutocompleteRepository: DomainAutocompleteRepository,
    ) : this(
        recentSearchRepository = recentSearchRepository,
        historyRepository = historyRepository,
        domainAutocompleteRepository = domainAutocompleteRepository,
        fetchRemoteSuggestions = { _, _ -> emptyList() },
    )
    operator fun invoke(
        query: String,
        isPrivate: Boolean,
        userData: UserData,
    ): Flow<AddressBarSuggestionsResult> {
        val trimmed = query.trim()

        val recentFlow = if (userData.showRecentSearches) {
            recentSearchRepository.observeRecentSearches()
        } else {
            flowOf(emptyList())
        }

        val historyFlow = if (userData.searchBrowsingHistory && !(trimmed.isEmpty() && isPrivate)) {
            historyRepository.observeHistory(trimmed)
        } else {
            flowOf(emptyList())
        }

        val remoteFlow: Flow<List<AddressBarSuggestion.SearchSuggestion>> =
            if (userData.showSearchSuggestions && trimmed.isNotEmpty()) {
                flow {
                    emit(emptyList())
                    delay(SUGGESTION_DEBOUNCE_MS)
                    val remote = coroutineScope {
                        async {
                            fetchRemoteSuggestions(trimmed, userData.searchEngineId)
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
            remoteFlow,
        ) { recent, history, remote ->
            val filteredRecent = if (trimmed.isEmpty()) {
                if (isPrivate) emptyList() else recent
            } else {
                val lowered = trimmed.lowercase()
                recent.filter { it.query.lowercase().contains(lowered) }
            }
            val dedupedHistory = deduplicateHistory(history)
            val autocomplete = if (userData.autocompleteUrls && trimmed.isNotEmpty()) {
                domainAutocompleteRepository.autocomplete(
                    input = query,
                    historyUrls = dedupedHistory.map { it.url },
                )
            } else {
                null
            }
            AddressBarSuggestionsResult(
                recentSearches = filteredRecent,
                historyMatches = dedupedHistory.map { AddressBarSuggestion.HistoryMatch(it) },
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
    }
}
