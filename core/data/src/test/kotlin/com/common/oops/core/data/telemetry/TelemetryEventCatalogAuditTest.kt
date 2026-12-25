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
import com.common.oops.core.model.telemetry.ProtectionSetting
import com.common.oops.core.model.telemetry.SettingsPane
import com.common.oops.core.model.telemetry.TelemetryMetadata
import com.common.oops.core.model.telemetry.TelemetryMetric
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TelemetryEventCatalogAuditTest {

    private val metadata = TelemetryMetadata(
        installId = "3f8c2e0a-6c9d-4a4d-9a4e-1b5a55f5d8aa",
        sessionId = "a2d4b0c1-5e3f-4a7d-8c2b-9f0e6d3a1b2c",
        appVersion = "0.1.0",
        appBuild = 1L,
        osVersion = "15 (API 35)",
        environment = TelemetryEnvironment.TEST,
    )

    private fun allMetrics(): List<TelemetryMetric> = buildList {
        add(TelemetryMetric.TabsOpened)
        add(TelemetryMetric.FaviconsSkipped)
        add(TelemetryMetric.Searches)
        add(TelemetryMetric.ArchiveOpened)
        SettingsPane.entries.forEach { add(TelemetryMetric.SettingsPaneOpened(it)) }
        add(TelemetryMetric.FindInPageOpened)
        add(TelemetryMetric.DownloadsSaved)
        add(TelemetryMetric.DownloadsFailed)
        add(TelemetryMetric.DownloadsCancelled)
        add(TelemetryMetric.ClearBrowsingData)
        add(TelemetryMetric.PullToRefreshTimeout)
        add(TelemetryMetric.OnboardingCompleted)
        ProtectionSetting.entries.forEach { add(TelemetryMetric.ProtectionSettingChanged(it)) }
    }

    @Test
    fun `every telemetry metric maps to a catalog entry with a precedent citation`() {
        val metrics = allMetrics()
        assertTrue(metrics.size >= 25)
        for (metric in metrics) {
            val spec = TelemetryEventCatalog.usageActionFor(metric)
            assertTrue(spec.action in TelemetryEventCatalog.usageActions, "Missing action ${spec.action}")
            assertTrue(spec.precedent.isNotBlank(), "Missing precedent for ${spec.action}")
            when (metric) {
                is TelemetryMetric.SettingsPaneOpened -> {
                    assertEquals("settings_pane_opened", spec.action)
                    assertEquals(metric.pane.wireValue, spec.detail)
                    assertTrue(TelemetryEventCatalog.allowsUsageDetail(spec.action, spec.detail.orEmpty()))
                }

                is TelemetryMetric.ProtectionSettingChanged -> {
                    assertEquals("protection_setting_changed", spec.action)
                    assertEquals(metric.setting.wireValue, spec.detail)
                    assertTrue(TelemetryEventCatalog.allowsUsageDetail(spec.action, spec.detail.orEmpty()))
                }

                else -> assertTrue(spec.detail == null, "Unexpected detail for ${metric::class.simpleName}")
            }
        }
    }

    @Test
    fun `every lifecycle event has a catalog entry and precedent with allow-listed attributes`() {
        val expectedEvents = setOf(
            TelemetryEventCatalog.EVENT_TELEMETRY_PREFERENCE_TOGGLED,
            TelemetryEventCatalog.EVENT_APP_LAUNCHED,
            TelemetryEventCatalog.EVENT_PERF_LAUNCH,
            TelemetryEventCatalog.EVENT_APP_CRASHED,
            TelemetryEventCatalog.EVENT_APP_BACKGROUND_EVICTED,
            TelemetryEventCatalog.EVENT_USAGE_COUNTS,
        )
        assertEquals(expectedEvents, TelemetryEventCatalog.lifecycleEvents.keys + TelemetryEventCatalog.EVENT_USAGE_COUNTS)
        for (eventName in expectedEvents) {
            val spec = assertNotNull(TelemetryEventCatalog.eventSpec(eventName))
            assertTrue(spec.precedent.isNotBlank())
            assertEquals(eventName, spec.eventName)
            val keys = TelemetryEventCatalog.allowedAttributeKeys(eventName)
            assertTrue(keys.isNotEmpty())
            assertTrue("event_id" !in keys)
        }
    }

    @Test
    fun `encoded output for every catalog event contains only allow-listed attribute keys and no content fields`() {
        val counters = allMetrics().mapIndexed { index, metric ->
            val spec = TelemetryEventCatalog.usageActionFor(metric)
            TelemetryPendingCounterEntity(
                dayKey = "2026-12-26",
                action = spec.action,
                detail = spec.detail.orEmpty(),
                count = index + 1,
            )
        }
        val events = listOf(
            TelemetryPendingEventEntity(
                eventId = "11111111-1111-4111-8111-111111111111",
                eventName = "telemetry_preference_toggled",
                occurredAtMs = 1_000L,
                attributesJson = """{"enabled":true,"source":"settings"}""",
            ),
            TelemetryPendingEventEntity(
                eventId = "22222222-2222-4222-8222-222222222222",
                eventName = "app_launched",
                occurredAtMs = 1_001L,
                attributesJson = """{"previous_session":"clean"}""",
            ),
            TelemetryPendingEventEntity(
                eventId = "33333333-3333-4333-8333-333333333333",
                eventName = "perf_launch",
                occurredAtMs = 1_002L,
                attributesJson = """{"duration_ms":420}""",
            ),
            TelemetryPendingEventEntity(
                eventId = "44444444-4444-4444-8444-444444444444",
                eventName = "app_crashed",
                occurredAtMs = 1_003L,
                attributesJson = """{"session_duration_ms":50}""",
            ),
            TelemetryPendingEventEntity(
                eventId = "55555555-5555-4555-8555-555555555555",
                eventName = "app_background_evicted",
                occurredAtMs = 1_004L,
                attributesJson = """{"session_duration_ms":60}""",
            ),
        )
        val batches = TelemetryOtlpEncoder.encodeBatches(
            metadata = metadata,
            counters = counters,
            events = events,
            nowMs = 10_000L,
            eventIdFactory = { "66666666-6666-4666-8666-666666666666" },
        )
        val seenEvents = mutableSetOf<String>()
        for (batch in batches) {
            val document = Json.parseToJsonElement(batch.payloadJson).jsonObject
            val resourceLogs = document["resourceLogs"]!!.jsonArray
            for (resourceLog in resourceLogs) {
                val resourceAttrs = resourceLog.jsonObject["resource"]!!.jsonObject["attributes"]!!.jsonArray
                val resourceKeys = resourceAttrs.map { it.jsonObject["key"]!!.jsonPrimitive.content }
                assertEquals(TelemetryEventCatalog.RESOURCE_ATTRIBUTE_KEYS, resourceKeys)
                val scopeLogs = resourceLog.jsonObject["scopeLogs"]!!.jsonArray
                for (scopeLog in scopeLogs) {
                    for (record in scopeLog.jsonObject["logRecords"]!!.jsonArray) {
                        val recordObject = record.jsonObject
                        val eventName = recordObject["body"]!!.jsonObject["stringValue"]!!.jsonPrimitive.content
                        seenEvents += eventName
                        val allowed = TelemetryEventCatalog.allowedAttributeKeys(eventName) + "event_id"
                        val attrKeys = recordObject["attributes"]!!.jsonArray.map {
                            it.jsonObject["key"]!!.jsonPrimitive.content
                        }
                        for (key in attrKeys) {
                            assertTrue(key in allowed, "Unexpected attribute $key on $eventName")
                        }
                        assertTrue("event_id" in attrKeys)
                        assertFalse(eventName.startsWith("http"))
                    }
                }
            }
        }
        assertEquals(
            expected = setOf(
                TelemetryEventCatalog.EVENT_USAGE_COUNTS,
                TelemetryEventCatalog.EVENT_TELEMETRY_PREFERENCE_TOGGLED,
                TelemetryEventCatalog.EVENT_APP_LAUNCHED,
                TelemetryEventCatalog.EVENT_PERF_LAUNCH,
                TelemetryEventCatalog.EVENT_APP_CRASHED,
                TelemetryEventCatalog.EVENT_APP_BACKGROUND_EVICTED,
            ),
            actual = seenEvents,
        )
    }

    @Test
    fun `catalog excludes forbidden content field names`() {
        val forbidden = listOf(
            "url",
            "title",
            "query",
            "filename",
            "file_name",
            "path",
            "private",
            "is_private",
            "password",
            "clipboard",
            "email",
            "phone",
            "device_id",
            "android_id",
            "advertising_id",
        )
        val allAllowedKeys = buildSet {
            addAll(TelemetryEventCatalog.RESOURCE_ATTRIBUTE_KEYS)
            for (event in TelemetryEventCatalog.lifecycleEvents.keys) {
                addAll(TelemetryEventCatalog.allowedAttributeKeys(event))
            }
            addAll(TelemetryEventCatalog.allowedAttributeKeys(TelemetryEventCatalog.EVENT_USAGE_COUNTS))
            add("event_id")
        }
        for (key in allAllowedKeys) {
            assertFalse(key.lowercase() in forbidden, "Forbidden telemetry attribute key: $key")
        }
    }
}
