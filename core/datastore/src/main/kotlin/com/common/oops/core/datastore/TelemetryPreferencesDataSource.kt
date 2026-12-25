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
package com.common.oops.core.datastore

import androidx.datastore.core.DataStore
import com.common.oops.core.datastore.di.TelemetryUpdateDataStore
import com.common.oops.core.model.telemetry.TelemetryChangeSource
import com.common.oops.core.model.telemetry.TelemetryPreference
import com.common.oops.core.model.telemetry.TelemetrySessionOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Snapshot of the persisted session marker and upload backoff fields.
 */
data class TelemetrySessionState(
    val installId: String = "",
    val openSessionId: String? = null,
    val openSessionStartedAtMs: Long? = null,
    val openSessionLaunchKind: String? = null,
    val openSessionBackgrounded: Boolean = false,
    val openSessionPreviousOutcome: TelemetrySessionOutcome? = null,
    val pendingPreviousSessionId: String? = null,
    val lastFlushAttemptMs: Long? = null,
    val backoffMs: Long? = null,
)

/**
 * Manages the operational telemetry state stored in `telemetry_update.pb`.
 *
 * `sharing_enabled` absent resolves to `true` (official release builds are opt-out), matching
 * Firefox/Fenix defaults. Install ID generation and session marker mutations happen off the
 * main thread through DataStore's serialized update transactions.
 */
@Singleton
class TelemetryPreferencesDataSource @Inject constructor(
    @TelemetryUpdateDataStore private val dataStore: DataStore<TelemetryUpdatePreferences>,
) {
    val preference: Flow<TelemetryPreference> = dataStore.data.map { root ->
        val telemetry = root.telemetry
        TelemetryPreference(
            enabled = if (telemetry.hasSharingEnabled()) telemetry.sharingEnabled else true,
            lastChangeSource = if (telemetry.hasLastChangeSource()) {
                TelemetryChangeSource.fromWireValue(telemetry.lastChangeSource)
            } else {
                null
            },
            lastChangedAtEpochMs = if (telemetry.hasLastChangedAtMs()) telemetry.lastChangedAtMs else null,
        )
    }

    val sessionState: Flow<TelemetrySessionState> = dataStore.data.map { root ->
        val telemetry = root.telemetry
        TelemetrySessionState(
            installId = telemetry.installId,
            openSessionId = telemetry.openSessionId.takeIf { telemetry.hasOpenSessionId() && it.isNotBlank() },
            openSessionStartedAtMs = telemetry.openSessionStartedAtMs.takeIf {
                telemetry.hasOpenSessionStartedAtMs()
            },
            openSessionLaunchKind = telemetry.openSessionLaunchKind.takeIf {
                telemetry.hasOpenSessionLaunchKind() && it.isNotBlank()
            },
            openSessionBackgrounded = telemetry.hasOpenSessionBackgrounded() &&
                telemetry.openSessionBackgrounded,
            openSessionPreviousOutcome = if (telemetry.hasOpenSessionPreviousOutcome()) {
                TelemetrySessionOutcome.entries.firstOrNull {
                    it.wireValue == telemetry.openSessionPreviousOutcome
                }
            } else {
                null
            },
            pendingPreviousSessionId = telemetry.pendingPreviousSessionId.takeIf {
                telemetry.hasPendingPreviousSessionId() && it.isNotBlank()
            },
            lastFlushAttemptMs = telemetry.lastTelemetryFlushAttemptMs.takeIf {
                telemetry.hasLastTelemetryFlushAttemptMs()
            },
            backoffMs = telemetry.telemetryBackoffMs.takeIf { telemetry.hasTelemetryBackoffMs() },
        )
    }

    suspend fun readSessionState(): TelemetrySessionState = sessionState.first()

    /**
     * Returns the persisted anonymous install identifier, generating and storing a random UUID
     * on first access (or after app data clear).
     */
    suspend fun ensureInstallId(): String {
        var resolved = ""
        dataStore.updateData { root ->
            val existing = root.telemetry.installId
            if (existing.isNotBlank()) {
                resolved = existing
                root
            } else {
                val generated = UUID.randomUUID().toString()
                resolved = generated
                root.toBuilder()
                    .setTelemetry(root.telemetry.toBuilder().setInstallId(generated).build())
                    .build()
            }
        }
        return resolved
    }

    suspend fun setSharingEnabled(
        enabled: Boolean,
        source: TelemetryChangeSource? = null,
    ) {
        updateTelemetry { current ->
            val builder = current.toBuilder()
                .setSharingEnabled(enabled)
                .setLastChangedAtMs(System.currentTimeMillis())
            if (source != null) {
                builder.setLastChangeSource(source.wireValue)
            }
            builder.build()
        }
    }

    suspend fun markSessionOpen(
        sessionId: String,
        startedAtMs: Long,
        launchKind: String,
        previousOutcome: TelemetrySessionOutcome,
        pendingPreviousSessionId: String? = null,
    ) {
        updateTelemetry { current ->
            val builder = current.toBuilder()
                .setOpenSessionId(sessionId)
                .setOpenSessionStartedAtMs(startedAtMs)
                .setOpenSessionLaunchKind(launchKind)
                .setOpenSessionBackgrounded(false)
                .setOpenSessionPreviousOutcome(previousOutcome.wireValue)
            if (pendingPreviousSessionId.isNullOrBlank()) {
                builder.clearPendingPreviousSessionId()
            } else {
                builder.setPendingPreviousSessionId(pendingPreviousSessionId)
            }
            builder.build()
        }
    }

    suspend fun setSessionBackgrounded(backgrounded: Boolean) {
        updateTelemetry { current ->
            if (!current.hasOpenSessionId()) {
                current
            } else {
                current.toBuilder().setOpenSessionBackgrounded(backgrounded).build()
            }
        }
    }

    suspend fun setPendingPreviousSessionId(sessionId: String?) {
        updateTelemetry { current ->
            val builder = current.toBuilder()
            if (sessionId.isNullOrBlank()) {
                builder.clearPendingPreviousSessionId()
            } else {
                builder.setPendingPreviousSessionId(sessionId)
            }
            builder.build()
        }
    }

    suspend fun clearSessionMarker() {
        updateTelemetry { current ->
            current.toBuilder()
                .clearOpenSessionId()
                .clearOpenSessionStartedAtMs()
                .clearOpenSessionLaunchKind()
                .clearOpenSessionBackgrounded()
                .clearOpenSessionPreviousOutcome()
                .clearPendingPreviousSessionId()
                .build()
        }
    }

    suspend fun setUploadBackoff(
        attemptAtMs: Long,
        backoffMs: Long,
    ) {
        updateTelemetry { current ->
            current.toBuilder()
                .setLastTelemetryFlushAttemptMs(attemptAtMs)
                .setTelemetryBackoffMs(backoffMs)
                .build()
        }
    }

    suspend fun resetUploadBackoff() {
        updateTelemetry { current ->
            current.toBuilder()
                .clearLastTelemetryFlushAttemptMs()
                .clearTelemetryBackoffMs()
                .build()
        }
    }

    private suspend fun updateTelemetry(transform: (TelemetryPreferences) -> TelemetryPreferences) {
        dataStore.updateData { root ->
            root.toBuilder()
                .setTelemetry(transform(root.telemetry))
                .build()
        }
    }
}
