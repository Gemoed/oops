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
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.common.oops.core.database.model.TabEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TabDao {
    @Query("SELECT * FROM tabs ORDER BY order_index ASC, created_at_epoch_ms ASC")
    fun observeTabs(): Flow<List<TabEntity>>

    @Query("SELECT * FROM tabs ORDER BY order_index ASC, created_at_epoch_ms ASC")
    suspend fun getAllTabsOnce(): List<TabEntity>

    @Upsert
    suspend fun upsertTabs(tabs: List<TabEntity>)

    @Query("DELETE FROM tabs WHERE id IN (:ids)")
    suspend fun deleteTabsByIds(ids: List<String>)

    @Transaction
    suspend fun applyTabDiff(
        upsert: List<TabEntity>,
        deleteIds: List<String>,
    ) {
        if (deleteIds.isNotEmpty()) {
            deleteIds.chunked(MAX_SQLITE_BIND_PARAMS).forEach { chunk ->
                deleteTabsByIds(chunk)
            }
        }
        if (upsert.isNotEmpty()) {
            upsertTabs(upsert)
        }
    }

    private companion object {
        const val MAX_SQLITE_BIND_PARAMS = 500
    }
}
