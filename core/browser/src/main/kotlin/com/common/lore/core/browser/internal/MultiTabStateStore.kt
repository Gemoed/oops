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
package com.common.lore.core.browser.internal

import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.TabSummary
import java.util.UUID
import kotlin.math.abs

internal data class TabRecord(
    val id: String,
    val createdAtEpochMs: Long,
    val lastAccessedAtEpochMs: Long,
    val parentTabId: String? = null,
    val faviconUrl: String? = null,
    val thumbnailPath: String? = null,
    val serializedSessionState: String? = null,
    val isEngineSessionLive: Boolean = false,
    val isPrivate: Boolean = false,
    val sessionState: BrowserSessionState = BrowserSessionState(),
) {
    fun toTabSummary(): TabSummary = TabSummary(
        id = id,
        url = sessionState.currentUrl,
        title = sessionState.title,
        createdAtEpochMs = createdAtEpochMs,
        lastAccessedAtEpochMs = lastAccessedAtEpochMs,
        parentTabId = parentTabId,
        faviconUrl = faviconUrl,
        thumbnailPath = thumbnailPath,
        isEngineSessionLive = isEngineSessionLive,
        isPrivate = isPrivate,
    )

    fun toPersistedTab(orderIndex: Int, selectedTabId: String?): PersistedTab = PersistedTab(
        id = id,
        orderIndex = orderIndex,
        url = sessionState.currentUrl,
        title = sessionState.title,
        createdAtEpochMs = createdAtEpochMs,
        lastAccessedAtEpochMs = lastAccessedAtEpochMs,
        parentTabId = parentTabId,
        faviconUrl = faviconUrl,
        thumbnailPath = thumbnailPath,
        serializedSessionState = serializedSessionState,
        isSelected = id == selectedTabId,
    )
}

internal data class IndexedRemovedTab(
    val index: Int,
    val record: TabRecord,
)

internal data class UndoCloseSnapshot(
    val removedTabs: List<IndexedRemovedTab>,
    val previousSelectedTabId: String?,
)

/**
 * Pure Kotlin state machine for multi-tab ordering, `parentTabId` fallback, single/batch undo,
 * persistence hydration, and MRU=3 memory trimming (adapted from Firefox `TabListReducer` &
 * `TrimMemoryMiddleware`).
 */
