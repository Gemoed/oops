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
package com.common.oops.core.data.repository

import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.database.dao.RecentSearchDao
import com.common.oops.core.database.model.asExternalModel
import com.common.oops.core.model.browser.AddressBarSuggestion
import com.common.oops.core.model.data.SearchEngineId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class OfflineFirstRecentSearchRepository @Inject constructor(
    private val recentSearchDao: RecentSearchDao,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : RecentSearchRepository {
    override fun observeRecentSearches(limit: Int): Flow<List<AddressBarSuggestion.RecentSearch>> = recentSearchDao.observeRecentSearches(limit).map { entities ->
        entities.map { it.asExternalModel() }
    }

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
        withContext(ioDispatcher) {
            recentSearchDao.upsertAndTrim(
                query = normalized,
                timestampMs = timestampMs,
                searchEngineId = searchEngineId?.name,
                faviconUrl = normalizedFavicon,
            )
        }
    }

    override suspend fun deleteRecentSearch(query: String) {
        withContext(ioDispatcher) {
            recentSearchDao.deleteByQuery(query)
        }
    }

    override suspend fun clearRecentSearches() {
        withContext(ioDispatcher) {
            recentSearchDao.clearAll()
        }
    }
}
