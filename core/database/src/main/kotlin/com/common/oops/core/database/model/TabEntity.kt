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
package com.common.oops.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tabs",
    indices = [
        Index(value = ["order_index"]),
        Index(value = ["is_archived"]),
        Index(value = ["last_accessed_epoch_ms"]),
    ],
)
data class TabEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "last_accessed_epoch_ms")
    val lastAccessedAtEpochMs: Long,
    @ColumnInfo(name = "parent_tab_id")
    val parentTabId: String?,
    @ColumnInfo(name = "favicon_url")
    val faviconUrl: String?,
    @ColumnInfo(name = "thumbnail_path")
    val thumbnailPath: String?,
    @ColumnInfo(name = "serialized_session_state")
    val serializedSessionState: String?,
    @ColumnInfo(name = "is_selected")
    val isSelected: Boolean,
    @ColumnInfo(name = "is_archived", defaultValue = "0")
    val isArchived: Boolean = false,
)

/**
 * Lightweight projection omitting the large `serialized_session_state` JSON column so reactive
 * observers do not pull session blobs into SQLite's `CursorWindow`.
 */
data class TabMetadataTuple(
    val id: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "last_accessed_epoch_ms")
    val lastAccessedAtEpochMs: Long,
    @ColumnInfo(name = "parent_tab_id")
    val parentTabId: String?,
    @ColumnInfo(name = "favicon_url")
    val faviconUrl: String?,
    @ColumnInfo(name = "thumbnail_path")
    val thumbnailPath: String?,
    @ColumnInfo(name = "is_selected")
    val isSelected: Boolean,
    @ColumnInfo(name = "is_archived", defaultValue = "0")
    val isArchived: Boolean = false,
)

fun TabMetadataTuple.toPersistedTab() = com.common.oops.core.model.browser.PersistedTab(
    id = id,
    orderIndex = orderIndex,
    url = url,
    title = title,
    createdAtEpochMs = createdAtEpochMs,
    lastAccessedAtEpochMs = lastAccessedAtEpochMs,
    parentTabId = parentTabId,
    faviconUrl = faviconUrl,
    thumbnailPath = thumbnailPath,
    serializedSessionState = null,
    isSelected = isSelected,
    isArchived = isArchived,
)

fun TabEntity.toMetadataTuple() = TabMetadataTuple(
    id = id,
    orderIndex = orderIndex,
    url = url,
    title = title,
    createdAtEpochMs = createdAtEpochMs,
    lastAccessedAtEpochMs = lastAccessedAtEpochMs,
    parentTabId = parentTabId,
    faviconUrl = faviconUrl,
    thumbnailPath = thumbnailPath,
    isSelected = isSelected,
    isArchived = isArchived,
)

fun TabEntity.toPersistedTab() = com.common.oops.core.model.browser.PersistedTab(
    id = id,
    orderIndex = orderIndex,
    url = url,
    title = title,
    createdAtEpochMs = createdAtEpochMs,
    lastAccessedAtEpochMs = lastAccessedAtEpochMs,
    parentTabId = parentTabId,
    faviconUrl = faviconUrl,
    thumbnailPath = thumbnailPath,
    serializedSessionState = serializedSessionState,
    isSelected = isSelected,
    isArchived = isArchived,
)

fun com.common.oops.core.model.browser.PersistedTab.toEntity(orderIndex: Int, isSelected: Boolean) = TabEntity(
    id = id,
    orderIndex = orderIndex,
    url = url,
    title = title,
    createdAtEpochMs = createdAtEpochMs,
    lastAccessedAtEpochMs = lastAccessedAtEpochMs,
    parentTabId = parentTabId,
    faviconUrl = faviconUrl,
    thumbnailPath = thumbnailPath,
    serializedSessionState = serializedSessionState,
    isSelected = isSelected,
    isArchived = isArchived,
)
