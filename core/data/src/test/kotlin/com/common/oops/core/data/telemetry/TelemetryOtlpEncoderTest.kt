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
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TelemetryOtlpEncoderTest {

    private val metadata = TelemetryMetadata(
        installId = "3f8c2e0a-6c9d-4a4d-9a4e-1b5a55f5d8aa",
        sessionId = "a2d4b0c1-5e3f-4a7d-8c2b-9f0e6d3a1b2c",
        appVersion = "1.2.0",
        appBuild = 1200L,
        osVersion = "15 (API 35)",
        environment = TelemetryEnvironment.PRODUCTION,
    )

    @Test
    fun `encodes golden OTLP shape with exact common metadata and privacy flags`() {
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
        val batches = TelemetryOtlpEncoder.encodeBatches(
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

        val document = Json.parseToJsonElement(batch.payloadJson).jsonObject
        val resourceLog = document["resourceLogs"]!!.jsonArray.single().jsonObject
        val resourceAttrs = resourceLog["resource"]!!.jsonObject["attributes"]!!.jsonArray
            .associate { attr ->
                val obj = attr.jsonObject
                val key = obj["key"]!!.jsonPrimitive.content
                val value = obj["value"]!!.jsonObject
                key to value
            }
        assertEquals(TelemetryEventCatalog.RESOURCE_ATTRIBUTE_KEYS, resourceAttrs.keys.toList())
        assertEquals("oops-android", resourceAttrs["service.name"]!!["stringValue"]!!.jsonPrimitive.content)
        assertEquals(metadata.installId, resourceAttrs["distinct_id"]!!["stringValue"]!!.jsonPrimitive.content)
        assertEquals(metadata.sessionId, resourceAttrs["\$session_id"]!!["stringValue"]!!.jsonPrimitive.content)
        assertEquals("1.2.0", resourceAttrs["app_version"]!!["stringValue"]!!.jsonPrimitive.content)
        assertEquals("1200", resourceAttrs["app_build"]!!["intValue"]!!.jsonPrimitive.content)
        assertEquals("15 (API 35)", resourceAttrs["os_version"]!!["stringValue"]!!.jsonPrimitive.content)
        assertEquals("production", resourceAttrs["environment"]!!["stringValue"]!!.jsonPrimitive.content)
        assertFalse(resourceAttrs["\$process_person_profile"]!!["boolValue"]!!.jsonPrimitive.boolean)
        assertTrue(resourceAttrs["\$geoip_disable"]!!["boolValue"]!!.jsonPrimitive.boolean)

        val scopeLog = resourceLog["scopeLogs"]!!.jsonArray.single().jsonObject
        val scope = scopeLog["scope"]!!.jsonObject
        assertEquals("oops.android.telemetry", scope["name"]!!.jsonPrimitive.content)
        assertEquals("1", scope["version"]!!.jsonPrimitive.content)

        val records = scopeLog["logRecords"]!!.jsonArray.map { it.jsonObject }
        assertEquals(2, records.size)

        val usageRecord = records.first { it["body"]!!.jsonObject["stringValue"]!!.jsonPrimitive.content == "usage_counts" }
        val usageAttrs = usageRecord["attributes"]!!.jsonArray.associate { attr ->
            val obj = attr.jsonObject
            obj["key"]!!.jsonPrimitive.content to obj["value"]!!.jsonObject
        }
        assertEquals("2026-12-26", usageAttrs["day"]!!["stringValue"]!!.jsonPrimitive.content)
        assertEquals("searches", usageAttrs["action"]!!["stringValue"]!!.jsonPrimitive.content)
        assertEquals("4", usageAttrs["count"]!!["intValue"]!!.jsonPrimitive.content)
        assertFalse("detail" in usageAttrs)
        assertEquals(
            "11111111-1111-4111-8111-111111111111",
            usageAttrs["event_id"]!!["stringValue"]!!.jsonPrimitive.content,
        )

        val lifecycleRecord = records.first {
            it["body"]!!.jsonObject["stringValue"]!!.jsonPrimitive.content == "perf_launch"
        }
        assertEquals("1700000000000000000", lifecycleRecord["timeUnixNano"]!!.jsonPrimitive.content)
        assertEquals("1700000005000000000", lifecycleRecord["observedTimeUnixNano"]!!.jsonPrimitive.content)
        val lifecycleAttrs = lifecycleRecord["attributes"]!!.jsonArray.associate { attr ->
            val obj = attr.jsonObject
            obj["key"]!!.jsonPrimitive.content to obj["value"]!!.jsonObject
        }
        assertEquals(event.eventId, lifecycleAttrs["event_id"]!!["stringValue"]!!.jsonPrimitive.content)
        assertEquals("512", lifecycleAttrs["duration_ms"]!!["intValue"]!!.jsonPrimitive.content)
    }

    @Test
    fun `includes usage detail attribute only when non-empty`() {
        val withDetail = TelemetryPendingCounterEntity(
            dayKey = "2026-12-26",
            action = "settings_pane_opened",
            detail = "privacy",
            count = 2,
        )
        val batches = TelemetryOtlpEncoder.encodeBatches(
            metadata = metadata,
            counters = listOf(withDetail),
            events = emptyList(),
            nowMs = 100L,
        )
        val record = Json.parseToJsonElement(batches.single().payloadJson)
            .jsonObject["resourceLogs"]!!.jsonArray.single().jsonObject["scopeLogs"]!!
            .jsonArray.single().jsonObject["logRecords"]!!.jsonArray.single().jsonObject
        val keys = record["attributes"]!!.jsonArray.map { it.jsonObject["key"]!!.jsonPrimitive.content }
        assertEquals(listOf("event_id", "day", "action", "detail", "count"), keys)
        val detail = record["attributes"]!!.jsonArray[3].jsonObject["value"]!!.jsonObject["stringValue"]!!
        assertEquals("privacy", detail.jsonPrimitive.content)
    }

    @Test
    fun `splits batches at 60 records and keeps every payload under 64 KB`() {
        val counters = (1..70).map { index ->
            TelemetryPendingCounterEntity(
                dayKey = "2026-12-26",
                action = "settings_pane_opened",
                detail = "pane_$index",
                count = index,
            )
        }
        val batches = TelemetryOtlpEncoder.encodeBatches(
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
            val records = Json.parseToJsonElement(batch.payloadJson)
                .jsonObject["resourceLogs"]!!.jsonArray.single().jsonObject["scopeLogs"]!!
                .jsonArray.single().jsonObject["logRecords"]!!.jsonArray
            assertEquals(batch.counters.size, records.size)
        }
    }

    @Test
    fun `empty queue produces no batches and event ids are unique per record`() {
        assertTrue(
            TelemetryOtlpEncoder.encodeBatches(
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
        val batch = TelemetryOtlpEncoder.encodeBatches(
            metadata = metadata,
            counters = emptyList(),
            events = events,
            nowMs = 100L,
        ).single()
        val ids = Json.parseToJsonElement(batch.payloadJson)
            .jsonObject["resourceLogs"]!!.jsonArray.single().jsonObject["scopeLogs"]!!
            .jsonArray.single().jsonObject["logRecords"]!!.jsonArray
            .map { record ->
                record.jsonObject["attributes"]!!.jsonArray.first().jsonObject["value"]!!
                    .jsonObject["stringValue"]!!.jsonPrimitive.content
            }
        assertEquals(3, ids.toSet().size)
    }
}
