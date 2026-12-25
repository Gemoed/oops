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
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.UUID

/**
 * Pure Kotlin OTLP/JSON log-document encoder for the anonymous telemetry catalog.
 *
 * Every generated record uses only allow-listed attribute keys and scalar OTLP `AnyValue`
 * shapes. Batches are split to at most 60 records and 64 KB of compact JSON.
 */
internal object TelemetryOtlpEncoder {
    const val MAX_RECORDS_PER_BATCH = 60
    const val MAX_PAYLOAD_BYTES = 65_536

    data class OtlpBatch(
        val payloadJson: String,
        val counters: List<TelemetryPendingCounterEntity>,
        val events: List<TelemetryPendingEventEntity>,
    )

    private data class PendingRecord(
        val json: JsonObject,
        val counter: TelemetryPendingCounterEntity? = null,
        val event: TelemetryPendingEventEntity? = null,
    )

    fun encodeBatches(
        metadata: TelemetryMetadata,
        counters: List<TelemetryPendingCounterEntity>,
        events: List<TelemetryPendingEventEntity>,
        nowMs: Long,
        eventIdFactory: () -> String = { UUID.randomUUID().toString() },
    ): List<OtlpBatch> {
        if (counters.isEmpty() && events.isEmpty()) return emptyList()
        val resourceAttributes = buildResourceAttributes(metadata)
        val observedNanos = nanosString(nowMs)
        val pending = buildList {
            counters.forEach { counter ->
                add(
                    PendingRecord(
                        json = buildUsageRecord(
                            counter = counter,
                            eventId = eventIdFactory(),
                            occurredAtMs = nowMs,
                            observedNanos = observedNanos,
                        ),
                        counter = counter,
                    ),
                )
            }
            events.forEach { event ->
                add(
                    PendingRecord(
                        json = buildLifecycleRecord(
                            event = event,
                            observedNanos = observedNanos,
                        ),
                        event = event,
                    ),
                )
            }
        }

        val batches = mutableListOf<OtlpBatch>()
        var current = mutableListOf<PendingRecord>()

        fun flush() {
            if (current.isEmpty()) return
            val document = buildDocument(resourceAttributes, current.map { it.json })
            batches += OtlpBatch(
                payloadJson = document.toString(),
                counters = current.mapNotNull { it.counter },
                events = current.mapNotNull { it.event },
            )
            current = mutableListOf()
        }

        for (record in pending) {
            if (current.size >= MAX_RECORDS_PER_BATCH) {
                flush()
            }
            val candidate = current + record
            val candidateJson = buildDocument(resourceAttributes, candidate.map { it.json }).toString()
            if (candidateJson.toByteArray(Charsets.UTF_8).size <= MAX_PAYLOAD_BYTES) {
                current = candidate.toMutableList()
            } else if (current.isNotEmpty()) {
                flush()
                val singleJson = buildDocument(resourceAttributes, listOf(record.json)).toString()
                if (singleJson.toByteArray(Charsets.UTF_8).size <= MAX_PAYLOAD_BYTES) {
                    current.add(record)
                }
            } else {
                // A single record must never exceed the payload cap with catalog-bounded
                // attributes; keep it in its own batch rather than silently dropping data.
                current.add(record)
                flush()
            }
        }
        flush()
        return batches
    }

    private fun buildResourceAttributes(metadata: TelemetryMetadata): JsonArray = buildJsonArray {
        add(otlpString("service.name", TelemetryEventCatalog.SERVICE_NAME))
        add(otlpString("distinct_id", metadata.installId))
        add(otlpString("\$session_id", metadata.sessionId))
        add(otlpString("app_version", metadata.appVersion))
        add(otlpInt("app_build", metadata.appBuild))
        add(otlpString("os_version", metadata.osVersion))
        add(otlpString("environment", metadata.environment.wireValue))
        add(otlpBool("\$process_person_profile", false))
        add(otlpBool("\$geoip_disable", true))
    }

