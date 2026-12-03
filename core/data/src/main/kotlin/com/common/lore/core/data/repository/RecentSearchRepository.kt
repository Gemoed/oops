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
package com.common.lore.core.data.repository

import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.core.model.data.SearchEngineId
import kotlinx.coroutines.flow.Flow

interface RecentSearchRepository {
    fun observeRecentSearches(limit: Int = 10): Flow<List<AddressBarSuggestion.RecentSearch>>

    suspend fun recordSearch(
        query: String,
        isPrivate: Boolean,
        searchEngineId: SearchEngineId? = null,
        faviconUrl: String? = null,
        timestampMs: Long = System.currentTimeMillis(),
    )

    suspend fun deleteRecentSearch(query: String)

    suspend fun clearRecentSearches()
}
