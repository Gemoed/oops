/*
 * Copyright 2026 Lore Project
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
package com.common.lore.core.browser

import com.common.lore.core.browser.internal.state.MultiTabStateStore
import com.common.lore.core.model.browser.BrowserError
import com.common.lore.core.model.browser.BrowserErrorType
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.PersistedTab
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FirstPaintStateTest {

    @Test
    fun `BrowserSessionState defaults hasPaintedFirstFrame to true`() {
        assertTrue(BrowserSessionState().hasPaintedFirstFrame)
    }

    @Test
    fun `restorePersistedSnapshot marks non-blank tabs awaiting first paint and blank tabs painted`() {
        val store = MultiTabStateStore(clock = { 1_000L })
        store.restorePersistedSnapshot(
            listOf(
                PersistedTab(
                    id = "non-blank",
                    orderIndex = 0,
                    url = "https://example.org",
                    createdAtEpochMs = 900L,
                    lastAccessedAtEpochMs = 950L,
                    isSelected = true,
                ),
                PersistedTab(
                    id = "blank",
                    orderIndex = 1,
                    url = "",
                    createdAtEpochMs = 900L,
                    lastAccessedAtEpochMs = 900L,
                    isSelected = false,
                ),
            ),
        )

        assertFalse(store.toActiveSessionState().hasPaintedFirstFrame)
        assertTrue(store.getTab("blank")?.sessionState?.hasPaintedFirstFrame == true)

        // Simulate first contentful paint / composite / page stop clearing the cover
        store.updateTab("non-blank") { record ->
            record.copy(sessionState = record.sessionState.copy(hasPaintedFirstFrame = true))
        }
        assertTrue(store.toActiveSessionState().hasPaintedFirstFrame)
    }

    @Test
    fun `load error transition clears pending first-paint cover`() {
        val store = MultiTabStateStore(clock = { 1_000L })
        store.restorePersistedSnapshot(
            listOf(
                PersistedTab(
                    id = "t1",
                    orderIndex = 0,
                    url = "https://offline.test",
                    createdAtEpochMs = 900L,
                    lastAccessedAtEpochMs = 950L,
                    isSelected = true,
                ),
            ),
        )
        assertFalse(store.toActiveSessionState().hasPaintedFirstFrame)

        store.updateTab("t1") { record ->
            record.copy(
                sessionState = record.sessionState.copy(
                    isLoading = false,
                    hasPaintedFirstFrame = true,
                    error = BrowserError("https://offline.test", BrowserErrorType.OFFLINE),
                ),
            )
        }
        assertTrue(store.toActiveSessionState().hasPaintedFirstFrame)
    }
}
