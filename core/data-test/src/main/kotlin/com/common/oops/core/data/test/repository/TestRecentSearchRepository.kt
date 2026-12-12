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
package com.common.oops.core.data.test.repository

import com.common.oops.core.data.repository.RecentSearchRepository
import com.common.oops.core.model.browser.AddressBarSuggestion
import com.common.oops.core.model.data.SearchEngineId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TestRecentSearchRepository @Inject constructor() : RecentSearchRepository {
    private val items = MutableStateFlow<List<AddressBarSuggestion.RecentSearch>>(emptyList())

    override fun observeRecentSearches(limit: Int): Flow<List<AddressBarSuggestion.RecentSearch>> = items.map { it.take(limit) }

    override suspend fun recordSearch(
        query: String,
        isPrivate: Boolean,
        searchEngineId: SearchEngineId?,
        faviconUrl: String?,
        timestampMs: Long,
    ) {
        if (isPrivate) return
        val normalized = query.trim()
        if (normalized.isEmpty()) return
        val normalizedFavicon = faviconUrl?.trim()?.takeIf { it.isNotEmpty() }
        items.update { current ->
            (
                listOf(
                    AddressBarSuggestion.RecentSearch(
                        query = normalized,
                        timestampMs = timestampMs,
                        searchEngineId = searchEngineId,
                        faviconUrl = normalizedFavicon,
                    ),
                ) + current.filterNot { it.query == normalized }
                )
                .take(20)
        }
    }

    override suspend fun deleteRecentSearch(query: String) {
        items.update { current -> current.filterNot { it.query == query } }
    }

    override suspend fun clearRecentSearches() {
        items.value = emptyList()
    }
}
