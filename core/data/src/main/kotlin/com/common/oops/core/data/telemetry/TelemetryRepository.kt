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

import com.common.oops.core.model.telemetry.TelemetryChangeSource
import kotlinx.coroutines.flow.Flow

/**
 * User-facing telemetry preference and upload operations. Recording itself is exposed through
 * the typed [com.common.oops.core.domain.port.TelemetryRecorder] port.
 */
interface TelemetryRepository {
    /** Stored opt-out flag (defaults to ON; see [TelemetryChangeSource]). */
    val sharingEnabled: Flow<Boolean>

    /** Emits whenever new telemetry was queued so background upload can debounce. */
    val pendingWorkSignal: Flow<Unit>

    suspend fun setSharingEnabled(
        enabled: Boolean,
        source: TelemetryChangeSource,
    )

    suspend fun flush()

    suspend fun clearQueue()

    fun requestFlush()

    suspend fun isUploadActive(): Boolean

    /**
     * Returns the remaining backoff delay in milliseconds when queued rows are waiting for a
     * retry, or `null` when no retry is needed (queue empty, telemetry disabled, or success).
     */
    suspend fun nextRetryDelayMs(): Long?
}
