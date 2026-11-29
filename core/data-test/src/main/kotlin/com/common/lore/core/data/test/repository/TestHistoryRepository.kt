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
package com.common.lore.core.data.test.repository

import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.model.browser.HistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TestHistoryRepository @Inject constructor() : HistoryRepository {
    private val entries = MutableStateFlow<List<HistoryEntry>>(emptyList())
    var clearAllCallCount = 0
        private set

    override fun observeHistory(query: String, limit: Int): Flow<List<HistoryEntry>> {
        val trimmed = query.trim().lowercase()
        return entries.map { list ->
            list
                .filter { entry ->
                    trimmed.isEmpty() ||
                        entry.title.lowercase().contains(trimmed) ||
                        entry.url.lowercase().contains(trimmed)
                }
                .sortedByDescending { it.lastVisitedEpochMs }
                .take(limit)
        }
    }

    override fun observeHistoryCount(): Flow<Int> = entries.map { it.size }

    override suspend fun recordVisit(url: String, title: String, visitedAtEpochMs: Long) {
        val normalizedUrl = url.trim()
        val lower = normalizedUrl.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return
        val day = Instant.ofEpochMilli(visitedAtEpochMs).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        entries.update { current ->
            val existing = current.firstOrNull { it.url == normalizedUrl && it.visitDayEpochDay == day }
            if (existing != null) {
                current.map {
                    if (it.id == existing.id) {
                        it.copy(
                            title = title.trim().ifBlank { it.title },
                            lastVisitedEpochMs = maxOf(it.lastVisitedEpochMs, visitedAtEpochMs),
                        )
                    } else {
                        it
                    }
                }
            } else {
                current + HistoryEntry(
                    id = UUID.randomUUID().toString(),
                    url = normalizedUrl,
                    title = title.trim(),
                    visitDayEpochDay = day,
                    lastVisitedEpochMs = visitedAtEpochMs,
                )
            }
        }
    }

    override suspend fun deleteEntry(id: String) {
        entries.update { current -> current.filterNot { it.id == id } }
    }

    override suspend fun restoreEntry(entry: HistoryEntry) {
        entries.update { current ->
            current.filterNot { it.id == entry.id } + entry
        }
    }

    override suspend fun clearAll() {
        clearAllCallCount++
        entries.value = emptyList()
    }

    fun sendHistory(items: List<HistoryEntry>) {
        entries.value = items
    }
}
