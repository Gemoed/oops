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
package com.common.oops.core.browser

import com.common.oops.core.browser.internal.state.MultiTabStateStore
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PrivateModeStatePolicyTest {

    private val store = MultiTabStateStore(clock = { 1_000_000L })

    @Test
    fun `private tabs are excluded from persisted snapshot while normal tabs remain persisted`() {
        store.openNewTab(url = "https://normal.test", isPrivate = false, tabId = "n1")
        store.openNewTab(url = "https://secret.test", isPrivate = true, tabId = "p1")

        val snapshot = store.toTabsSnapshot()
        assertEquals(2, snapshot.tabs.size)
        assertFalse(snapshot.tabs.first { it.id == "n1" }.isPrivate)
        assertTrue(snapshot.tabs.first { it.id == "p1" }.isPrivate)
        assertTrue(store.toActiveSessionState().isPrivate)

        val persisted = store.toPersistedSnapshot()
        assertEquals(listOf("n1"), persisted.map { it.id })
    }

    @Test
    fun `closing private tab discards it permanently without enabling undo`() {
        store.openNewTab(url = "https://normal.test", isPrivate = false, tabId = "n1")
        store.openNewTab(url = "https://secret.test", isPrivate = true, tabId = "p1")

        store.closeTab("p1")

        assertEquals(listOf("n1"), store.tabs.map { it.id })
        assertTrue(store.undoCloseTabs().isEmpty())
        assertEquals(listOf("n1"), store.tabs.map { it.id })
    }
}
