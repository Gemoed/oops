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
package com.common.lore.core.browser.internal.controller

import com.common.lore.core.browser.internal.engine.EngineFinderAdapter
import com.common.lore.core.browser.internal.engine.EngineSessionAdapter
import com.common.lore.core.browser.internal.engine.MainThreadDispatcher
import com.common.lore.core.browser.internal.state.MultiTabStateStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mozilla.geckoview.GeckoSession
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GeckoTabLifecycleCoordinatorTest {

    @Test
    fun `activating tab sets high priority and backgrounded tab with form data keeps high priority for 180s`() = runTest {
        var fakeTimeMs = 1_000L
        val scope = TestScope(testScheduler)
        val coordinator = GeckoTabLifecycleCoordinator(
            mainThreadDispatcher = ImmediateDispatcher,
            scope = scope,
            clock = { fakeTimeMs },
            formDataPriorityDurationMs = 180_000L,
        )
        val sessionA = FakeEngineSessionAdapter(isPrivate = false, initialHasFormData = true)
        val sessionB = FakeEngineSessionAdapter(isPrivate = false, initialHasFormData = false)

        coordinator.registerSession("tab-a", isPrivate = false, session = sessionA)
        coordinator.registerSession("tab-b", isPrivate = false, session = sessionB)

        coordinator.onTabActivated("tab-a", previousTabId = null)
        assertTrue(sessionA.activeStates.last())
        assertEquals(EngineSessionAdapter.Priority.HIGH, sessionA.priorityHistory.last())

        coordinator.onTabActivated("tab-b", previousTabId = "tab-a")
        assertFalse(sessionA.activeStates.last())
        assertEquals(EngineSessionAdapter.Priority.HIGH, sessionA.priorityHistory.last())
        assertTrue(sessionB.activeStates.last())
        assertEquals(EngineSessionAdapter.Priority.HIGH, sessionB.priorityHistory.last())

        // After 180s grace window expires, background tab-a is demoted to DEFAULT priority.
        fakeTimeMs += 180_001L
        advanceTimeBy(180_000L)
        runCurrent()
        assertEquals(EngineSessionAdapter.Priority.DEFAULT, sessionA.priorityHistory.last())
    }

    @Test
    fun `trim suspension skips active and form-data protected tabs without synchronous flush`() = runTest {
        var fakeTimeMs = 10_000L
        val scope = TestScope(testScheduler)
        val coordinator = GeckoTabLifecycleCoordinator(
            mainThreadDispatcher = ImmediateDispatcher,
            scope = scope,
            clock = { fakeTimeMs },
            formDataPriorityDurationMs = 180_000L,
        )
        val store = MultiTabStateStore()
        val t1 = store.openNewTab("https://one.example", select = true)
        val t2 = store.openNewTab("https://two.example", select = false)
        val t3 = store.openNewTab("https://three.example", select = false)
        val t4 = store.openNewTab("https://four.example", select = false)
        store.selectTab(t4.id)

        val s1 = FakeEngineSessionAdapter(initialHasFormData = false)
        val s2 = FakeEngineSessionAdapter(initialHasFormData = true)
        val s3 = FakeEngineSessionAdapter(initialHasFormData = false)
        val s4 = FakeEngineSessionAdapter(initialHasFormData = false)
        coordinator.registerSession(t1.id, isPrivate = false, session = s1)
        coordinator.registerSession(t2.id, isPrivate = false, session = s2)
        coordinator.registerSession(t3.id, isPrivate = false, session = s3)
        coordinator.registerSession(t4.id, isPrivate = false, session = s4)
        store.updateTab(t1.id) { it.copy(isEngineSessionLive = true, lastAccessedAtEpochMs = 1_000L, createdAtEpochMs = 1_000L) }
        store.updateTab(t2.id) { it.copy(isEngineSessionLive = true, lastAccessedAtEpochMs = 2_000L, createdAtEpochMs = 2_000L) }
        store.updateTab(t3.id) { it.copy(isEngineSessionLive = true, lastAccessedAtEpochMs = 3_000L, createdAtEpochMs = 3_000L) }
        store.updateTab(t4.id) { it.copy(isEngineSessionLive = true, lastAccessedAtEpochMs = 4_000L, createdAtEpochMs = 4_000L) }

        // Background t2 has unsaved form data -> protected from trim while within grace window.
        coordinator.onTabBackgrounded(t2.id)

        val suspendedIds = mutableListOf<String>()
        val suspended = coordinator.suspendBackgroundSessionsForTrim(
            stateStore = store,
            minActiveTabs = 1,
            onSessionSuspended = { suspendedIds += it },
        )

        // Oldest unprotected background tab t1 is suspended; active t4, recent t3, and form-data t2 remain.
        assertEquals(listOf(t1.id), suspendedIds)
        assertEquals(1, suspended.size)
        assertFalse(s1.isOpen)
        assertEquals(0, s1.flushCalls)
        assertTrue(s2.isOpen)
        assertTrue(s4.isOpen)
    }

    @Test
    fun `crash closes session, marks entry crashed, preserves lastKnownSessionState, and clears on reload`() = runTest {
        val scope = TestScope(testScheduler)
        val coordinator = GeckoTabLifecycleCoordinator(
            mainThreadDispatcher = ImmediateDispatcher,
            scope = scope,
        )
        val session = FakeEngineSessionAdapter()
        coordinator.registerSession("tab-crashed", isPrivate = false, session = session, lastKnownState = "saved-state-v1")
        coordinator.updateLastKnownState("tab-crashed", "saved-state-v2")

        coordinator.onSessionCrashedOrKilled("tab-crashed")

        val entry = coordinator.getEntry("tab-crashed")!!
        assertTrue(entry.isCrashed)
        assertNull(entry.session)
        assertEquals("saved-state-v2", entry.lastKnownSessionState)
        assertFalse(session.isOpen)

        coordinator.clearCrashState("tab-crashed")
        assertFalse(coordinator.getEntry("tab-crashed")!!.isCrashed)
    }

    private object ImmediateDispatcher : MainThreadDispatcher {
        override fun run(block: () -> Unit) = block()
        override fun post(block: () -> Unit) = block()
    }

    private class FakeEngineSessionAdapter(
        override val isPrivate: Boolean = false,
        private val initialHasFormData: Boolean = false,
    ) : EngineSessionAdapter {
        override var isOpen: Boolean = true
        val activeStates = mutableListOf<Boolean>()
        val priorityHistory = mutableListOf<EngineSessionAdapter.Priority>()
        var flushCalls: Int = 0

        override val finder: EngineFinderAdapter = object : EngineFinderAdapter {
            override fun find(
                query: String?,
                forward: Boolean,
                highlightAll: Boolean,
                onResult: (EngineFinderAdapter.MatchResult) -> Unit,
            ) = Unit

            override fun clear() = Unit
        }

        override fun open() {
            isOpen = true
        }

        override fun close() {
            isOpen = false
        }

        override fun loadUri(uri: String) = Unit
        override fun reload() = Unit
        override fun stop() = Unit
        override fun goBack() = Unit
        override fun goForward() = Unit
        override fun exitFullScreen() = Unit
        override fun restoreState(serializedState: String): Boolean = true
        override fun flushSessionState() {
            flushCalls++
        }

        override fun setPriorityHint(priority: EngineSessionAdapter.Priority) {
            priorityHistory += priority
        }

        override fun containsFormData(onResult: (Boolean) -> Unit) {
            onResult(initialHasFormData)
        }

        override fun setDesktopMode(enabled: Boolean) = Unit

        override fun setTabActive(active: Boolean) {
            activeStates += active
        }

        override fun setTrackingProtectionEnabled(enabled: Boolean) = Unit
        override fun rawSessionOrNull(): GeckoSession? = null
    }
}
