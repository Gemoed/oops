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

import com.common.oops.core.database.dao.TelemetryDao
import com.common.oops.core.database.model.TelemetryPendingCounterEntity
import com.common.oops.core.database.model.TelemetryPendingEventEntity
import com.common.oops.core.datastore.TelemetryPreferencesDataSource
import com.common.oops.core.datastore.TelemetryUpdatePreferences
import com.common.oops.core.datastore.test.InMemoryDataStore
import com.common.oops.core.model.runtime.TelemetryEnvironment
import com.common.oops.core.model.runtime.TelemetryRuntimeConfig
import com.common.oops.core.model.telemetry.TelemetryChangeSource
import com.common.oops.core.model.telemetry.TelemetryExitKind
import com.common.oops.core.model.telemetry.TelemetryMetric
import com.common.oops.core.model.telemetry.TelemetryRecorder
import com.common.oops.core.model.telemetry.TelemetrySessionOutcome
import com.common.oops.core.network.TelemetryIngestClient
import com.common.oops.core.testing.LocalHttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TelemetryRepositoryImplTest {

    private class FakeTelemetryDao : TelemetryDao {
        private val counters = linkedMapOf<Triple<String, String, String>, TelemetryPendingCounterEntity>()
        private val events = linkedMapOf<String, TelemetryPendingEventEntity>()

        override suspend fun insertCounterIgnore(entity: TelemetryPendingCounterEntity) {
            val key = Triple(entity.dayKey, entity.action, entity.detail)
            if (key !in counters) counters[key] = entity
        }

        override suspend fun incrementExistingCounter(dayKey: String, action: String, detail: String) {
            val key = Triple(dayKey, action, detail)
            val current = counters[key] ?: return
            counters[key] = current.copy(count = current.count + 1)
        }

        override suspend fun insertEvent(entity: TelemetryPendingEventEntity) {
            if (entity.eventId !in events) events[entity.eventId] = entity
        }

        override suspend fun snapshotCounters(): List<TelemetryPendingCounterEntity> = counters.values.sortedWith(compareBy({ it.dayKey }, { it.action }, { it.detail }))

        override suspend fun snapshotEvents(limit: Int): List<TelemetryPendingEventEntity> = events.values.sortedWith(compareBy({ it.occurredAtMs }, { it.eventId })).take(limit)

        override suspend fun getCounter(dayKey: String, action: String, detail: String): TelemetryPendingCounterEntity? = counters[Triple(dayKey, action, detail)]

        override suspend fun updateCounterCount(dayKey: String, action: String, detail: String, count: Int) {
            val key = Triple(dayKey, action, detail)
            val current = counters[key] ?: return
            counters[key] = current.copy(count = count)
        }

        override suspend fun deleteCounter(dayKey: String, action: String, detail: String) {
            counters.remove(Triple(dayKey, action, detail))
        }

        override suspend fun deleteEvents(ids: List<String>) {
            ids.forEach { events.remove(it) }
        }

        override suspend fun pruneEventsBefore(cutoffEpochMs: Long) {
            events.values.removeAll { it.occurredAtMs < cutoffEpochMs }
        }

        override suspend fun pruneCountersBefore(cutoffDayKey: String) {
            counters.entries.removeAll { it.key.first < cutoffDayKey }
        }

        override suspend fun enforceCounterLimit(maxCounters: Int) {
            val keep = counters.values
                .sortedWith(
                    compareByDescending<TelemetryPendingCounterEntity> { it.dayKey }
                        .thenByDescending { it.action }
                        .thenByDescending { it.detail },
                )
                .take(maxCounters)
                .map { Triple(it.dayKey, it.action, it.detail) }
                .toSet()
            counters.keys.retainAll(keep)
        }

        override suspend fun enforceEventLimit(maxEvents: Int) {
            events.values.sortedWith(
                compareByDescending<TelemetryPendingEventEntity> { it.occurredAtMs }
                    .thenByDescending { it.eventId },
            )
                .drop(maxEvents)
                .forEach { events.remove(it.eventId) }
        }

        override suspend fun clearCounters() {
            counters.clear()
        }

        override suspend fun clearEvents() {
            events.clear()
        }

        override suspend fun countCounters(): Int = counters.size

        override suspend fun countEvents(): Int = events.size

        fun seedCounter(entity: TelemetryPendingCounterEntity) {
            counters[Triple(entity.dayKey, entity.action, entity.detail)] = entity
        }

        fun seedEvent(entity: TelemetryPendingEventEntity) {
            events[entity.eventId] = entity
        }
    }

    private class RecordingRecorder : TelemetryRecorder {
        val calls = mutableListOf<String>()
        val exitKinds = mutableListOf<TelemetryExitKind>()
        val launchOutcomes = mutableListOf<TelemetrySessionOutcome>()
        val perfDurations = mutableListOf<Long>()

        override fun recordUsage(metric: TelemetryMetric) {
            calls += "usage:$metric"
        }

        override fun recordLaunch(previousSession: TelemetrySessionOutcome) {
            launchOutcomes += previousSession
            calls += "launch:${previousSession.wireValue}"
        }

        override fun recordLaunchPerf(durationMs: Long) {
            perfDurations += durationMs
            calls += "perf:$durationMs"
        }

        override fun recordExit(kind: TelemetryExitKind, sessionDurationMs: Long) {
            exitKinds += kind
            calls += "exit:$kind:$sessionDurationMs"
        }

        override fun recordPreferenceChanged(enabled: Boolean, source: TelemetryChangeSource) {
            calls += "pref:$enabled:${source.wireValue}"
        }
    }

    private class TestHarness(
        server: LocalHttpServer,
        runtimeEnabled: Boolean = true,
        now: Long = 1_800_000_000_000L,
    ) {
        val dao = FakeTelemetryDao()
        val preferencesStore = InMemoryDataStore(TelemetryUpdatePreferences.getDefaultInstance())
        val preferences = TelemetryPreferencesDataSource(preferencesStore)
        val runtimeConfig = TelemetryRuntimeConfig(
            enabled = runtimeEnabled,
            endpointUrl = server.baseUrl,
            apiKey = "test-key",
            environment = TelemetryEnvironment.TEST,
            appVersion = "0.1.0",
            appBuild = 1L,
            osVersion = "15 (API 35)",
        )
        var nowMs: Long = now

        fun makeRepository(
            scope: CoroutineScope,
            dispatcher: kotlinx.coroutines.CoroutineDispatcher,
        ): TelemetryRepositoryImpl {
            val repo = TelemetryRepositoryImpl(
                runtimeConfig = runtimeConfig,
                preferences = preferences,
                telemetryDao = dao,
                ingestClient = TelemetryIngestClient(OkHttpClient(), dispatcher),
                appScope = scope,
                ioDispatcher = dispatcher,
            )
            repo.clock = { nowMs }
            repo.localDayProvider = { "2026-12-26" }
            return repo
        }
    }

    @Test
    fun `disabled runtime config performs zero recording and zero network calls`() = runTest {
        LocalHttpServer { LocalHttpServer.HttpResponse(200, """{"accepted":0,"duplicates":0}""") }.use { server ->
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val harness = TestHarness(server, runtimeEnabled = false)
            val repository = harness.makeRepository(scope, dispatcher)

            repository.recordUsage(TelemetryMetric.TabsOpened)
            repository.recordLaunch(TelemetrySessionOutcome.CLEAN)
            repository.recordPreferenceChanged(true, TelemetryChangeSource.SETTINGS)
            repository.flush()
            advanceUntilIdle()

            assertEquals(0, harness.dao.countCounters())
            assertEquals(0, harness.dao.countEvents())
            assertEquals(0, server.requestCount)
            assertFalse(repository.isUploadActive())
        }
    }

    @Test
    fun `toggling off clears queue and blocks recording while toggling on emits preference event with source`() = runTest {
        LocalHttpServer { LocalHttpServer.HttpResponse(200, """{"accepted":1,"duplicates":0}""") }.use { server ->
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val harness = TestHarness(server)
            val repository = harness.makeRepository(scope, dispatcher)

            repository.recordUsage(TelemetryMetric.TabsOpened)
            advanceUntilIdle()
            assertEquals(1, harness.dao.countCounters())

            repository.setSharingEnabled(false, TelemetryChangeSource.SETTINGS)
            advanceUntilIdle()
            assertEquals(0, harness.dao.countCounters())
            assertEquals(0, harness.dao.countEvents())
            assertEquals(0, server.requestCount)
            assertFalse(repository.sharingEnabled.first())

            repository.recordUsage(TelemetryMetric.Searches)
            repository.flush()
            advanceUntilIdle()
            assertEquals(0, harness.dao.countCounters())
            assertEquals(0, server.requestCount)

            repository.setSharingEnabled(true, TelemetryChangeSource.SETTINGS)
            advanceUntilIdle()
            val event = harness.dao.snapshotEvents().single()
            assertEquals("telemetry_preference_toggled", event.eventName)
            assertEquals("""{"enabled":true,"source":"settings"}""", event.attributesJson)
            assertTrue(repository.sharingEnabled.first())

            repository.flush()
            advanceUntilIdle()
            assertEquals(1, server.requestCount)
            assertEquals(0, harness.dao.countEvents())
            val request = server.requests.single()
            assertEquals("POST", request.method)
            assertEquals("/rest/v1/telemetry_events", request.path)
            assertEquals("test-key", request.headers["apikey"])
            assertEquals("Bearer test-key", request.headers["authorization"])
            assertEquals("return=minimal", request.headers["prefer"])
            assertEquals("Oops-Android/0.1.0", request.headers["user-agent"])
            val rows = Json.parseToJsonElement(request.body).jsonArray
            assertEquals(1, rows.size)
            val row = rows.single().jsonObject
            assertEquals("telemetry_preference_toggled", row.getValue("event_name").jsonPrimitive.content)
            val attrs = row.getValue("attributes").jsonObject
            assertTrue(attrs.getValue("enabled").jsonPrimitive.content.toBoolean())
            assertEquals("settings", attrs.getValue("source").jsonPrimitive.content)
        }
    }

    @Test
    fun `successful flush sends direct insert rows and deletes exact sent snapshot`() = runTest {
        LocalHttpServer { LocalHttpServer.HttpResponse(201, "") }.use { server ->
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val harness = TestHarness(server)
            val repository = harness.makeRepository(scope, dispatcher)

            repository.recordUsage(TelemetryMetric.Searches)
            repository.recordUsage(TelemetryMetric.Searches)
            repository.recordUsage(TelemetryMetric.SettingsPaneOpened(com.common.oops.core.model.telemetry.SettingsPane.PRIVACY))
            repository.recordLaunch(TelemetrySessionOutcome.CLEAN)
            advanceUntilIdle()
            assertEquals(2, harness.dao.countCounters())
            assertEquals(1, harness.dao.countEvents())

            repository.flush()
            advanceUntilIdle()

            assertEquals(1, server.requestCount)
            assertEquals(0, harness.dao.countCounters())
            assertEquals(0, harness.dao.countEvents())
            val state = harness.preferences.readSessionState()
            assertEquals(0L, state.backoffMs)
            val requestBody = server.requests.single().body
            val rows = Json.parseToJsonElement(requestBody).jsonArray
            assertEquals(3, rows.size)
            assertEquals(
                setOf("usage_counts", "app_launched"),
                rows.map { it.jsonObject.getValue("event_name").jsonPrimitive.content }.toSet(),
            )
            for (row in rows) {
                val obj = row.jsonObject
                assertEquals("test", obj.getValue("environment").jsonPrimitive.content)
                assertTrue(obj.getValue("event_id").jsonPrimitive.content.isNotBlank())
                assertTrue(obj.getValue("install_id").jsonPrimitive.content.isNotBlank())
                assertTrue(obj.getValue("session_id").jsonPrimitive.content.isNotBlank())
                assertTrue(obj.getValue("occurred_at").jsonPrimitive.content.isNotBlank())
                assertEquals(10, obj.size)
            }
        }
    }

    @Test
    fun `conflicting batch resolves rows individually and keeps new events`() = runTest {
        var requestCount = 0
        LocalHttpServer { request ->
            requestCount += 1
            val rows = Json.parseToJsonElement(request.body).jsonArray
            if (rows.size > 1) {
                LocalHttpServer.HttpResponse(409, """{"code":"23505"}""")
            } else if (requestCount == 2) {
                LocalHttpServer.HttpResponse(201, "")
            } else {
                LocalHttpServer.HttpResponse(409, """{"code":"23505"}""")
            }
        }.use { server ->
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val harness = TestHarness(server)
            val repository = harness.makeRepository(scope, dispatcher)

            repository.recordLaunch(TelemetrySessionOutcome.CLEAN)
            repository.recordLaunchPerf(120L)
            advanceUntilIdle()
            assertEquals(2, harness.dao.countEvents())

            repository.flush()
            advanceUntilIdle()

            assertEquals(3, requestCount)
            assertEquals(0, harness.dao.countEvents())
            assertEquals(0, harness.dao.countCounters())
            assertEquals(0L, harness.preferences.readSessionState().backoffMs)
        }
    }

    @Test
    fun `failed flush keeps queue and applies bounded exponential backoff until success`() = runTest {
        var fail = true
        LocalHttpServer {
            if (fail) {
                LocalHttpServer.HttpResponse(500, "error")
            } else {
                LocalHttpServer.HttpResponse(200, """{"accepted":1,"duplicates":0}""")
            }
        }.use { server ->
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val harness = TestHarness(server)
            val repository = harness.makeRepository(scope, dispatcher)

            repository.recordUsage(TelemetryMetric.Searches)
            repository.flush()
            advanceUntilIdle()

            assertEquals(1, server.requestCount)
            assertEquals(1, harness.dao.countCounters())
            var state = harness.preferences.readSessionState()
            assertEquals(TelemetryRepositoryImpl.INITIAL_BACKOFF_MS, state.backoffMs)
            assertEquals(harness.nowMs, state.lastFlushAttemptMs)

            // Within backoff window: no new request.
            repository.flush()
            advanceUntilIdle()
            assertEquals(1, server.requestCount)

            // Subsequent failures double the backoff up to the 1 hour cap.
            var expectedBackoff = TelemetryRepositoryImpl.INITIAL_BACKOFF_MS
            repeat(10) {
                harness.nowMs += expectedBackoff
                repoFlush(repository)
                advanceUntilIdle()
                expectedBackoff = minOf(expectedBackoff * 2L, TelemetryRepositoryImpl.MAX_BACKOFF_MS)
                state = harness.preferences.readSessionState()
                assertEquals(expectedBackoff, state.backoffMs)
            }
            assertEquals(TelemetryRepositoryImpl.MAX_BACKOFF_MS, state.backoffMs)
            assertTrue(server.requestCount >= 2)
            assertEquals(1, harness.dao.countCounters())

            // Successful retry clears queue and resets backoff.
            fail = false
            harness.nowMs += TelemetryRepositoryImpl.MAX_BACKOFF_MS
            repository.flush()
            advanceUntilIdle()
            assertEquals(0, harness.dao.countCounters())
            assertEquals(0L, harness.preferences.readSessionState().backoffMs)
        }
    }

    @Test
    fun `recording prunes events and counters older than seven days`() = runTest {
        LocalHttpServer { LocalHttpServer.HttpResponse(200, "{}") }.use { server ->
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val harness = TestHarness(server)
            val repository = harness.makeRepository(scope, dispatcher)

            harness.dao.seedCounter(
                TelemetryPendingCounterEntity("2020-01-01", "searches", "", 5),
            )
            harness.dao.seedEvent(
                TelemetryPendingEventEntity(
                    eventId = "old",
                    eventName = "app_launched",
                    occurredAtMs = harness.nowMs - 8L * 24L * 60L * 60L * 1000L,
                    attributesJson = """{"previous_session":"clean"}""",
                ),
            )

            repository.recordUsage(TelemetryMetric.TabsOpened)
            repository.recordLaunch(TelemetrySessionOutcome.CLEAN)
            advanceUntilIdle()

            val counters = harness.dao.snapshotCounters()
            assertEquals(1, counters.size)
            assertEquals("2026-12-26", counters.single().dayKey)
            assertEquals("tabs_opened", counters.single().action)
            val events = harness.dao.snapshotEvents()
            assertEquals(1, events.size)
            assertEquals("app_launched", events.single().eventName)
        }
    }

    @Test
    fun `session tracker reports clean and unclean launches with eviction and crash classification`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val preferences = TelemetryPreferencesDataSource(
            InMemoryDataStore(TelemetryUpdatePreferences.getDefaultInstance()),
        )
        val recorder = RecordingRecorder()
        val tracker = TelemetrySessionTracker(preferences, recorder, scope)
        var now = 1_000L
        tracker.clock = { now }

        tracker.onMainProcessStarted()
        assertEquals(listOf(TelemetrySessionOutcome.CLEAN), recorder.launchOutcomes)
        assertTrue(recorder.exitKinds.isEmpty())
        var state = preferences.readSessionState()
        assertEquals(1_000L, state.openSessionStartedAtMs)
        assertFalse(state.openSessionBackgrounded)

        // Backgrounded process is evicted on next launch.
        now = 1_500L
        tracker.onBackgrounded()
        advanceUntilIdle()
        assertTrue(preferences.readSessionState().openSessionBackgrounded)
        now = 2_500L
        tracker.onMainProcessStarted()
        assertEquals(listOf(TelemetryExitKind.BACKGROUND_EVICTED), recorder.exitKinds)
        assertEquals(listOf(TelemetrySessionOutcome.CLEAN, TelemetrySessionOutcome.UNCLEAN), recorder.launchOutcomes)
        state = preferences.readSessionState()
        assertEquals(2_500L, state.openSessionStartedAtMs)
        assertFalse(state.openSessionBackgrounded)

        // Foreground process without clean close is classified as a crash.
        now = 4_000L
        tracker.onMainProcessStarted()
        assertEquals(
            listOf(TelemetryExitKind.BACKGROUND_EVICTED, TelemetryExitKind.CRASHED),
            recorder.exitKinds,
        )
        assertEquals(
            listOf(TelemetrySessionOutcome.CLEAN, TelemetrySessionOutcome.UNCLEAN, TelemetrySessionOutcome.UNCLEAN),
            recorder.launchOutcomes,
        )

        tracker.recordFirstFrame(120L)
        tracker.recordFirstFrame(999L)
        assertEquals(listOf(120L), recorder.perfDurations)
    }

    private suspend fun repoFlush(repository: TelemetryRepositoryImpl) {
        repository.flush()
    }
}
