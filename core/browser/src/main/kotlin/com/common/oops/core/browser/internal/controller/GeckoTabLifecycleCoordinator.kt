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
package com.common.oops.core.browser.internal.controller

import com.common.oops.core.browser.internal.engine.EngineSessionAdapter
import com.common.oops.core.browser.internal.engine.MainThreadDispatcher
import com.common.oops.core.browser.internal.state.MultiTabStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Coordinates Firefox-parity engine session lifecycle transitions across active, background,
 * memory-trim suspended, and crashed states (`SessionPrioritizationMiddleware`,
 * `TrimMemoryMiddleware`, `SuspendMiddleware`, `CrashMiddleware`).
 */
internal class GeckoTabLifecycleCoordinator(
    private val mainThreadDispatcher: MainThreadDispatcher,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val formDataPriorityDurationMs: Long = FORM_DATA_PRIORITY_DURATION_MS,
) {
    internal data class SessionLifecycleEntry(
        val tabId: String,
        val isPrivate: Boolean,
        var session: EngineSessionAdapter? = null,
        @Volatile var lastKnownSessionState: String? = null,
        var priority: EngineSessionAdapter.Priority = EngineSessionAdapter.Priority.DEFAULT,
        var formDataPriorityUntilMs: Long = 0L,
        var isCrashed: Boolean = false,
    )

    private val entries = ConcurrentHashMap<String, SessionLifecycleEntry>()
    private val demotionJobs = ConcurrentHashMap<String, Job>()

    fun registerSession(
        tabId: String,
        isPrivate: Boolean,
        session: EngineSessionAdapter,
        lastKnownState: String? = null,
    ): SessionLifecycleEntry {
        val entry = entries.compute(tabId) { _, existing ->
            (existing ?: SessionLifecycleEntry(tabId = tabId, isPrivate = isPrivate)).apply {
                this.session = session
                this.isCrashed = false
                if (!lastKnownState.isNullOrBlank()) {
                    this.lastKnownSessionState = lastKnownState
                }
            }
        }!!
        return entry
    }

    fun getEntry(tabId: String): SessionLifecycleEntry? = entries[tabId]

    fun updateLastKnownState(tabId: String, serializedState: String) {
        if (serializedState.isBlank()) return
        entries[tabId]?.lastKnownSessionState = serializedState
    }

    fun onTabActivated(tabId: String, previousTabId: String?) {
        if (previousTabId != null && previousTabId != tabId) {
            onTabBackgrounded(previousTabId)
        }
        demotionJobs.remove(tabId)?.cancel()
        val entry = entries[tabId] ?: return
        val session = entry.session ?: return
        entry.priority = EngineSessionAdapter.Priority.HIGH
        entry.formDataPriorityUntilMs = 0L
        mainThreadDispatcher.run {
            if (session.isOpen) {
                session.setTabActive(true)
                session.setPriorityHint(EngineSessionAdapter.Priority.HIGH)
            }
        }
    }

    fun onTabBackgrounded(tabId: String) {
        val entry = entries[tabId] ?: return
        val session = entry.session ?: return
        mainThreadDispatcher.run {
            if (!session.isOpen) return@run
            session.setTabActive(false)
            session.containsFormData { hasFormData ->
                if (hasFormData) {
                    val until = clock() + formDataPriorityDurationMs
                    entry.priority = EngineSessionAdapter.Priority.HIGH
                    entry.formDataPriorityUntilMs = until
                    session.setPriorityHint(EngineSessionAdapter.Priority.HIGH)
                    schedulePriorityDemotion(tabId, session)
                } else {
                    demotionJobs.remove(tabId)?.cancel()
                    entry.priority = EngineSessionAdapter.Priority.DEFAULT
                    entry.formDataPriorityUntilMs = 0L
                    session.setPriorityHint(EngineSessionAdapter.Priority.DEFAULT)
                }
            }
        }
    }

    fun onSessionCrashedOrKilled(tabId: String): EngineSessionAdapter? {
        demotionJobs.remove(tabId)?.cancel()
        val entry = entries[tabId] ?: return null
        val dead = entry.session
        entry.session = null
        entry.isCrashed = true
        entry.priority = EngineSessionAdapter.Priority.DEFAULT
        entry.formDataPriorityUntilMs = 0L
        if (dead != null) {
            mainThreadDispatcher.run {
                if (dead.isOpen) {
                    dead.close()
                }
            }
        }
        return dead
    }

    fun clearCrashState(tabId: String) {
        entries[tabId]?.isCrashed = false
    }

    internal data class SuspendedSessionRecord(
        val tabId: String,
        val session: EngineSessionAdapter,
    )

    fun suspendBackgroundSessionsForTrim(
        stateStore: MultiTabStateStore,
        minActiveTabs: Int = MultiTabStateStore.MIN_ACTIVE_TABS,
        respectFormDataGrace: Boolean = true,
        onSessionSuspended: (tabId: String) -> Unit = {},
    ): List<EngineSessionAdapter> {
        val records = collectBackgroundSessionsToSuspend(
            stateStore = stateStore,
            minActiveTabs = minActiveTabs,
            respectFormDataGrace = respectFormDataGrace,
            onSessionSuspended = onSessionSuspended,
        )
        if (records.isEmpty()) return emptyList()
        val sessions = records.map { it.session }
        mainThreadDispatcher.run {
            for (session in sessions) {
                if (session.isOpen) {
                    session.close()
                }
            }
        }
        return sessions
    }

    /**
     * Marks background tab entries as suspended and removes live session bindings under lock,
     * returning [SuspendedSessionRecord]s so callers can detach views, flush state, and close
     * engine sessions cleanly outside `stateLock`.
     */
    fun collectBackgroundSessionsToSuspend(
        stateStore: MultiTabStateStore,
        minActiveTabs: Int = MultiTabStateStore.MIN_ACTIVE_TABS,
        respectFormDataGrace: Boolean = true,
        onSessionSuspended: (tabId: String) -> Unit = {},
    ): List<SuspendedSessionRecord> {
        val targetIds = stateStore.selectTabIdsToSuspend(minActiveTabs)
        if (targetIds.isEmpty()) return emptyList()
        val now = clock()
        val suspended = mutableListOf<SuspendedSessionRecord>()
        for (tabId in targetIds) {
            val entry = entries[tabId] ?: continue
            // Keep form-data tabs within their 3-minute grace period unless caller forces eviction.
            if (respectFormDataGrace && entry.formDataPriorityUntilMs > now) continue
            val session = entry.session ?: continue
            entry.session = null
            entry.priority = EngineSessionAdapter.Priority.DEFAULT
            suspended += SuspendedSessionRecord(tabId = tabId, session = session)
            stateStore.updateTab(tabId) { it.copy(isEngineSessionLive = false) }
            onSessionSuspended(tabId)
        }
        return suspended
    }

    fun removeTab(tabId: String) {
        demotionJobs.remove(tabId)?.cancel()
        entries.remove(tabId)
    }

    fun clearAll() {
        demotionJobs.values.forEach { it.cancel() }
        demotionJobs.clear()
        entries.clear()
    }

    private fun schedulePriorityDemotion(
        tabId: String,
        session: EngineSessionAdapter,
    ) {
        demotionJobs.remove(tabId)?.cancel()
        demotionJobs[tabId] = scope.launch {
            delay(formDataPriorityDurationMs)
            val current = entries[tabId]
            if (current != null && current.session === session) {
                current.priority = EngineSessionAdapter.Priority.DEFAULT
                current.formDataPriorityUntilMs = 0L
                mainThreadDispatcher.run {
                    if (session.isOpen) {
                        session.setPriorityHint(EngineSessionAdapter.Priority.DEFAULT)
                    }
                }
            }
            demotionJobs.remove(tabId)
        }
    }

    internal companion object {
        const val FORM_DATA_PRIORITY_DURATION_MS = 180_000L
    }
}
