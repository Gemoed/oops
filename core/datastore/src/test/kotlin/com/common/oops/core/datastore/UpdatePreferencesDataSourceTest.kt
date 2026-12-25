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

import com.common.oops.core.datastore.test.InMemoryDataStore
import com.common.oops.core.model.update.PendingUpdate
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdatePreferencesDataSourceTest {

    @Test
    fun `throttle timestamp and pending metadata persist and clear`() = runTest {
        val store = InMemoryDataStore(TelemetryUpdatePreferences.getDefaultInstance())
        val subject = UpdatePreferencesDataSource(store)

        assertNull(subject.lastCheckEpochMs())
        assertFalse(subject.readPending().isActive)

        subject.setLastCheckEpochMs(123_456L)
        assertEquals(123_456L, subject.lastCheckEpochMs())

        val pending = PendingUpdate(
            downloadId = 42L,
            versionName = "1.2.0",
            abi = "arm64-v8a",
            apkAssetName = "Oops-1.2.0-arm64-v8a.apk",
            apkPath = "/data/downloads/updates/Oops-1.2.0-arm64-v8a.apk",
            sha256Hex = "a".repeat(64),
            releaseUrl = "https://github.com/Gemoed/oops/releases/tag/android-v1.2.0",
            enqueuedAtMs = 999L,
            stage = PendingUpdate.STAGE_DOWNLOADING,
        )
        subject.writePending(pending)
        assertEquals(pending, subject.readPending())
        assertTrue(subject.readPending().isActive)

        subject.setPendingStage(PendingUpdate.STAGE_VERIFYING)
        assertEquals(PendingUpdate.STAGE_VERIFYING, subject.readPending().stage)

        subject.clearPending()
        val cleared = subject.readPending()
        assertFalse(cleared.isActive)
        assertNull(cleared.downloadId)
        assertNull(cleared.versionName)
        assertNull(cleared.stage)
        // Throttle timestamp is independent of pending download state.
        assertEquals(123_456L, subject.lastCheckEpochMs())
    }
}
