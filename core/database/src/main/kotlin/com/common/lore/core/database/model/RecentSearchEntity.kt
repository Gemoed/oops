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
import androidx.room.PrimaryKey
import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.core.model.data.SearchEngineId

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey
    val query: String,
    @ColumnInfo(name = "last_searched_at_ms")
    val lastSearchedAtMs: Long,
    @ColumnInfo(name = "search_engine_id")
    val searchEngineId: String? = null,
    @ColumnInfo(name = "favicon_url")
    val faviconUrl: String? = null,
)

fun RecentSearchEntity.asExternalModel(): AddressBarSuggestion.RecentSearch {
    val parsedEngineId = searchEngineId?.let { raw ->
        runCatching { SearchEngineId.valueOf(raw) }.getOrNull()
    }
    return AddressBarSuggestion.RecentSearch(
        query = query,
        timestampMs = lastSearchedAtMs,
        searchEngineId = parsedEngineId,
        faviconUrl = faviconUrl?.takeIf { it.isNotBlank() },
    )
}
