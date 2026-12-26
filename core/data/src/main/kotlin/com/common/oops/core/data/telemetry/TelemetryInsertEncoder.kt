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
import com.common.oops.core.model.telemetry.TelemetryMetadata
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.util.UUID

/**
 * Pure Kotlin encoder for direct PostgREST inserts into `public.telemetry_events`.
 *
 * Produces arrays of column-shaped anonymous telemetry rows. Batches are split to at most
 * 60 records and 64 KB of compact JSON; the database enforces column sizes, allowed event
 * shapes, timestamps, and insert-only RLS.
 */
internal object TelemetryInsertEncoder {
    const val MAX_RECORDS_PER_BATCH = 60
    const val MAX_PAYLOAD_BYTES = 65_536

    data class Row(
        val json: JsonObject,
        val counter: TelemetryPendingCounterEntity? = null,
        val event: TelemetryPendingEventEntity? = null,
    )

    data class InsertBatch(
        val rows: List<Row>,
        val payloadJson: String,
    ) {
        val counters: List<TelemetryPendingCounterEntity>
            get() = rows.mapNotNull { it.counter }

        val events: List<TelemetryPendingEventEntity>
            get() = rows.mapNotNull { it.event }
    }

    fun encodeBatches(
        metadata: TelemetryMetadata,
        counters: List<TelemetryPendingCounterEntity>,
        events: List<TelemetryPendingEventEntity>,
        nowMs: Long,
        eventIdFactory: () -> String = { UUID.randomUUID().toString() },
    ): List<InsertBatch> {
        if (counters.isEmpty() && events.isEmpty()) return emptyList()
        val pending = buildList {
            counters.forEach { counter ->
                add(
                    Row(
                        json = buildRow(
                            metadata = metadata,
                            eventId = eventIdFactory(),
                            eventName = TelemetryEventCatalog.EVENT_USAGE_COUNTS,
                            occurredAtMs = nowMs,
                            attributes = buildJsonObject {
                                put("day", counter.dayKey)
                                put("action", counter.action)
                                if (counter.detail.isNotEmpty()) {
                                    put("detail", counter.detail)
                                }
                                put("count", counter.count)
                            },
                        ),
                        counter = counter,
                    ),
                )
            }
            events.forEach { event ->
                add(
                    Row(
                        json = buildRow(
                            metadata = metadata,
                            eventId = event.eventId,
                            eventName = event.eventName,
                            occurredAtMs = event.occurredAtMs,
                            attributes = parseAttributes(event.attributesJson),
                        ),
                        event = event,
                    ),
                )
            }
        }

        val batches = mutableListOf<InsertBatch>()
        var current = mutableListOf<Row>()

        fun flush() {
            if (current.isEmpty()) return
            batches += InsertBatch(
                rows = current,
                payloadJson = encodeRows(current),
            )
            current = mutableListOf()
        }

        for (row in pending) {
            if (current.size >= MAX_RECORDS_PER_BATCH) {
                flush()
            }
            val candidate = current + row
            val candidateJson = encodeRows(candidate)
            if (candidateJson.toByteArray(Charsets.UTF_8).size <= MAX_PAYLOAD_BYTES) {
                current = candidate.toMutableList()
            } else if (current.isNotEmpty()) {
                flush()
                val singleJson = encodeRows(listOf(row))
                if (singleJson.toByteArray(Charsets.UTF_8).size <= MAX_PAYLOAD_BYTES) {
                    current.add(row)
                }
            } else {
                // Keep an oversized single row for the server-side CHECK constraints to reject
                // instead of silently dropping recorded telemetry.
                current.add(row)
                flush()
            }
        }
        flush()
        return batches
    }

    fun encodeRows(rows: List<Row>): String = JsonArray(rows.map { it.json }).toString()

    private fun buildRow(
        metadata: TelemetryMetadata,
        eventId: String,
        eventName: String,
        occurredAtMs: Long,
        attributes: JsonObject,
    ): JsonObject = buildJsonObject {
        put("event_id", eventId)
        put("install_id", metadata.installId)
        put("session_id", metadata.sessionId)
        put("event_name", eventName)
        put("environment", metadata.environment.wireValue)
        put("occurred_at", Instant.ofEpochMilli(occurredAtMs).toString())
        put("app_version", metadata.appVersion)
        put("app_build", metadata.appBuild)
        put("os_version", metadata.osVersion)
        put("attributes", attributes)
    }

    private fun parseAttributes(attributesJson: String): JsonObject {
        val element = runCatching { Json.parseToJsonElement(attributesJson) }.getOrNull()
        return element as? JsonObject ?: JsonObject(emptyMap())
    }
}
