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

import com.common.oops.core.browser.internal.state.MultiTabStateStore
import com.common.oops.core.model.browser.ActiveTabProgressState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ActiveTabProgressPublisherTest {

    @Test
    fun `progress ticks update activeProgressState without mutating tabsState or navigationState`() {
        val store = MultiTabStateStore(clock = { 1_000L })
        val tab1 = store.openNewTab(url = "https://example.com", select = true)
        val initialTabs = store.toTabsSnapshot()
        val initialNav = store.toActiveNavigationState()
        val initialPersisted = store.toPersistedSnapshot()

        val publisher = ActiveTabProgressPublisher()
        publisher.onTabSelected(tab1.id, defaultHasPaintedFirstFrame = false)

        val emissions = mutableListOf<ActiveTabProgressState>()
        emissions += publisher.activeProgressState.value

        publisher.onPageStart(tab1.id, progressStart = 25) { store.selectedTabId == tab1.id }
        emissions += publisher.activeProgressState.value

        for (tick in listOf(35, 60, 85, 99)) {
            publisher.onProgressChange(tab1.id, progress = tick) { store.selectedTabId == tab1.id }
            emissions += publisher.activeProgressState.value
        }

        publisher.onPageStop(
            tabId = tab1.id,
            success = true,
            hasRealPage = true,
            progressStop = 100,
        ) { store.selectedTabId == tab1.id }
        emissions += publisher.activeProgressState.value

        assertEquals(listOf(0, 25, 35, 60, 85, 99, 100), emissions.map { it.progress })
        assertTrue(emissions[1].isLoading)
        assertFalse(emissions.last().isLoading)
        assertTrue(emissions.last().hasPaintedFirstFrame)

        // Verify MultiTabStateStore snapshots and TabSummary references remain untouched.
        val afterTabs = store.toTabsSnapshot()
        assertEquals(initialTabs, afterTabs)
        assertSame(initialTabs.tabs.single(), afterTabs.tabs.single())
        assertEquals(initialNav, store.toActiveNavigationState())
        assertEquals(initialPersisted, store.toPersistedSnapshot())
    }

    @Test
    fun `background tab progress ticks do not overwrite active tab stream`() {
        val publisher = ActiveTabProgressPublisher()
        val activeId = "tab-active"
        val backgroundId = "tab-bg"
        var selected = activeId

        publisher.onTabSelected(activeId, defaultHasPaintedFirstFrame = true)
        publisher.onPageStart(backgroundId, progressStart = 25) { selected == backgroundId }
        publisher.onProgressChange(backgroundId, progress = 70) { selected == backgroundId }

        assertEquals(activeId, publisher.activeProgressState.value.tabId)
        assertEquals(0, publisher.activeProgressState.value.progress)
        assertFalse(publisher.activeProgressState.value.isLoading)

        selected = backgroundId
        publisher.onTabSelected(backgroundId, defaultHasPaintedFirstFrame = false)

        assertEquals(backgroundId, publisher.activeProgressState.value.tabId)
        assertEquals(70, publisher.activeProgressState.value.progress)
        assertTrue(publisher.activeProgressState.value.isLoading)
    }

    @Test
    fun `MultiTabStateStore reuses cached TabSummary references for unchanged tabs`() {
        val store = MultiTabStateStore(clock = { 2_000L })
        val tab1 = store.openNewTab(url = "https://one.test", select = true)
        val tab2 = store.openNewTab(url = "https://two.test", select = false)
        val before = store.toTabsSnapshot()

        store.updateTab(tab1.id) { it.copy(serializedSessionState = "state-v1") }
        val after = store.toTabsSnapshot()

        assertSame(before.tabs[0], after.tabs[0])
        assertSame(before.tabs[1], after.tabs[1])

        store.updateTab(tab2.id) {
            it.copy(sessionState = it.sessionState.copy(title = "Updated Two"))
        }
        val afterTitle = store.toTabsSnapshot()
        assertSame(before.tabs[0], afterTitle.tabs[0])
        assertEquals("Updated Two", afterTitle.tabs[1].title)
    }
}
