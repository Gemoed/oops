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

import androidx.datastore.core.CorruptionException
import com.common.oops.core.datastore.test.InMemoryDataStore
import com.common.oops.core.model.telemetry.TelemetryChangeSource
import com.common.oops.core.model.telemetry.TelemetrySessionOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TelemetryPreferencesDataSourceTest {

    private fun newDataSource(
        initial: TelemetryUpdatePreferences = TelemetryUpdatePreferences.getDefaultInstance(),
    ): Pair<TelemetryPreferencesDataSource, InMemoryDataStore<TelemetryUpdatePreferences>> {
        val store = InMemoryDataStore(initial)
        return TelemetryPreferencesDataSource(store) to store
    }

    @Test
    fun `absent sharing_enabled defaults to true and persists toggle source and timestamp`() = runTest {
        val (subject, store) = newDataSource()
        assertTrue(subject.preference.first().enabled)
        assertNull(subject.preference.first().lastChangeSource)
        assertNull(subject.preference.first().lastChangedAtEpochMs)

        subject.setSharingEnabled(false, TelemetryChangeSource.SETTINGS)
        val disabled = subject.preference.first()
        assertFalse(disabled.enabled)
        assertEquals(TelemetryChangeSource.SETTINGS, disabled.lastChangeSource)
        assertNotNull(disabled.lastChangedAtEpochMs)

        // Recreating the data source over the same store preserves the choice.
        val recreated = TelemetryPreferencesDataSource(store)
        assertFalse(recreated.preference.first().enabled)

        recreated.setSharingEnabled(true, TelemetryChangeSource.ONBOARDING)
        val enabled = recreated.preference.first()
        assertTrue(enabled.enabled)
        assertEquals(TelemetryChangeSource.ONBOARDING, enabled.lastChangeSource)
    }

    @Test
    fun `install_id is generated once and remains stable`() = runTest {
        val (subject, store) = newDataSource()
        val first = subject.ensureInstallId()
        assertEquals(first, UUID.fromString(first).toString())
        val second = subject.ensureInstallId()
        assertEquals(first, second)

        val recreated = TelemetryPreferencesDataSource(store)
        assertEquals(first, recreated.ensureInstallId())
    }

    @Test
    fun `session marker fields persist and clear`() = runTest {
        val (subject, _) = newDataSource()
        subject.markSessionOpen(
            sessionId = "session-1",
            startedAtMs = 1_000L,
            launchKind = "cold",
            previousOutcome = TelemetrySessionOutcome.UNCLEAN,
            pendingPreviousSessionId = "session-0",
        )
        var state = subject.readSessionState()
        assertEquals("session-1", state.openSessionId)
        assertEquals(1_000L, state.openSessionStartedAtMs)
        assertEquals("cold", state.openSessionLaunchKind)
        assertFalse(state.openSessionBackgrounded)
        assertEquals(TelemetrySessionOutcome.UNCLEAN, state.openSessionPreviousOutcome)
        assertEquals("session-0", state.pendingPreviousSessionId)

        subject.setSessionBackgrounded(true)
        state = subject.readSessionState()
        assertTrue(state.openSessionBackgrounded)

        subject.setPendingPreviousSessionId(null)
        assertNull(subject.readSessionState().pendingPreviousSessionId)

        subject.setUploadBackoff(attemptAtMs = 5_000L, backoffMs = 30_000L)
        state = subject.readSessionState()
        assertEquals(5_000L, state.lastFlushAttemptMs)
        assertEquals(30_000L, state.backoffMs)
        subject.resetUploadBackoff()
        state = subject.readSessionState()
        assertNull(state.lastFlushAttemptMs)
        assertNull(state.backoffMs)

        subject.clearSessionMarker()
        state = subject.readSessionState()
        assertNull(state.openSessionId)
        assertNull(state.openSessionStartedAtMs)
        assertNull(state.openSessionLaunchKind)
        assertFalse(state.openSessionBackgrounded)
        assertNull(state.openSessionPreviousOutcome)
        assertNull(state.pendingPreviousSessionId)
        assertNull(state.lastFlushAttemptMs)
    }

    @Test
    fun `corrupt proto bytes raise corruption so datastore can replace with defaults`() = runTest {
        val serializer = TelemetryUpdatePreferencesSerializer()
        assertFailsWith<CorruptionException> {
            serializer.readFrom(ByteArrayInputStream(byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())))
        }
        assertEquals("", serializer.defaultValue.telemetry.installId)
        assertFalse(serializer.defaultValue.telemetry.hasSharingEnabled())
    }
}
