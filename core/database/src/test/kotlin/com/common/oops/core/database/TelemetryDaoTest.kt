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
import com.common.oops.core.database.dao.TelemetryDao
import com.common.oops.core.database.model.TelemetryPendingEventEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class TelemetryDaoTest {

    private lateinit var db: OopsDatabase
    private lateinit var dao: TelemetryDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, OopsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.telemetryDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `incrementCounter aggregates by day action detail`() = runTest {
        dao.incrementCounter("2026-12-26", "searches", "")
        dao.incrementCounter("2026-12-26", "searches", "")
        dao.incrementCounter("2026-12-26", "settings_pane_opened", "privacy")
        dao.incrementCounter("2026-12-27", "searches", "")

        val counters = dao.snapshotCounters()
        assertEquals(3, counters.size)
        val searchToday = counters.first { it.dayKey == "2026-12-26" && it.action == "searches" }
        assertEquals(2, searchToday.count)
        val pane = counters.first { it.action == "settings_pane_opened" }
        assertEquals("privacy", pane.detail)
        assertEquals(1, pane.count)

        // Delta-aware delete preserves increments recorded after the snapshot.
        dao.incrementCounter("2026-12-26", "searches", "")
        dao.deleteCounters(listOf(searchToday))
        val remaining = dao.getCounter("2026-12-26", "searches", "")
        assertEquals(1, remaining?.count)
        assertEquals(3, dao.countCounters())
    }

    @Test
    fun `events insert dedupe snapshot in chronological order and delete by ids`() = runTest {
        val e1 = TelemetryPendingEventEntity("e1", "app_launched", 200L, """{"previous_session":"clean"}""")
        val e2 = TelemetryPendingEventEntity("e2", "perf_launch", 100L, """{"duration_ms":10}""")
        val e3 = TelemetryPendingEventEntity("e3", "app_crashed", 300L, """{"session_duration_ms":1}""")
        dao.insertEvent(e1)
        dao.insertEvent(e2)
        dao.insertEvent(e3)
        dao.insertEvent(e1)
        assertEquals(3, dao.countEvents())
        assertEquals(listOf("e2", "e1", "e3"), dao.snapshotEvents().map { it.eventId })
        assertEquals(listOf("e2", "e1"), dao.snapshotEvents(limit = 2).map { it.eventId })

        dao.deleteEvents(listOf("e2"))
        assertEquals(listOf("e1", "e3"), dao.snapshotEvents().map { it.eventId })
        dao.deleteEvents(emptyList())
        assertEquals(2, dao.countEvents())
    }

    @Test
    fun `pruneQueue enforces age and row caps oldest first and clearAll empties tables`() = runTest {
        dao.incrementCounter("2026-12-01", "searches", "")
        dao.incrementCounter("2026-12-10", "searches", "")
        dao.incrementCounter("2026-12-26", "searches", "")
        dao.insertEvent(TelemetryPendingEventEntity("old", "app_launched", 10L, "{}"))
        dao.insertEvent(TelemetryPendingEventEntity("mid", "app_launched", 20L, "{}"))
        dao.insertEvent(TelemetryPendingEventEntity("new", "app_launched", 30L, "{}"))

        dao.pruneQueue(
            eventsCutoffMs = 20L,
            countersCutoffDayKey = "2026-12-10",
            maxCounters = 2,
            maxEvents = 2,
        )

        assertEquals(listOf("2026-12-10", "2026-12-26"), dao.snapshotCounters().map { it.dayKey })
        assertEquals(listOf("mid", "new"), dao.snapshotEvents().map { it.eventId })

        dao.enforceCounterLimit(maxCounters = 1)
        assertEquals(listOf("2026-12-26"), dao.snapshotCounters().map { it.dayKey })
        dao.enforceEventLimit(maxEvents = 1)
        assertEquals(listOf("new"), dao.snapshotEvents().map { it.eventId })

        dao.clearAll()
        assertEquals(0, dao.countCounters())
        assertEquals(0, dao.countEvents())
        assertTrue(dao.snapshotCounters().isEmpty())
        assertEquals(0, dao.countEvents())

        // clearAll is idempotent on empty tables.
        dao.clearAll()
        assertNull(dao.getCounter("2026-12-26", "searches", ""))
    }
}