internal class MultiTabStateStore(
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _tabs = mutableListOf<TabRecord>()
    var selectedTabId: String? = null
        private set

    private var undoSnapshot: UndoCloseSnapshot? = null

    val tabs: List<TabRecord>
        get() = _tabs.toList()

    fun getTab(tabId: String): TabRecord? = _tabs.firstOrNull { it.id == tabId }

    fun selectedTab(): TabRecord? = selectedTabId?.let(::getTab)

    fun openNewTab(
        url: String? = null,
        parentTabId: String? = null,
        select: Boolean = true,
        isPrivate: Boolean = false,
        tabId: String = UUID.randomUUID().toString(),
    ): TabRecord {
        val now = clock()
        val normalizedUrl = url?.takeIf { it.isNotBlank() }.orEmpty()
        val record = TabRecord(
            id = tabId,
            createdAtEpochMs = now,
            lastAccessedAtEpochMs = now,
            parentTabId = parentTabId?.takeIf { pid -> _tabs.any { it.id == pid } },
            isPrivate = isPrivate,
            sessionState = BrowserSessionState(
                currentUrl = normalizedUrl,
                isPrivate = isPrivate,
            ),
        )
        val insertIndex = if (record.parentTabId != null) {
            val parentIndex = _tabs.indexOfFirst { it.id == record.parentTabId }
            if (parentIndex >= 0) parentIndex + 1 else _tabs.size
        } else {
            _tabs.size
        }
        _tabs.add(insertIndex, record)
        if (select) {
            selectedTabId = record.id
        }
        return record
    }

    fun selectTab(tabId: String): Boolean {
        val index = _tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return false
        val now = clock()
        _tabs[index] = _tabs[index].copy(lastAccessedAtEpochMs = now)
        selectedTabId = tabId
        return true
    }

    fun updateTab(tabId: String, transform: (TabRecord) -> TabRecord): Boolean {
        val index = _tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return false
        _tabs[index] = transform(_tabs[index])
        return true
    }

    fun closeTab(tabId: String, selectParentIfExists: Boolean = true): TabRecord? {
        val index = _tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return null

        val previousSelected = selectedTabId
        val removed = _tabs.removeAt(index)
        undoSnapshot = if (removed.isPrivate) {
            null
        } else {
            UndoCloseSnapshot(
                removedTabs = listOf(IndexedRemovedTab(index = index, record = removed.copy(isEngineSessionLive = false))),
                previousSelectedTabId = previousSelected,
            )
        }

        relinkChildren(closedId = removed.id, fallbackParentId = removed.parentTabId)

        if (previousSelected == removed.id) {
            selectedTabId = findNewSelectedTabId(
                remaining = _tabs,
                closedIndex = index,
                parentTabId = removed.parentTabId,
                selectParentIfExists = selectParentIfExists,
                nowEpochMs = clock(),
            )
        }
        return removed
    }

    fun closeTabs(tabIds: Set<String>): List<TabRecord> {
        if (tabIds.isEmpty()) return emptyList()
        val previousSelected = selectedTabId
        val removedIndexed = mutableListOf<IndexedRemovedTab>()
        val removedRecords = mutableListOf<TabRecord>()

        _tabs.forEachIndexed { index, record ->
            if (record.id in tabIds) {
                removedIndexed += IndexedRemovedTab(index = index, record = record.copy(isEngineSessionLive = false))
                removedRecords += record
            }
        }
        if (removedIndexed.isEmpty()) return emptyList()

        val firstRemovedIndex = removedIndexed.first().index
        val closedSelectedParent = removedRecords.firstOrNull { it.id == previousSelected }?.parentTabId

        _tabs.removeAll { it.id in tabIds }
        for (removed in removedRecords) {
            relinkChildren(closedId = removed.id, fallbackParentId = removed.parentTabId)
        }

        val undoableRemoved = removedIndexed.filterNot { it.record.isPrivate }
        undoSnapshot = if (undoableRemoved.isEmpty()) {
            null
        } else {
            UndoCloseSnapshot(
                removedTabs = undoableRemoved,
                previousSelectedTabId = previousSelected,
            )
        }

        if (previousSelected != null && previousSelected in tabIds) {
            selectedTabId = findNewSelectedTabId(
                remaining = _tabs,
                closedIndex = firstRemovedIndex,
                parentTabId = closedSelectedParent,
                selectParentIfExists = true,
                nowEpochMs = clock(),
            )
        }
        return removedRecords
    }

    fun undoCloseTabs(): List<TabRecord> {
        val snapshot = undoSnapshot ?: return emptyList()
        undoSnapshot = null

        val restored = mutableListOf<TabRecord>()
        for ((index, record) in snapshot.removedTabs.sortedBy { it.index }) {
            if (_tabs.none { it.id == record.id }) {
                val safeIndex = index.coerceIn(0, _tabs.size)
                val updatedRecord = record.copy(isEngineSessionLive = false)
                _tabs.add(safeIndex, updatedRecord)
                restored += updatedRecord
            }
        }
        val targetSelected = snapshot.previousSelectedTabId
        if (targetSelected != null && _tabs.any { it.id == targetSelected }) {
            selectedTabId = targetSelected
        }
        return restored
    }

    fun purgeExpiredTabs(tabIds: Set<String>): List<TabRecord> {
        if (tabIds.isEmpty()) return emptyList()
        val removed = _tabs.filter { it.id in tabIds && it.id != selectedTabId }
        if (removed.isEmpty()) return emptyList()
        val removedIds = removed.mapTo(mutableSetOf()) { it.id }
        _tabs.removeAll { it.id in removedIds }
        for (record in removed) {
            relinkChildren(closedId = record.id, fallbackParentId = record.parentTabId)
        }
        return removed
    }

    fun restorePersistedSnapshot(persistedTabs: List<PersistedTab>) {
        _tabs.clear()
        undoSnapshot = null
        val sorted = persistedTabs.sortedBy { it.orderIndex }
        for (tab in sorted) {
            _tabs += TabRecord(
                id = tab.id,
                createdAtEpochMs = tab.createdAtEpochMs,
                lastAccessedAtEpochMs = tab.lastAccessedAtEpochMs,
                parentTabId = tab.parentTabId,
                faviconUrl = tab.faviconUrl,
                thumbnailPath = tab.thumbnailPath,
                serializedSessionState = tab.serializedSessionState,
                isEngineSessionLive = false,
                sessionState = BrowserSessionState(
                    currentUrl = tab.url,
                    title = tab.title,
                    hasPaintedFirstFrame = tab.url.isBlank(),
                ),
            )
        }
        val selectedFromPersistence = sorted.firstOrNull { it.isSelected }?.id
        selectedTabId = selectedFromPersistence?.takeIf { id -> _tabs.any { it.id == id } }
    }

    fun selectTabIdsToSuspend(minActiveTabs: Int = MIN_ACTIVE_TABS): List<String> = selectTabIdsToSuspend(tabs = _tabs, selectedTabId = selectedTabId, minActiveTabs = minActiveTabs)

    fun toTabsSnapshot(): BrowserTabsSnapshot = BrowserTabsSnapshot(
        tabs = _tabs.map { it.toTabSummary() },
        selectedTabId = selectedTabId,
    )

    fun toPersistedSnapshot(): List<PersistedTab> = _tabs
        .asSequence()
        .filterNot { it.isPrivate }
        .mapIndexed { index, record ->
            record.toPersistedTab(orderIndex = index, selectedTabId = selectedTabId)
        }
        .toList()

    fun toActiveSessionState(): BrowserSessionState = selectedTab()?.let { it.sessionState.copy(isPrivate = it.isPrivate) } ?: BrowserSessionState()

    fun hasPrivateTabs(): Boolean = _tabs.any { it.isPrivate }

    fun toActiveProgressState(): ActiveTabProgressState {
        val selectedId = selectedTabId
        val sessionState = selectedId?.let { getTab(it)?.sessionState } ?: BrowserSessionState()
        return ActiveTabProgressState(
            tabId = selectedId,
            isLoading = sessionState.isLoading,
            progress = sessionState.progress,
            hasPaintedFirstFrame = sessionState.hasPaintedFirstFrame,
            pagePaintSequence = sessionState.pagePaintSequence,
        )
    }

    fun toActiveNavigationState(): ActiveTabNavigationState {
        val selectedId = selectedTabId
        val record = selectedId?.let { getTab(it) }
        val sessionState = record?.sessionState ?: BrowserSessionState()
        return ActiveTabNavigationState(
            tabId = selectedId,
            url = sessionState.currentUrl,
            title = sessionState.title,
            isPrivate = record?.isPrivate ?: false,
            canGoBack = sessionState.canGoBack,
            canGoForward = sessionState.canGoForward,
            isSecure = sessionState.isSecure,
            isDesktopMode = sessionState.isDesktopMode,
            zoomLevel = sessionState.zoomPercent,
            isFullscreen = sessionState.isFullscreen,
            findInPage = sessionState.findInPage,
            error = sessionState.error,
        )
    }

    private fun relinkChildren(closedId: String, fallbackParentId: String?) {
        val validFallback = fallbackParentId?.takeIf { it != closedId }
        for (i in _tabs.indices) {
            if (_tabs[i].parentTabId == closedId) {
                _tabs[i] = _tabs[i].copy(parentTabId = validFallback)
            }
        }
    }

    internal companion object {
        const val MIN_ACTIVE_TABS = 3
        const val ACTIVE_INACTIVITY_MS = 86_400_000L

        fun isActiveForSelection(tab: TabRecord, nowEpochMs: Long): Boolean {
            val lastActive = maxOf(tab.lastAccessedAtEpochMs, tab.createdAtEpochMs)
            return nowEpochMs - lastActive <= ACTIVE_INACTIVITY_MS
        }

        fun findNewSelectedTabId(
            remaining: List<TabRecord>,
            closedIndex: Int,
            parentTabId: String?,
            selectParentIfExists: Boolean,
            nowEpochMs: Long,
        ): String? {
            if (remaining.isEmpty()) return null
            val activeIndices = remaining.indices.filter { isActiveForSelection(remaining[it], nowEpochMs) }
            if (activeIndices.isEmpty()) return null

            if (selectParentIfExists && parentTabId != null) {
                val parent = activeIndices.firstOrNull { remaining[it].id == parentTabId }
                if (parent != null) return remaining[parent].id
            }

            if (closedIndex in activeIndices) return remaining[closedIndex].id
            if ((closedIndex - 1) in activeIndices) return remaining[closedIndex - 1].id

            val nearestIndex = activeIndices.minBy { abs(it - closedIndex) }
            return remaining[nearestIndex].id
        }

        fun selectTabIdsToSuspend(
            tabs: List<TabRecord>,
            selectedTabId: String?,
            minActiveTabs: Int = MIN_ACTIVE_TABS,
        ): List<String> = tabs
            .asSequence()
            .filter { it.isEngineSessionLive && it.id != selectedTabId }
            .sortedByDescending { maxOf(it.lastAccessedAtEpochMs, it.createdAtEpochMs) }
            .drop(minActiveTabs.coerceAtLeast(0))
            .map { it.id }
            .toList()
    }
}
