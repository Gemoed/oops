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

import com.common.oops.core.model.browser.ActiveTabProgressState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Isolates high-frequency transient load progress (`0..100`), loading flags, and first-paint
 * state from [MultiTabStateStore] and room persistence snapshots so progress ticks never
 * allocate tab lists or trigger database autosaves.
 */
internal class ActiveTabProgressPublisher {

    data class TabProgressSnapshot(
        val isLoading: Boolean = false,
        val progress: Int = 0,
        val hasPaintedFirstFrame: Boolean = true,
        val pagePaintSequence: Int = 0,
    )

    private val perTabProgress = ConcurrentHashMap<String, TabProgressSnapshot>()
    private val publishLock = Any()

    private val _activeProgressState = MutableStateFlow(ActiveTabProgressState())
    val activeProgressState: StateFlow<ActiveTabProgressState> = _activeProgressState.asStateFlow()

    fun snapshotFor(tabId: String): TabProgressSnapshot = perTabProgress[tabId] ?: TabProgressSnapshot()

    fun onPageStart(
        tabId: String,
        progressStart: Int,
        isSelectedTab: () -> Boolean,
    ) {
        updateTabProgress(tabId, isSelectedTab) { current ->
            current.copy(
                isLoading = true,
                progress = progressStart.coerceIn(0, 100),
            )
        }
    }

    fun onProgressChange(
        tabId: String,
        progress: Int,
        isSelectedTab: () -> Boolean,
    ) {
        val clamped = progress.coerceIn(0, 100)
        updateTabProgress(tabId, isSelectedTab) { current ->
            if (current.progress == clamped) current else current.copy(progress = clamped)
        }
    }

    fun onPageStop(
        tabId: String,
        success: Boolean,
        hasRealPage: Boolean,
        progressStop: Int,
        isSelectedTab: () -> Boolean,
    ) {
        updateTabProgress(tabId, isSelectedTab) { current ->
            current.copy(
                isLoading = false,
                progress = progressStop.coerceIn(0, 100),
                hasPaintedFirstFrame = if (success && hasRealPage) true else current.hasPaintedFirstFrame,
            )
        }
    }

    fun onFirstFramePainted(
        tabId: String,
        isSelectedTab: () -> Boolean,
    ) {
        updateTabProgress(tabId, isSelectedTab) { current ->
            current.copy(
                hasPaintedFirstFrame = true,
                pagePaintSequence = current.pagePaintSequence + 1,
            )
        }
    }

    fun onLoadError(
        tabId: String,
        isSelectedTab: () -> Boolean,
    ) {
        updateTabProgress(tabId, isSelectedTab) { current ->
            current.copy(
                isLoading = false,
                hasPaintedFirstFrame = true,
            )
        }
    }

    fun setHasPaintedFirstFrame(
        tabId: String,
        hasPaintedFirstFrame: Boolean,
        isSelectedTab: () -> Boolean,
    ) {
        updateTabProgress(tabId, isSelectedTab) { current ->
            if (current.hasPaintedFirstFrame == hasPaintedFirstFrame) {
                current
            } else {
                current.copy(hasPaintedFirstFrame = hasPaintedFirstFrame)
            }
        }
    }

    fun onTabSelected(
        tabId: String?,
        defaultHasPaintedFirstFrame: Boolean = true,
    ) {
        synchronized(publishLock) {
            if (tabId == null) {
                val empty = ActiveTabProgressState()
                if (_activeProgressState.value != empty) {
                    _activeProgressState.value = empty
                }
                return
            }
            val entry = perTabProgress.getOrPut(tabId) {
                TabProgressSnapshot(hasPaintedFirstFrame = defaultHasPaintedFirstFrame)
            }
            val next = ActiveTabProgressState(
                tabId = tabId,
                isLoading = entry.isLoading,
                progress = entry.progress,
                hasPaintedFirstFrame = entry.hasPaintedFirstFrame,
                pagePaintSequence = entry.pagePaintSequence,
            )
            if (_activeProgressState.value != next) {
                _activeProgressState.value = next
            }
        }
    }

    fun removeTabs(
        tabIds: Collection<String>,
        nextSelectedTabId: String?,
        nextDefaultHasPaintedFirstFrame: Boolean = true,
    ) {
        for (id in tabIds) {
            perTabProgress.remove(id)
        }
        onTabSelected(nextSelectedTabId, nextDefaultHasPaintedFirstFrame)
    }

    fun resetAll(
        initialEntries: Map<String, TabProgressSnapshot>,
        selectedTabId: String?,
    ) {
        synchronized(publishLock) {
            perTabProgress.clear()
            perTabProgress.putAll(initialEntries)
            onTabSelected(selectedTabId, defaultHasPaintedFirstFrame = true)
        }
    }

    fun onTabsRestored(
        restoredEntries: Map<String, TabProgressSnapshot>,
        selectedTabId: String?,
    ) {
        synchronized(publishLock) {
            perTabProgress.putAll(restoredEntries)
            onTabSelected(selectedTabId, defaultHasPaintedFirstFrame = true)
        }
    }

    private inline fun updateTabProgress(
        tabId: String,
        isSelectedTab: () -> Boolean,
        crossinline transform: (TabProgressSnapshot) -> TabProgressSnapshot,
    ) {
        val updated = perTabProgress.compute(tabId) { _, existing ->
            transform(existing ?: TabProgressSnapshot())
        } ?: return
        if (!isSelectedTab()) return
        synchronized(publishLock) {
            if (!isSelectedTab()) return
            val next = ActiveTabProgressState(
                tabId = tabId,
                isLoading = updated.isLoading,
                progress = updated.progress,
                hasPaintedFirstFrame = updated.hasPaintedFirstFrame,
                pagePaintSequence = updated.pagePaintSequence,
            )
            if (_activeProgressState.value != next) {
                _activeProgressState.value = next
            }
        }
    }
}
