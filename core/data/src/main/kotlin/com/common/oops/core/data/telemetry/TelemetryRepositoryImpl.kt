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

import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.database.dao.TelemetryDao
import com.common.oops.core.database.model.TelemetryPendingEventEntity
import com.common.oops.core.datastore.TelemetryPreferencesDataSource
import com.common.oops.core.model.runtime.TelemetryRuntimeConfig
import com.common.oops.core.model.telemetry.TelemetryChangeSource
import com.common.oops.core.model.telemetry.TelemetryExitKind
import com.common.oops.core.model.telemetry.TelemetryMetadata
import com.common.oops.core.model.telemetry.TelemetryMetric
import com.common.oops.core.model.telemetry.TelemetryPreference
import com.common.oops.core.model.telemetry.TelemetryRecorder
import com.common.oops.core.model.telemetry.TelemetrySessionOutcome
import com.common.oops.core.network.TelemetryIngestClient
import com.common.oops.core.network.TelemetryInsertResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Default telemetry repository and recorder implementation.
 *
 * All recording, persistence and upload work runs on the IO dispatcher in [appScope]; disabled
 * telemetry, non-official builds, and failures are silent no-ops/retries.
 */
@Singleton
class TelemetryRepositoryImpl @Inject constructor(
    private val runtimeConfig: TelemetryRuntimeConfig,
    private val preferences: TelemetryPreferencesDataSource,
    private val telemetryDao: TelemetryDao,
    private val ingestClient: TelemetryIngestClient,
    @ApplicationScope private val appScope: CoroutineScope,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : TelemetryRepository,
    TelemetryRecorder {

    internal var clock: () -> Long = System::currentTimeMillis
    internal var localDayProvider: (Long) -> String = { epochMs ->
        LocalDate.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault()).toString()
    }

    private val preferenceState = preferences.preference
        .stateIn(
            scope = appScope,
            started = SharingStarted.Eagerly,
            initialValue = TelemetryPreference(),
        )

    override val sharingEnabled: Flow<Boolean> = preferenceState
        .map { it.enabled }
        .distinctUntilChanged()

    private val _pendingWorkSignal = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val pendingWorkSignal: Flow<Unit> = _pendingWorkSignal

    private val flushMutex = Mutex()
    private val fallbackSessionId: String = UUID.randomUUID().toString()

    override suspend fun setSharingEnabled(
        enabled: Boolean,
        source: TelemetryChangeSource,
    ) {
        runCatching {
            preferences.setSharingEnabled(enabled, source)
            if (!enabled) {
                withContext(ioDispatcher) { telemetryDao.clearAll() }
                preferences.resetUploadBackoff()
            } else if (runtimeConfig.enabled) {
                recordPreferenceChanged(enabled = true, source = source)
            }
        }
    }

    override suspend fun flush() {
        if (!runtimeConfig.enabled || runtimeConfig.endpointUrl.isBlank() || runtimeConfig.apiKey.isBlank()) {
            return
        }
        flushMutex.withLock {
            if (!preferences.preference.first().enabled) return
            val now = clock()
            val state = preferences.readSessionState()
            val previousBackoff = state.backoffMs ?: 0L
            val lastAttemptMs = state.lastFlushAttemptMs
            if (lastAttemptMs != null && previousBackoff > 0L && now - lastAttemptMs < previousBackoff) {
                return
            }

            runCatching { withContext(ioDispatcher) { pruneQueue(now) } }

            val counters = withContext(ioDispatcher) { telemetryDao.snapshotCounters() }
            val events = withContext(ioDispatcher) {
                telemetryDao.snapshotEvents(TelemetryDao.MAX_PENDING_EVENTS)
            }
            if (counters.isEmpty() && events.isEmpty()) {
                preferences.resetUploadBackoff()
                return
            }

            val installId = preferences.ensureInstallId()
            val sessionId = preferences.readSessionState().openSessionId
                ?.takeIf { it.isNotBlank() }
                ?: fallbackSessionId
            val metadata = TelemetryMetadata(
                installId = installId,
                sessionId = sessionId,
                appVersion = runtimeConfig.appVersion,
                appBuild = runtimeConfig.appBuild,
                osVersion = runtimeConfig.osVersion,
                environment = runtimeConfig.environment,
            )
            val batches = runCatching {
                TelemetryInsertEncoder.encodeBatches(
                    metadata = metadata,
                    counters = counters,
                    events = events,
                    nowMs = now,
                )
            }.getOrElse {
                preferences.setUploadBackoff(now, INITIAL_BACKOFF_MS)
                return
            }

            var failed = false
            for (batch in batches) {
                if (!preferences.preference.first().enabled) break
                val delivered = mutableListOf<TelemetryInsertEncoder.Row>()
                var batchFailed = false
                val primaryResult = ingestClient.insert(
                    baseUrl = runtimeConfig.endpointUrl,
                    apiKey = runtimeConfig.apiKey,
                    rowsJson = batch.payloadJson,
                    userAgent = "Oops-Android/${runtimeConfig.appVersion}",
                )
                when (primaryResult) {
                    TelemetryInsertResult.SUCCESS -> delivered += batch.rows

                    TelemetryInsertResult.FAILURE -> batchFailed = true

                    TelemetryInsertResult.CONFLICT -> {
                        if (batch.rows.size == 1) {
                            // The only row is already stored; treat the duplicate as delivered.
                            delivered += batch.rows
                        } else {
                            // Mixed duplicate/new rows: insert one-by-one so new rows are kept.
                            for (row in batch.rows) {
                                val rowResult = ingestClient.insert(
                                    baseUrl = runtimeConfig.endpointUrl,
                                    apiKey = runtimeConfig.apiKey,
                                    rowsJson = TelemetryInsertEncoder.encodeRows(listOf(row)),
                                    userAgent = "Oops-Android/${runtimeConfig.appVersion}",
                                )
                                when (rowResult) {
                                    TelemetryInsertResult.SUCCESS,
                                    TelemetryInsertResult.CONFLICT,
                                    -> delivered += row

                                    TelemetryInsertResult.FAILURE -> {
                                        batchFailed = true
                                        break
                                    }
                                }
                            }
                        }
                    }
                }
                if (delivered.isNotEmpty()) {
                    runCatching {
                        withContext(ioDispatcher) {
                            val deliveredCounters = delivered.mapNotNull { it.counter }
                            if (deliveredCounters.isNotEmpty()) {
                                telemetryDao.deleteCounters(deliveredCounters)
                            }
                            val deliveredEvents = delivered.mapNotNull { it.event }
                            if (deliveredEvents.isNotEmpty()) {
                                telemetryDao.deleteEvents(deliveredEvents.map { it.eventId })
                            }
                        }
                    }
                }
                if (batchFailed) {
                    failed = true
                    break
                }
            }

            if (failed) {
                val nextBackoff = if (previousBackoff <= 0L) {
                    INITIAL_BACKOFF_MS
                } else {
                    minOf(previousBackoff * 2L, MAX_BACKOFF_MS)
                }
                preferences.setUploadBackoff(now, nextBackoff)
            } else {
                preferences.setUploadBackoff(now, 0L)
            }
        }
    }

    override suspend fun clearQueue() {
        runCatching {
            withContext(ioDispatcher) { telemetryDao.clearAll() }
            preferences.resetUploadBackoff()
        }
    }

    override fun requestFlush() {
        if (!runtimeConfig.enabled) return
        appScope.launch { flush() }
    }

    override suspend fun isUploadActive(): Boolean = runtimeConfig.enabled && preferences.preference.first().enabled

    override suspend fun nextRetryDelayMs(): Long? {
        if (!isUploadActive()) return null
        val state = preferences.readSessionState()
        val backoffMs = state.backoffMs ?: 0L
        if (backoffMs <= 0L) return null
        val lastAttemptMs = state.lastFlushAttemptMs ?: return 0L
        val elapsed = (clock() - lastAttemptMs).coerceAtLeast(0L)
        return (backoffMs - elapsed).coerceAtLeast(0L)
    }

    // region TelemetryRecorder

    override fun recordUsage(metric: TelemetryMetric) {
        enqueue { recordUsageNow(metric) }
    }

    override fun recordLaunch(previousSession: TelemetrySessionOutcome) {
        enqueue {
            recordEventNow(
                eventName = TelemetryEventCatalog.EVENT_APP_LAUNCHED,
                attributesBuilder = {
                    put("previous_session", previousSession.wireValue)
                },
            )
        }
    }

    override fun recordLaunchPerf(durationMs: Long) {
        val clamped = durationMs.coerceIn(0L, MAX_PERF_LAUNCH_MS)
        enqueue {
            recordEventNow(
                eventName = TelemetryEventCatalog.EVENT_PERF_LAUNCH,
                attributesBuilder = {
                    put("duration_ms", clamped)
                },
            )
        }
    }

    override fun recordExit(kind: TelemetryExitKind, sessionDurationMs: Long) {
        val clamped = sessionDurationMs.coerceAtLeast(0L)
        val eventName = when (kind) {
            TelemetryExitKind.CRASHED -> TelemetryEventCatalog.EVENT_APP_CRASHED
            TelemetryExitKind.BACKGROUND_EVICTED -> TelemetryEventCatalog.EVENT_APP_BACKGROUND_EVICTED
        }
        enqueue {
            recordEventNow(
                eventName = eventName,
                attributesBuilder = {
                    put("session_duration_ms", clamped)
                },
            )
        }
    }

    override fun recordPreferenceChanged(enabled: Boolean, source: TelemetryChangeSource) {
        if (!enabled) return
        enqueue {
            recordEventNow(
                eventName = TelemetryEventCatalog.EVENT_TELEMETRY_PREFERENCE_TOGGLED,
                attributesBuilder = {
                    put("enabled", enabled)
                    put("source", source.wireValue)
                },
            )
        }
    }

    // endregion

    private fun enqueue(block: suspend () -> Unit) {
        if (!runtimeConfig.enabled) return
        appScope.launch {
            runCatching {
                withContext(ioDispatcher) { block() }
            }
        }
    }

    private suspend fun recordUsageNow(metric: TelemetryMetric) {
        if (!isRecordingEnabled()) return
        val action = TelemetryEventCatalog.usageActionFor(metric)
        val now = clock()
        telemetryDao.incrementCounter(
            dayKey = localDayProvider(now),
            action = action.action,
            detail = action.detail.orEmpty(),
        )
        pruneQueue(now)
        _pendingWorkSignal.tryEmit(Unit)
    }

    private suspend fun recordEventNow(
        eventName: String,
        attributesBuilder: JsonObjectBuilder.() -> Unit,
    ) {
        if (!isRecordingEnabled()) return
        val now = clock()
        val attributes = buildJsonObject(attributesBuilder).toString()
        telemetryDao.insertEvent(
            TelemetryPendingEventEntity(
                eventId = UUID.randomUUID().toString(),
                eventName = eventName,
                occurredAtMs = now,
                attributesJson = attributes,
            ),
        )
        pruneQueue(now)
        _pendingWorkSignal.tryEmit(Unit)
    }

    private suspend fun isRecordingEnabled(): Boolean = runtimeConfig.enabled && preferences.preference.first().enabled

    private suspend fun pruneQueue(nowMs: Long) {
        val cutoffMs = nowMs - EVENT_RETENTION_MS
        telemetryDao.pruneQueue(
            eventsCutoffMs = cutoffMs,
            countersCutoffDayKey = localDayProvider(cutoffMs),
            maxCounters = TelemetryDao.MAX_PENDING_COUNTERS,
            maxEvents = TelemetryDao.MAX_PENDING_EVENTS,
        )
    }

    companion object {
        internal const val INITIAL_BACKOFF_MS = 30_000L
        internal const val MAX_BACKOFF_MS = 3_600_000L
        private const val EVENT_RETENTION_MS = 7L * 24L * 60L * 60L * 1_000L
        private const val MAX_PERF_LAUNCH_MS = 600_000L
    }
}
