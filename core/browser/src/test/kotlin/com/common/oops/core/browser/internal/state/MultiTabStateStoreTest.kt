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
package com.common.oops.core.browser.internal.state

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MultiTabStateStoreTest {

    private var now = 10_000L
    private val store = MultiTabStateStore(clock = { now })

    @Test
    fun `openNewTab with select false selects the tab when selectedTabId is null and keeps existing selection otherwise`() {
        val first = store.openNewTab(url = "https://first.test", select = false, tabId = "t1")
        assertEquals(first.id, store.selectedTabId)

        val second = store.openNewTab(url = "https://second.test", select = false, tabId = "t2")
        assertEquals(first.id, store.selectedTabId)
        assertEquals(listOf("t1", "t2"), store.tabs.map { it.id })
        assertEquals(now, second.createdAtEpochMs)
    }

    @Test
    fun `batch closeTabs and purgeExpiredTabs resolve recursive findNewParentId even out of order`() {
        val gp = store.openNewTab(url = "https://gp.test", tabId = "gp")
        val p = store.openNewTab(url = "https://p.test", parentTabId = gp.id, tabId = "p")
        val c = store.openNewTab(url = "https://c.test", parentTabId = p.id, tabId = "c")
        val gc = store.openNewTab(url = "https://gc.test", parentTabId = c.id, tabId = "gc")
        store.selectTab(gc.id)

        // Close c and p together: gc's new parent must recursively resolve past both to gp.
        store.closeTabs(setOf(c.id, p.id))
        assertEquals(gp.id, store.getTab(gc.id)?.parentTabId)

        // Undo restores them, then purgeExpiredTabs resolves recursive hierarchy cleanly too.
        assertEquals(2, store.undoCloseTabs().size)
        store.selectTab(gc.id)
        store.purgeExpiredTabs(setOf(p.id, c.id, gp.id))
        assertNull(store.getTab(gc.id)?.parentTabId)
    }

    @Test
    fun `undoCloseTabs preserves current selection when background tab was closed and expires after undo window`() {
        store.openNewTab(url = "https://a.test", tabId = "a")
        store.openNewTab(url = "https://b.test", tabId = "b")
        store.openNewTab(url = "https://c.test", tabId = "c")
        store.selectTab("a")

        // Close unselected background tab b, then switch selection to c.
        store.closeTab("b")
        store.selectTab("c")

        val restored = store.undoCloseTabs()
        assertEquals(listOf("b"), restored.map { it.id })
        assertEquals("c", store.selectedTabId)

        // Closing again and advancing clock past undo window expires the snapshot.
        store.closeTab("b")
        now += MultiTabStateStore.DEFAULT_UNDO_WINDOW_MS + 1L
        assertTrue(store.undoCloseTabs().isEmpty())
    }

    @Test
    fun `archiveTab archives normal webpage tabs with undo and unarchives on selectTab`() {
        store.openNewTab(url = "", tabId = "blank")
        store.openNewTab(url = "https://one.test", tabId = "t1")
        store.openNewTab(url = "https://two.test", tabId = "t2")
        store.openNewTab(url = "https://priv.test", isPrivate = true, tabId = "p1")
        store.selectTab("t2")

        // Archiving selected normal webpage tab t2 marks it archived and selects t1 (nearest same-mode active tab).
        store.archiveTab("t2")
        val archivedT2 = store.getTab("t2")
        assertEquals(true, archivedT2?.isArchived)
        assertEquals("t1", store.selectedTabId)

        // Undo restores t2 back to non-archived and restores selection.
        val undone = store.undoCloseTabs()
        assertEquals(listOf("t2"), undone.map { it.id })
        assertEquals(false, store.getTab("t2")?.isArchived)
        assertEquals("t2", store.selectedTabId)

        // Archiving blank and private tabs removes them instead of archiving.
        store.archiveTab("blank")
        store.archiveTab("p1")
        assertNull(store.getTab("blank"))
        assertNull(store.getTab("p1"))

        // Batch archiveTabs archives remaining normal webpage tabs.
        store.archiveTabs(setOf("t1", "t2"))
        assertEquals(true, store.getTab("t1")?.isArchived)
        assertEquals(true, store.getTab("t2")?.isArchived)
        assertNull(store.selectedTabId)

        // Selecting an archived tab restores it to active non-archived state.
        assertTrue(store.selectTab("t1"))
        assertEquals(false, store.getTab("t1")?.isArchived)
        assertEquals("t1", store.selectedTabId)
    }
}