    private fun buildUsageRecord(
        counter: TelemetryPendingCounterEntity,
        eventId: String,
        occurredAtMs: Long,
        observedNanos: String,
    ): JsonObject = buildJsonObject {
        put("timeUnixNano", nanosString(occurredAtMs))
        put("observedTimeUnixNano", observedNanos)
        put(
            "body",
            buildJsonObject {
                put("stringValue", TelemetryEventCatalog.EVENT_USAGE_COUNTS)
            },
        )
        putJsonArray("attributes") {
            add(otlpString("event_id", eventId))
            add(otlpString("day", counter.dayKey))
            add(otlpString("action", counter.action))
            if (counter.detail.isNotEmpty()) {
                add(otlpString("detail", counter.detail))
            }
            add(otlpInt("count", counter.count.toLong()))
        }
    }

    private fun buildLifecycleRecord(
        event: TelemetryPendingEventEntity,
        observedNanos: String,
    ): JsonObject = buildJsonObject {
        put("timeUnixNano", nanosString(event.occurredAtMs))
        put("observedTimeUnixNano", observedNanos)
        put(
            "body",
            buildJsonObject {
                put("stringValue", event.eventName)
            },
        )
        putJsonArray("attributes") {
            add(otlpString("event_id", event.eventId))
            val attributes = runCatching {
                Json.parseToJsonElement(event.attributesJson) as? JsonObject
            }.getOrNull().orEmpty()
            attributes.forEach { (key, value) ->
                add(otlpFromJsonPrimitive(key, value))
            }
        }
    }

    private fun buildDocument(
        resourceAttributes: JsonArray,
        records: List<JsonObject>,
    ): JsonObject = buildJsonObject {
        putJsonArray("resourceLogs") {
            add(
                buildJsonObject {
                    put(
                        "resource",
                        buildJsonObject {
                            put("attributes", resourceAttributes)
                        },
                    )
                    putJsonArray("scopeLogs") {
                        add(
                            buildJsonObject {
                                put(
                                    "scope",
                                    buildJsonObject {
                                        put("name", TelemetryEventCatalog.SCOPE_NAME)
                                        put("version", TelemetryEventCatalog.SCOPE_VERSION)
                                    },
                                )
                                put("logRecords", JsonArray(records))
                            },
                        )
                    }
                },
            )
        }
    }

    private fun otlpFromJsonPrimitive(
        key: String,
        value: JsonElement,
    ): JsonObject {
        val primitive = value as? JsonPrimitive
            ?: return otlpString(key, value.toString())
        if (primitive.isString) return otlpString(key, primitive.content)
        primitive.booleanOrNull?.let { boolValue -> return otlpBool(key, boolValue) }
        val numberValue = primitive.longOrNull
            ?: primitive.content.toLongOrNull()
            ?: 0L
        return otlpInt(key, numberValue)
    }

    private fun otlpString(
        key: String,
        value: String,
    ): JsonObject = buildJsonObject {
        put("key", key)
        put(
            "value",
            buildJsonObject {
                put("stringValue", value)
            },
        )
    }

    private fun otlpInt(
        key: String,
        value: Long,
    ): JsonObject = buildJsonObject {
        put("key", key)
        put(
            "value",
            buildJsonObject {
                put("intValue", value.toString())
            },
        )
    }

    private fun otlpBool(
        key: String,
        value: Boolean,
    ): JsonObject = buildJsonObject {
        put("key", key)
        put(
            "value",
            buildJsonObject {
                put("boolValue", value)
            },
        )
    }

    private fun nanosString(epochMs: Long): String {
        val nanos = java.math.BigInteger.valueOf(epochMs)
            .multiply(MILLION_NANOS_PER_MILLISECOND)
        return nanos.toString()
    }

    private val MILLION_NANOS_PER_MILLISECOND = java.math.BigInteger.valueOf(1_000_000L)
}
