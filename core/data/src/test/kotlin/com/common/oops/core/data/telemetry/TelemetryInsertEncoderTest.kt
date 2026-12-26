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
package com.common.oops.core.data.telemetry

import com.common.oops.core.database.model.TelemetryPendingCounterEntity
import com.common.oops.core.database.model.TelemetryPendingEventEntity
import com.common.oops.core.model.runtime.TelemetryEnvironment
import com.common.oops.core.model.telemetry.TelemetryMetadata
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TelemetryInsertEncoderTest {

    private val metadata = TelemetryMetadata(
        installId = "3f8c2e0a-6c9d-4a4d-9a4e-1b5a55f5d8aa",
        sessionId = "a2d4b0c1-5e3f-4a7d-8c2b-9f0e6d3a1b2c",
        appVersion = "1.2.0",
        appBuild = 1200L,
        osVersion = "15 (API 35)",
        environment = TelemetryEnvironment.PRODUCTION,
    )

    @Test
    fun `encodes direct insert rows with metadata and privacy-safe attributes`() {
        val counter = TelemetryPendingCounterEntity(
            dayKey = "2026-12-26",
            action = "searches",
            detail = "",
            count = 4,
        )
        val event = TelemetryPendingEventEntity(
            eventId = "6d1b66b4-2f44-4a60-a1ef-4a4f2f5d6a10",
            eventName = "perf_launch",
            occurredAtMs = 1_700_000_000_000L,
            attributesJson = """{"duration_ms":512}""",
        )
        val batches = TelemetryInsertEncoder.encodeBatches(
            metadata = metadata,
            counters = listOf(counter),
            events = listOf(event),
            nowMs = 1_700_000_005_000L,
            eventIdFactory = { "11111111-1111-4111-8111-111111111111" },
        )
        assertEquals(1, batches.size)
        val batch = batches.single()
        assertEquals(1, batch.counters.size)
        assertEquals(1, batch.events.size)
        assertTrue(batch.payloadJson.toByteArray(Charsets.UTF_8).size <= 65_536)

        val rows = Json.parseToJsonElement(batch.payloadJson).jsonArray
        assertEquals(2, rows.size)
        val usageRow = rows[0].jsonObject
        assertEquals(
            listOf(
                "event_id",
                "install_id",
                "session_id",
                "event_name",
                "environment",
                "occurred_at",
                "app_version",
                "app_build",
                "os_version",
                "attributes",
            ),
            usageRow.keys.toList(),
        )
        assertEquals("11111111-1111-4111-8111-111111111111", usageRow["event_id"]!!.jsonPrimitive.content)
        assertEquals(metadata.installId, usageRow["install_id"]!!.jsonPrimitive.content)
        assertEquals(metadata.sessionId, usageRow["session_id"]!!.jsonPrimitive.content)
        assertEquals("usage_counts", usageRow["event_name"]!!.jsonPrimitive.content)
        assertEquals("production", usageRow["environment"]!!.jsonPrimitive.content)
        assertEquals(Instant.ofEpochMilli(1_700_000_005_000L).toString(), usageRow["occurred_at"]!!.jsonPrimitive.content)
        assertEquals("1.2.0", usageRow["app_version"]!!.jsonPrimitive.content)
        assertEquals(1200, usageRow["app_build"]!!.jsonPrimitive.int)
        assertEquals("15 (API 35)", usageRow["os_version"]!!.jsonPrimitive.content)
        val usageAttrs = usageRow["attributes"]!!.jsonObject
        assertEquals("2026-12-26", usageAttrs["day"]!!.jsonPrimitive.content)
        assertEquals("searches", usageAttrs["action"]!!.jsonPrimitive.content)
        assertEquals(4, usageAttrs["count"]!!.jsonPrimitive.int)
        assertFalse("detail" in usageAttrs)

        val lifecycleRow = rows[1].jsonObject
        assertEquals(event.eventId, lifecycleRow["event_id"]!!.jsonPrimitive.content)
        assertEquals("perf_launch", lifecycleRow["event_name"]!!.jsonPrimitive.content)
        assertEquals(Instant.ofEpochMilli(1_700_000_000_000L).toString(), lifecycleRow["occurred_at"]!!.jsonPrimitive.content)
        val lifecycleAttrs = lifecycleRow["attributes"]!!.jsonObject
        assertEquals(setOf("duration_ms"), lifecycleAttrs.keys)
        assertEquals(512, lifecycleAttrs["duration_ms"]!!.jsonPrimitive.int)
    }

    @Test
    fun `includes usage detail attribute only when non-empty`() {
        val withDetail = TelemetryPendingCounterEntity(
            dayKey = "2026-12-26",
            action = "settings_pane_opened",
            detail = "privacy",
            count = 2,
        )
        val batches = TelemetryInsertEncoder.encodeBatches(
            metadata = metadata,
            counters = listOf(withDetail),
            events = emptyList(),
            nowMs = 100L,
        )
        val row = Json.parseToJsonElement(batches.single().payloadJson).jsonArray.single().jsonObject
        val attrs = row["attributes"]!!.jsonObject
        assertEquals("privacy", attrs["detail"]!!.jsonPrimitive.content)
        assertEquals(listOf("day", "action", "detail", "count"), attrs.keys.toList())
    }

    @Test
    fun `splits batches at 60 rows and keeps every payload under 64 KB`() {
        val counters = (1..70).map { index ->
            TelemetryPendingCounterEntity(
                dayKey = "2026-12-26",
                action = "settings_pane_opened",
                detail = "pane_$index",
                count = index,
            )
        }
        val batches = TelemetryInsertEncoder.encodeBatches(
            metadata = metadata,
            counters = counters,
            events = emptyList(),
            nowMs = 50_000L,
        )
        assertEquals(2, batches.size)
        assertEquals(60, batches[0].counters.size)
        assertEquals(10, batches[1].counters.size)
        for (batch in batches) {
            assertTrue(batch.counters.size <= 60)
            assertTrue(batch.payloadJson.toByteArray(Charsets.UTF_8).size <= 65_536)
            val rows = Json.parseToJsonElement(batch.payloadJson).jsonArray
            assertEquals(batch.counters.size, rows.size)
        }
    }

    @Test
    fun `empty queue produces no batches and event ids are unique per row`() {
        assertTrue(
            TelemetryInsertEncoder.encodeBatches(
                metadata = metadata,
                counters = emptyList(),
                events = emptyList(),
                nowMs = 1L,
            ).isEmpty(),
        )
        val events = (1..3).map { index ->
            TelemetryPendingEventEntity(
                eventId = "0000000$index-0000-4000-8000-00000000000$index",
                eventName = "app_launched",
                occurredAtMs = 10L + index,
                attributesJson = """{"previous_session":"clean"}""",
            )
        }
        val batch = TelemetryInsertEncoder.encodeBatches(
            metadata = metadata,
            counters = emptyList(),
            events = events,
            nowMs = 100L,
        ).single()
        val ids = Json.parseToJsonElement(batch.payloadJson).jsonArray
            .map { row -> row.jsonObject["event_id"]!!.jsonPrimitive.content }
        assertEquals(3, ids.toSet().size)
    }
}
