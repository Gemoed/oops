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

import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.database.dao.HistoryDao
import com.common.oops.core.database.model.asEntity
import com.common.oops.core.database.model.asExternalModel
import com.common.oops.core.model.browser.HistoryEntry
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
        @Dispatcher(OopsDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(
        historyDao = historyDao,
        ioDispatcher = ioDispatcher,
        zoneId = ZoneId.systemDefault(),
        idGenerator = { UUID.randomUUID().toString() },
    )

    override fun observeHistory(
        query: String,
        limit: Int,
    ): Flow<List<HistoryEntry>> {
        val escapedQuery = escapeLikePattern(query.trim())
        return historyDao.observeHistory(escapedQuery, limit).map { entities ->
            entities.map { it.asExternalModel() }
        }
    }

    override fun observeHistoryCount(): Flow<Int> = historyDao.observeHistoryCount()

    override suspend fun recordVisit(
        url: String,
        title: String,
        visitedAtEpochMs: Long,
    ) {
        val normalizedUrl = url.trim()
        if (!com.common.oops.core.common.url.OopsUrlUtils.isHttpOrHttpsUrl(normalizedUrl)) return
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
        fun epochDayFor(epochMs: Long, zoneId: ZoneId): Long = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().toEpochDay()

        fun escapeLikePattern(raw: String): String = raw
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
    }
}
