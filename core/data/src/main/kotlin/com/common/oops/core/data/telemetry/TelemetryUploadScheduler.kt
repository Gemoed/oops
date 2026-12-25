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
import com.common.oops.core.model.runtime.TelemetryRuntimeConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules single-flight telemetry uploads: debounce after new recordings, immediate flush on
 * process start/foreground, and bounded backoff retries while failures persist.
 */
@Singleton
class TelemetryUploadScheduler @Inject constructor(
    private val repository: TelemetryRepository,
    private val runtimeConfig: TelemetryRuntimeConfig,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    private val started = AtomicBoolean(false)
    private var collectJob: Job? = null
    private var scheduledJob: Job? = null

    fun start() {
        if (!runtimeConfig.enabled) return
        if (!started.compareAndSet(false, true)) return
        collectJob = appScope.launch {
            repository.pendingWorkSignal.collect {
                scheduleFlush(delayMs = RECORDING_DEBOUNCE_MS)
            }
        }
    }

    fun onProcessStarted() {
        scheduleFlush(delayMs = 0L)
    }

    fun onAppForegrounded() {
        scheduleFlush(delayMs = 0L)
    }

    private fun scheduleFlush(delayMs: Long) {
        if (!runtimeConfig.enabled) return
        scheduledJob?.cancel()
        scheduledJob = appScope.launch {
            if (delayMs > 0L) delay(delayMs)
            while (true) {
                runCatching { repository.flush() }
                val nextDelayMs = runCatching { repository.nextRetryDelayMs() }
                    .getOrNull()
                    ?: break
                if (nextDelayMs > 0L) {
                    delay(nextDelayMs)
                }
            }
        }
    }

    companion object {
        internal const val RECORDING_DEBOUNCE_MS = 2_000L
    }
}
