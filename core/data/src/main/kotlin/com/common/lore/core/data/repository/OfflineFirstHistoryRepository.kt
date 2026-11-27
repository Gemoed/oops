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
package com.common.lore.core.data.repository

import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.database.dao.HistoryDao
import com.common.lore.core.database.model.HistoryEntity
import com.common.lore.core.model.browser.HistoryEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

internal class OfflineFirstHistoryRepository internal constructor(
    private val historyDao: HistoryDao,
    private val ioDispatcher: CoroutineDispatcher,
    private val zoneId: ZoneId,
    private val idGenerator: () -> String,
) : HistoryRepository {

    @Inject
    constructor(
        historyDao: HistoryDao,
        @Dispatcher(LoreDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(
        historyDao = historyDao,
        ioDispatcher = ioDispatcher,
        zoneId = ZoneId.systemDefault(),
        idGenerator = { UUID.randomUUID().toString() },
    )

    override fun observeHistory(query: String): Flow<List<HistoryEntry>> = historyDao.observeHistory(query.trim()).map { entities ->
        entities.map { it.asExternalModel() }
    }

    override suspend fun recordVisit(
        url: String,
        title: String,
        visitedAtEpochMs: Long,
    ) {
        val normalizedUrl = url.trim()
        if (!isRecordableHttpUrl(normalizedUrl)) return
        val visitDay = epochDayFor(visitedAtEpochMs, zoneId)
        withContext(ioDispatcher) {
            historyDao.upsertDailyVisit(
                id = idGenerator(),
                url = normalizedUrl,
                title = title.trim(),
                visitDayEpochDay = visitDay,
                visitedAtEpochMs = visitedAtEpochMs,
            )
        }
    }

    override suspend fun deleteEntry(id: String) {
        withContext(ioDispatcher) {
            historyDao.deleteById(id)
        }
    }

    override suspend fun restoreEntry(entry: HistoryEntry) {
        withContext(ioDispatcher) {
            historyDao.insertOrReplace(entry.asEntity())
        }
    }

    override suspend fun clearAll() {
        withContext(ioDispatcher) {
            historyDao.clearAll()
        }
    }

    private companion object {
        fun isRecordableHttpUrl(url: String): Boolean {
            val lower = url.lowercase()
            return lower.startsWith("http://") || lower.startsWith("https://")
        }

        fun epochDayFor(epochMs: Long, zoneId: ZoneId): Long = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().toEpochDay()
    }
}

private fun HistoryEntity.asExternalModel(): HistoryEntry = HistoryEntry(
    id = id,
    url = url,
    title = title,
    visitDayEpochDay = visitDayEpochDay,
    lastVisitedEpochMs = lastVisitedEpochMs,
)

private fun HistoryEntry.asEntity(): HistoryEntity = HistoryEntity(
    id = id,
    url = url,
    title = title,
    visitDayEpochDay = visitDayEpochDay,
    lastVisitedEpochMs = lastVisitedEpochMs,
)
