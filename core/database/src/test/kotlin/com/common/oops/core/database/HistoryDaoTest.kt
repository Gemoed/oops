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
package com.common.oops.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.common.oops.core.database.dao.HistoryDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class HistoryDaoTest {

    private lateinit var database: OopsDatabase
    private lateinit var historyDao: HistoryDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OopsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        historyDao = database.historyDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `upsertDailyVisit consolidates same-day revisits and preserves distinct days`() = runTest {
        historyDao.upsertDailyVisit(
            id = "h1",
            url = "https://example.org",
            title = "Initial Title",
            visitDayEpochDay = 20_000L,
            visitedAtEpochMs = 1_000L,
        )
        historyDao.upsertDailyVisit(
            id = "h2",
            url = "https://example.org",
            title = "Updated Title",
            visitDayEpochDay = 20_000L,
            visitedAtEpochMs = 2_000L,
        )
        historyDao.upsertDailyVisit(
            id = "h3",
            url = "https://example.org",
            title = "Next Day Title",
            visitDayEpochDay = 20_001L,
            visitedAtEpochMs = 3_000L,
        )

        val entries = historyDao.observeHistory("").first()
        assertEquals(2, entries.size)
        assertEquals("h3", entries[0].id)
        assertEquals("h1", entries[1].id)
        assertEquals("Updated Title", entries[1].title)
        assertEquals(2_000L, entries[1].lastVisitedEpochMs)
    }

    @Test
    fun `upsertDailyVisit keeps previous non-blank title when incoming title is blank`() = runTest {
        historyDao.upsertDailyVisit(
            id = "h1",
            url = "https://example.org",
            title = "Example Domain",
            visitDayEpochDay = 20_000L,
            visitedAtEpochMs = 1_000L,
        )
        historyDao.upsertDailyVisit(
            id = "h2",
            url = "https://example.org",
            title = "",
            visitDayEpochDay = 20_000L,
            visitedAtEpochMs = 5_000L,
        )

        val entry = historyDao.observeHistory("").first().single()
        assertEquals("Example Domain", entry.title)
        assertEquals(5_000L, entry.lastVisitedEpochMs)
    }

    @Test
    fun `observeHistory filters case-insensitively and delete or clear removes entries`() = runTest {
        historyDao.upsertDailyVisit("1", "https://kotlinlang.org", "Kotlin Docs", 20_000L, 1_000L)
        historyDao.upsertDailyVisit("2", "https://developer.android.com", "Android Compose", 20_000L, 2_000L)

        val filtered = historyDao.observeHistory("KOTLIN").first()
        assertEquals(listOf("1"), filtered.map { it.id })

        historyDao.deleteById("1")
        assertEquals(listOf("2"), historyDao.observeHistory("").first().map { it.id })

        historyDao.clearAll()
        assertEquals(emptyList(), historyDao.observeHistory("").first())
        assertEquals(0, historyDao.observeHistoryCount().first())
    }

    @Test
    fun `observeHistoryCount tracks daily consolidation and observeHistory respects SQL limit`() = runTest {
        historyDao.upsertDailyVisit("1", "https://one.test", "One", 20_000L, 1_000L)
        historyDao.upsertDailyVisit("1-dup", "https://one.test", "One Again", 20_000L, 2_000L)
        assertEquals(1, historyDao.observeHistoryCount().first())

        historyDao.upsertDailyVisit("2", "https://two.test", "Two", 20_001L, 3_000L)
        historyDao.upsertDailyVisit("3", "https://three.test", "Three", 20_002L, 4_000L)
        assertEquals(3, historyDao.observeHistoryCount().first())

        val limited = historyDao.observeHistory(query = "", limit = 2).first()
        assertEquals(listOf("3", "2"), limited.map { it.id })
    }
}
