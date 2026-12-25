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

import com.common.oops.core.model.runtime.TelemetryEnvironment
import com.common.oops.core.model.runtime.TelemetryRuntimeConfig
import com.common.oops.core.model.telemetry.TelemetryChangeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class TelemetryUploadSchedulerTest {

    private class FakeRepository(
        override val sharingEnabled: Flow<Boolean> = flowOf(true),
    ) : TelemetryRepository {
        val trigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        override val pendingWorkSignal: Flow<Unit> = trigger
        var flushCount = 0
        var nextRetryDelay: Long? = null
        var active = true
        var suspendedSet = false

        override suspend fun setSharingEnabled(enabled: Boolean, source: TelemetryChangeSource) {
            suspendedSet = true
        }

        override suspend fun flush() {
            flushCount += 1
        }

        override suspend fun clearQueue() = Unit
        override fun requestFlush() = Unit
        override suspend fun isUploadActive(): Boolean = active
        override suspend fun nextRetryDelayMs(): Long? = nextRetryDelay
    }

    private fun config(enabled: Boolean) = TelemetryRuntimeConfig(
        enabled = enabled,
        endpointUrl = "https://example.invalid",
        apiKey = "key",
        environment = TelemetryEnvironment.TEST,
        appVersion = "0.1.0",
        appBuild = 1L,
        osVersion = "15 (API 35)",
    )

    @Test
    fun `debounces recordings and flushes immediately on process start and foreground`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val repository = FakeRepository()
        val scheduler = TelemetryUploadScheduler(repository, config(enabled = true), scope)
        scheduler.start()
        runCurrent()

        repository.trigger.tryEmit(Unit)
        advanceTimeBy(TelemetryUploadScheduler.RECORDING_DEBOUNCE_MS - 1L)
        runCurrent()
        assertEquals(0, repository.flushCount)

        advanceTimeBy(1L)
        runCurrent()
        assertEquals(1, repository.flushCount)

        scheduler.onProcessStarted()
        runCurrent()
        assertEquals(2, repository.flushCount)

        scheduler.onAppForegrounded()
        runCurrent()
        assertEquals(3, repository.flushCount)
    }

    @Test
    fun `retries after persisted backoff delay until repository reports done`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val repository = FakeRepository()
        val scheduler = TelemetryUploadScheduler(repository, config(enabled = true), scope)

        repository.nextRetryDelay = 5_000L
        scheduler.onProcessStarted()
        runCurrent()
        assertEquals(1, repository.flushCount)

        repository.nextRetryDelay = null
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(2, repository.flushCount)

        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(2, repository.flushCount)
    }

    @Test
    fun `disabled runtime config never schedules flushes`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val repository = FakeRepository()
        val scheduler = TelemetryUploadScheduler(repository, config(enabled = false), scope)
        scheduler.start()
        scheduler.onProcessStarted()
        scheduler.onAppForegrounded()
        repository.trigger.tryEmit(Unit)
        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals(0, repository.flushCount)
    }
}
