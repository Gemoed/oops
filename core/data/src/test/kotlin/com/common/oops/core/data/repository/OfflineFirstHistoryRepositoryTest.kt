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

import com.common.oops.core.database.dao.HistoryDao
import com.common.oops.core.database.model.HistoryEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineFirstHistoryRepositoryTest {

    private lateinit var historyDao: FakeHistoryDao
    private lateinit var repository: OfflineFirstHistoryRepository
    private var idSeq = 0

    @Before
    fun setup() {
        historyDao = FakeHistoryDao()
        repository = OfflineFirstHistoryRepository(
            historyDao = historyDao,
            ioDispatcher = UnconfinedTestDispatcher(),
            zoneId = ZoneOffset.UTC,
            idGenerator = { "id-${++idSeq}" },
        )
    }

    @Test
    fun `recordVisit consolidates same-day visits and keeps different calendar days separate`() = runTest {
        val day1Morning = LocalDate.of(2026, 11, 27).atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val day1Evening = LocalDate.of(2026, 11, 27).atTime(20, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val day2Morning = LocalDate.of(2026, 11, 28).atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        repository.recordVisit("https://example.org", "First", day1Morning)
        repository.recordVisit("https://example.org", "Updated", day1Evening)
        repository.recordVisit("https://example.org", "Next Day", day2Morning)
        repository.recordVisit("about:blank", "Ignored", day2Morning)

        val entries = repository.observeHistory("").first()
        assertEquals(2, entries.size)
        assertEquals("Next Day", entries[0].title)
        assertEquals("Updated", entries[1].title)
        assertEquals(day1Evening, entries[1].lastVisitedEpochMs)
    }

    @Test
    fun `deleteEntry, restoreEntry, and clearAll update history stream`() = runTest {
        val ts = 1_795_778_400_000L
        repository.recordVisit("https://one.test", "One", ts)
        val saved = repository.observeHistory("").first().single()

        repository.deleteEntry(saved.id)
        assertEquals(emptyList(), repository.observeHistory("").first())

        repository.restoreEntry(saved)
        assertEquals(listOf(saved), repository.observeHistory("").first())

        repository.clearAll()
        assertEquals(emptyList(), repository.observeHistory("").first())
    }

    private class FakeHistoryDao : HistoryDao {
        private val entries = MutableStateFlow<List<HistoryEntity>>(emptyList())

        override fun observeHistory(query: String, limit: Int): Flow<List<HistoryEntity>> = entries.map { list ->
            val lowered = query.lowercase()
            list
                .filter {
                    lowered.isEmpty() ||
                        it.title.lowercase().contains(lowered) ||
                        it.url.lowercase().contains(lowered)
                }
                .sortedByDescending { it.lastVisitedEpochMs }
                .take(limit)
        }

        override fun observeHistoryCount(): Flow<Int> = entries.map { it.size }

        override suspend fun findByUrlAndDay(url: String, visitDayEpochDay: Long): HistoryEntity? = entries.value.firstOrNull { it.url == url && it.visitDayEpochDay == visitDayEpochDay }

        override suspend fun insertOrReplace(entity: HistoryEntity) {
            entries.value = entries.value.filterNot { it.id == entity.id } + entity
        }

        override suspend fun deleteById(id: String) {
            entries.value = entries.value.filterNot { it.id == id }
        }

        override suspend fun clearAll() {
            entries.value = emptyList()
        }
    }
}
