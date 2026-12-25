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

import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.datastore.TelemetryPreferencesDataSource
import com.common.oops.core.model.telemetry.TelemetryExitKind
import com.common.oops.core.model.telemetry.TelemetryRecorder
import com.common.oops.core.model.telemetry.TelemetrySessionOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists the main-process session marker and classifies an unclosed marker on the next launch
 * as a crash (was foreground) or background eviction (was backgrounded). Also reports launch
 * time to first frame once per process.
 */
@Singleton
class TelemetrySessionTracker @Inject constructor(
    private val preferences: TelemetryPreferencesDataSource,
    private val recorder: TelemetryRecorder,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    internal var clock: () -> Long = System::currentTimeMillis

    private val perfReported = AtomicBoolean(false)

    suspend fun onMainProcessStarted(launchKind: String = "cold") {
        runCatching {
            preferences.ensureInstallId()
            val now = clock()
            val state = preferences.readSessionState()
            val previousSessionId = state.openSessionId
            val outcome = if (previousSessionId != null) {
                val startedAt = state.openSessionStartedAtMs ?: now
                val durationMs = (now - startedAt).coerceAtLeast(0L)
                preferences.setPendingPreviousSessionId(previousSessionId)
                val exitKind = if (state.openSessionBackgrounded) {
                    TelemetryExitKind.BACKGROUND_EVICTED
                } else {
                    TelemetryExitKind.CRASHED
                }
                recorder.recordExit(exitKind, durationMs)
                TelemetrySessionOutcome.UNCLEAN
            } else {
                TelemetrySessionOutcome.CLEAN
            }
            val newSessionId = UUID.randomUUID().toString()
            preferences.markSessionOpen(
                sessionId = newSessionId,
                startedAtMs = now,
                launchKind = launchKind,
                previousOutcome = outcome,
                pendingPreviousSessionId = previousSessionId,
            )
            recorder.recordLaunch(outcome)
        }
    }

    fun onForegrounded() {
        appScope.launch {
            runCatching { preferences.setSessionBackgrounded(false) }
        }
    }

    fun onBackgrounded() {
        appScope.launch {
            runCatching { preferences.setSessionBackgrounded(true) }
        }
    }

    fun recordFirstFrame(durationMs: Long) {
        if (!perfReported.compareAndSet(false, true)) return
        recorder.recordLaunchPerf(durationMs.coerceIn(0L, MAX_PERF_LAUNCH_MS))
    }

    private companion object {
        const val MAX_PERF_LAUNCH_MS = 600_000L
    }
}
