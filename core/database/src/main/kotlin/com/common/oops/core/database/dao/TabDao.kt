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
import com.common.oops.core.database.model.TabMetadataTuple
import kotlinx.coroutines.flow.Flow

@Dao
interface TabDao {
    @Query("SELECT * FROM tabs ORDER BY order_index ASC, created_at_epoch_ms ASC")
    fun observeTabs(): Flow<List<TabEntity>>

    @Query(
        """
        SELECT id, order_index, url, title, created_at_epoch_ms, last_accessed_epoch_ms,
               parent_tab_id, favicon_url, thumbnail_path, is_selected, is_archived
        FROM tabs
        ORDER BY order_index ASC, created_at_epoch_ms ASC
        """,
    )
    fun observeTabMetadata(): Flow<List<TabMetadataTuple>>

    @Query("SELECT * FROM tabs ORDER BY order_index ASC, created_at_epoch_ms ASC")
    suspend fun getAllTabsOnce(): List<TabEntity>

    @Query(
        """
        SELECT id, order_index, url, title, created_at_epoch_ms, last_accessed_epoch_ms,
               parent_tab_id, favicon_url, thumbnail_path, is_selected, is_archived
        FROM tabs
        ORDER BY order_index ASC, created_at_epoch_ms ASC
        """,
    )
    suspend fun getAllTabMetadataOnce(): List<TabMetadataTuple>

    @Query("SELECT serialized_session_state FROM tabs WHERE id = :tabId LIMIT 1")
    suspend fun getSerializedSessionState(tabId: String): String?

    /**
     * Single-shot startup query returning the selected normal-mode tab with its
     * `serialized_session_state` while keeping all inactive tabs metadata-only.
     */
    @Query(
        """
        SELECT * FROM tabs
        WHERE is_selected = 1 AND is_archived = 0
        ORDER BY order_index ASC, created_at_epoch_ms ASC
        LIMIT 1
        """,
    )
    suspend fun getSelectedTabWithSessionStateOnce(): TabEntity?

    @Upsert
    suspend fun upsertTabs(tabs: List<TabEntity>)

    @Query(
        """
        UPDATE tabs
        SET order_index = :orderIndex,
            url = :url,
            title = :title,
            created_at_epoch_ms = :createdAtEpochMs,
            last_accessed_epoch_ms = :lastAccessedAtEpochMs,
            parent_tab_id = :parentTabId,
            favicon_url = :faviconUrl,
            thumbnail_path = :thumbnailPath,
            is_selected = :isSelected,
            is_archived = :isArchived
        WHERE id = :id
        """,
    )
    suspend fun updateTabMetadata(
        id: String,
        orderIndex: Int,
        url: String,
        title: String,
        createdAtEpochMs: Long,
        lastAccessedAtEpochMs: Long,
        parentTabId: String?,
        faviconUrl: String?,
        thumbnailPath: String?,
        isSelected: Boolean,
        isArchived: Boolean,
    ): Int

    @Query("DELETE FROM tabs WHERE id IN (:ids)")
    suspend fun deleteTabsByIds(ids: List<String>)

    @Transaction
    suspend fun deleteTabsChunked(ids: List<String>) {
        if (ids.isEmpty()) return
        ids.chunked(MAX_SQLITE_BIND_PARAMS).forEach { chunk ->
            deleteTabsByIds(chunk)
        }
    }

    @Transaction
    suspend fun applyTabDiff(
        upsert: List<TabEntity>,
        deleteIds: List<String>,
    ) {
        deleteTabsChunked(deleteIds)
        if (upsert.isNotEmpty()) {
            upsertTabs(upsert)
        }
    }

    @Transaction
    suspend fun applyMetadataAwareTabDiff(
        upsert: List<TabEntity>,
        deleteIds: List<String>,
    ) {
        deleteTabsChunked(deleteIds)
        if (upsert.isEmpty()) return
        val withState = ArrayList<TabEntity>()
        val insertedOrNew = ArrayList<TabEntity>()
        for (entity in upsert) {
            if (entity.serializedSessionState != null) {
                withState += entity
            } else {
                val updatedRows = updateTabMetadata(
                    id = entity.id,
                    orderIndex = entity.orderIndex,
                    url = entity.url,
                    title = entity.title,
                    createdAtEpochMs = entity.createdAtEpochMs,
                    lastAccessedAtEpochMs = entity.lastAccessedAtEpochMs,
                    parentTabId = entity.parentTabId,
                    faviconUrl = entity.faviconUrl,
                    thumbnailPath = entity.thumbnailPath,
                    isSelected = entity.isSelected,
                    isArchived = entity.isArchived,
                )
                if (updatedRows == 0) {
                    insertedOrNew += entity
                }
            }
        }
        if (withState.isNotEmpty()) {
            upsertTabs(withState)
        }
        if (insertedOrNew.isNotEmpty()) {
            upsertTabs(insertedOrNew)
        }
    }

    private companion object {
        const val MAX_SQLITE_BIND_PARAMS = 500
    }
}
