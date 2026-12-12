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
package com.common.oops.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.common.oops.core.database.model.RecentSearchEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentSearchDao {
    @Query(
        """
        SELECT * FROM recent_searches
        ORDER BY last_searched_at_ms DESC
        LIMIT :limit
        """,
    )
    fun observeRecentSearches(limit: Int): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentSearchEntity)

    @Query(
        """
        DELETE FROM recent_searches
        WHERE query NOT IN (
            SELECT query FROM recent_searches
            ORDER BY last_searched_at_ms DESC
            LIMIT :maxEntries
        )
        """,
    )
    suspend fun trimToLatest(maxEntries: Int = MAX_RECENT_SEARCHES)

    @Transaction
    suspend fun upsertAndTrim(
        query: String,
        timestampMs: Long,
        searchEngineId: String? = null,
        faviconUrl: String? = null,
        maxEntries: Int = MAX_RECENT_SEARCHES,
    ) {
        upsert(
            RecentSearchEntity(
                query = query,
                lastSearchedAtMs = timestampMs,
                searchEngineId = searchEngineId,
                faviconUrl = faviconUrl,
            ),
        )
        trimToLatest(maxEntries)
    }

    @Query("DELETE FROM recent_searches WHERE query = :query")
    suspend fun deleteByQuery(query: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clearAll()

    companion object {
        const val MAX_RECENT_SEARCHES = 20
    }
}
