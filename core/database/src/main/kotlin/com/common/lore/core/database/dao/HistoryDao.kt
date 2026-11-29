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
package com.common.lore.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.common.lore.core.database.model.HistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query(
        """
        SELECT * FROM history
        WHERE (:query = ''
            OR title LIKE '%' || :query || '%' COLLATE NOCASE ESCAPE '\'
            OR url LIKE '%' || :query || '%' COLLATE NOCASE ESCAPE '\')
        ORDER BY last_visited_epoch_ms DESC
        LIMIT :limit
        """,
    )
    fun observeHistory(
        query: String,
        limit: Int = DEFAULT_QUERY_LIMIT,
    ): Flow<List<HistoryEntity>>

    @Query("SELECT COUNT(*) FROM history")
    fun observeHistoryCount(): Flow<Int>

    private companion object {
        const val DEFAULT_QUERY_LIMIT = 500
    }

    @Query(
        """
        SELECT * FROM history
        WHERE url = :url AND visit_day = :visitDayEpochDay
        LIMIT 1
        """,
    )
    suspend fun findByUrlAndDay(url: String, visitDayEpochDay: Long): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM history")
    suspend fun clearAll()

    @Transaction
    suspend fun upsertDailyVisit(
        id: String,
        url: String,
        title: String,
        visitDayEpochDay: Long,
        visitedAtEpochMs: Long,
    ) {
        val existing = findByUrlAndDay(url, visitDayEpochDay)
        if (existing != null) {
            insertOrReplace(
                existing.copy(
                    title = title.ifBlank { existing.title },
                    lastVisitedEpochMs = maxOf(existing.lastVisitedEpochMs, visitedAtEpochMs),
                ),
            )
        } else {
            insertOrReplace(
                HistoryEntity(
                    id = id,
                    url = url,
                    title = title,
                    visitDayEpochDay = visitDayEpochDay,
                    lastVisitedEpochMs = visitedAtEpochMs,
                ),
            )
        }
    }
}
