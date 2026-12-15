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
import com.common.oops.core.database.model.BookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY created_at_epoch_ms DESC LIMIT :limit")
    fun observeBookmarks(limit: Int = DEFAULT_BOOKMARK_LIMIT): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY created_at_epoch_ms DESC LIMIT :limit")
    fun observePinnedBookmarks(limit: Int = DEFAULT_PINNED_LIMIT): Flow<List<BookmarkEntity>>

    @Query(
        """
        SELECT * FROM bookmarks
        WHERE title LIKE '%' || :query || '%' COLLATE NOCASE ESCAPE '\'
           OR url LIKE '%' || :query || '%' COLLATE NOCASE ESCAPE '\'
        ORDER BY created_at_epoch_ms DESC
        LIMIT :limit
        """,
    )
    fun searchBookmarks(
        query: String,
        limit: Int = DEFAULT_SEARCH_LIMIT,
    ): Flow<List<BookmarkEntity>>

    private companion object {
        const val DEFAULT_BOOKMARK_LIMIT = 500
        const val DEFAULT_PINNED_LIMIT = 10
        const val DEFAULT_SEARCH_LIMIT = 20
    }

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    fun observeIsBookmarked(url: String): Flow<Boolean>

    @Query("SELECT * FROM bookmarks WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Transaction
    suspend fun toggleBookmark(
        id: String,
        url: String,
        title: String,
        createdAtEpochMs: Long,
    ): Boolean {
        val existing = findByUrl(url)
        return if (existing != null) {
            deleteByUrl(url)
            false
        } else {
            upsert(
                BookmarkEntity(
                    id = id,
                    url = url,
                    title = title,
                    createdAtEpochMs = createdAtEpochMs,
                ),
            )
            true
        }
    }
}
