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
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.common.oops.core.database.model.TelemetryPendingCounterEntity
import com.common.oops.core.database.model.TelemetryPendingEventEntity

@Dao
interface TelemetryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCounterIgnore(entity: TelemetryPendingCounterEntity)

    @Query(
        """
        UPDATE telemetry_pending_counters
        SET count = count + 1
        WHERE day_key = :dayKey AND action = :action AND detail = :detail
        """,
    )
    suspend fun incrementExistingCounter(dayKey: String, action: String, detail: String)

    @Transaction
    suspend fun incrementCounter(dayKey: String, action: String, detail: String) {
        insertCounterIgnore(
            TelemetryPendingCounterEntity(
                dayKey = dayKey,
                action = action,
                detail = detail,
                count = 0,
            ),
        )
        incrementExistingCounter(dayKey = dayKey, action = action, detail = detail)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvent(entity: TelemetryPendingEventEntity)

    @Query("SELECT * FROM telemetry_pending_counters ORDER BY day_key ASC, action ASC, detail ASC")
    suspend fun snapshotCounters(): List<TelemetryPendingCounterEntity>

    @Query("SELECT * FROM telemetry_pending_events ORDER BY occurred_at_ms ASC, event_id ASC LIMIT :limit")
    suspend fun snapshotEvents(limit: Int = MAX_PENDING_EVENTS): List<TelemetryPendingEventEntity>

    @Query(
        """
        SELECT * FROM telemetry_pending_counters
        WHERE day_key = :dayKey AND action = :action AND detail = :detail
        LIMIT 1
        """,
    )
    suspend fun getCounter(dayKey: String, action: String, detail: String): TelemetryPendingCounterEntity?

    @Query(
        """
        UPDATE telemetry_pending_counters
        SET count = :count
        WHERE day_key = :dayKey AND action = :action AND detail = :detail
        """,
    )
    suspend fun updateCounterCount(dayKey: String, action: String, detail: String, count: Int)

    @Query(
        """
        DELETE FROM telemetry_pending_counters
        WHERE day_key = :dayKey AND action = :action AND detail = :detail
        """,
    )
    suspend fun deleteCounter(dayKey: String, action: String, detail: String)

    /**
     * Removes the exact counter deltas that were acknowledged by the server while preserving
     * any increments that arrived after the snapshot was taken.
     */
    @Transaction
    suspend fun deleteCounters(counters: List<TelemetryPendingCounterEntity>) {
        for (sent in counters) {
            val current = getCounter(sent.dayKey, sent.action, sent.detail) ?: continue
            if (current.count <= sent.count) {
                deleteCounter(sent.dayKey, sent.action, sent.detail)
            } else {
                updateCounterCount(
                    dayKey = sent.dayKey,
                    action = sent.action,
                    detail = sent.detail,
                    count = current.count - sent.count,
                )
            }
        }
    }

    @Query("DELETE FROM telemetry_pending_events WHERE event_id IN (:ids)")
    suspend fun deleteEvents(ids: List<String>)

    @Query("DELETE FROM telemetry_pending_events WHERE occurred_at_ms < :cutoffEpochMs")
    suspend fun pruneEventsBefore(cutoffEpochMs: Long)

    @Query("DELETE FROM telemetry_pending_counters WHERE day_key < :cutoffDayKey")
    suspend fun pruneCountersBefore(cutoffDayKey: String)

    @Query(
        """
        DELETE FROM telemetry_pending_counters
        WHERE rowid NOT IN (
            SELECT rowid FROM telemetry_pending_counters
            ORDER BY day_key DESC, action DESC, detail DESC
            LIMIT :maxCounters
        )
        """,
    )
    suspend fun enforceCounterLimit(maxCounters: Int = MAX_PENDING_COUNTERS)

    @Query(
        """
        DELETE FROM telemetry_pending_events
        WHERE event_id NOT IN (
            SELECT event_id FROM telemetry_pending_events
            ORDER BY occurred_at_ms DESC, event_id DESC
            LIMIT :maxEvents
        )
        """,
    )
    suspend fun enforceEventLimit(maxEvents: Int = MAX_PENDING_EVENTS)

    @Transaction
    suspend fun enforceLimits(
        maxCounters: Int = MAX_PENDING_COUNTERS,
        maxEvents: Int = MAX_PENDING_EVENTS,
    ) {
        enforceCounterLimit(maxCounters)
        enforceEventLimit(maxEvents)
    }

    @Transaction
    suspend fun pruneQueue(
        eventsCutoffMs: Long,
        countersCutoffDayKey: String,
        maxCounters: Int = MAX_PENDING_COUNTERS,
        maxEvents: Int = MAX_PENDING_EVENTS,
    ) {
        pruneEventsBefore(eventsCutoffMs)
        pruneCountersBefore(countersCutoffDayKey)
        enforceLimits(maxCounters = maxCounters, maxEvents = maxEvents)
    }

    @Query("DELETE FROM telemetry_pending_counters")
    suspend fun clearCounters()

    @Query("DELETE FROM telemetry_pending_events")
    suspend fun clearEvents()

    @Transaction
    suspend fun clearAll() {
        clearCounters()
        clearEvents()
    }

    @Query("SELECT COUNT(*) FROM telemetry_pending_counters")
    suspend fun countCounters(): Int

    @Query("SELECT COUNT(*) FROM telemetry_pending_events")
    suspend fun countEvents(): Int

    companion object {
        const val MAX_PENDING_COUNTERS = 5_000
        const val MAX_PENDING_EVENTS = 500
    }
}
