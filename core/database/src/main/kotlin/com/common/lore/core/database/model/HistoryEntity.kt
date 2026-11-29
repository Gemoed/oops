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
package com.common.lore.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "history",
    indices = [
        Index(value = ["url", "visit_day"], unique = true),
        Index(value = ["last_visited_epoch_ms"]),
    ],
)
data class HistoryEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "visit_day")
    val visitDayEpochDay: Long,
    @ColumnInfo(name = "last_visited_epoch_ms")
    val lastVisitedEpochMs: Long,
)

fun HistoryEntity.asExternalModel() = com.common.lore.core.model.browser.HistoryEntry(
    id = id,
    url = url,
    title = title,
    visitDayEpochDay = visitDayEpochDay,
    lastVisitedEpochMs = lastVisitedEpochMs,
)

fun com.common.lore.core.model.browser.HistoryEntry.asEntity() = HistoryEntity(
    id = id,
    url = url,
    title = title,
    visitDayEpochDay = visitDayEpochDay,
    lastVisitedEpochMs = lastVisitedEpochMs,
)
