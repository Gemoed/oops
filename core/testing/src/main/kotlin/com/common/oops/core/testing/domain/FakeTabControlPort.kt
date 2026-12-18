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
package com.common.oops.core.testing.domain

import com.common.oops.core.domain.port.TabControlPort
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.TabSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure JVM test double for [TabControlPort] without browser-engine dependencies.
 */
class FakeTabControlPort : TabControlPort {
    val mutableTabsState = MutableStateFlow(BrowserTabsSnapshot())
    override val tabsState: StateFlow<BrowserTabsSnapshot> = mutableTabsState.asStateFlow()

    val mutableActiveLoadingTabId = MutableStateFlow<String?>(null)
    override val activeLoadingTabId: StateFlow<String?> = mutableActiveLoadingTabId.asStateFlow()

    val openedUrls = mutableListOf<String>()
    val selectedTabCalls = mutableListOf<String>()
    val closedTabIds = mutableListOf<String>()
    val closedBatchHistory = mutableListOf<Set<String>>()
    val archivedTabIds = mutableListOf<String>()
    val archivedBatchHistory = mutableListOf<Set<String>>()
    val purgedBatches = mutableListOf<Set<String>>()
    var undoCloseCount = 0
    var clearUndoSnapshotCount = 0

    private var undoRemovedTabs: List<TabSummary> = emptyList()
    private var undoPreviousSelectedId: String? = null

    override fun selectTab(tabId: String) {
        selectedTabCalls += tabId
        val snapshot = mutableTabsState.value
        val index = snapshot.tabs.indexOfFirst { it.id == tabId }
        if (index >= 0) {
            val updated = snapshot.tabs.toMutableList()
            val target = updated[index]
            if (target.isArchived) {
                updated[index] = target.copy(isArchived = false)
            }
            mutableTabsState.value = snapshot.copy(tabs = updated, selectedTabId = tabId)
        }
    }

    override fun archiveTab(tabId: String, selectParentIfExists: Boolean): Boolean {
        val current = mutableTabsState.value
        val index = current.tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return false
        val target = current.tabs[index]
        if (target.isArchived) return false
        archivedTabIds += tabId
        undoRemovedTabs = if (target.isPrivate) emptyList() else listOf(target)
        undoPreviousSelectedId = if (target.id == current.selectedTabId) current.selectedTabId else null
        val shouldArchive = !target.isPrivate &&
            target.url.isNotBlank() &&
            !target.url.equals("about:blank", ignoreCase = true)
        val remaining = current.tabs.toMutableList()
        if (shouldArchive) {
            remaining[index] = target.copy(isArchived = true)
        } else {
            remaining.removeAt(index)
        }
        val nextSelected = if (current.selectedTabId == tabId) {
            remaining.lastOrNull { !it.isArchived && it.isPrivate == target.isPrivate }?.id
        } else {
            current.selectedTabId
        }
        mutableTabsState.value = current.copy(tabs = remaining, selectedTabId = nextSelected)
        return true
    }

    override fun archiveTabs(tabIds: Set<String>): Int {
        val current = mutableTabsState.value
        val affected = current.tabs.filter { it.id in tabIds && !it.isArchived }
        if (affected.isEmpty()) return 0
        archivedBatchHistory += tabIds
        val undoable = affected.filterNot { it.isPrivate }
        undoRemovedTabs = undoable
        undoPreviousSelectedId = current.selectedTabId?.takeIf { sel -> undoable.any { it.id == sel } }
        val remaining = current.tabs.mapNotNull { tab ->
            if (tab.id !in tabIds || tab.isArchived) {
                tab
            } else if (!tab.isPrivate && tab.url.isNotBlank() && !tab.url.equals("about:blank", ignoreCase = true)) {
                tab.copy(isArchived = true)
            } else {
                null
            }
        }
        val nextSelected = if (current.selectedTabId in tabIds) {
            val closedPrivate = affected.firstOrNull { it.id == current.selectedTabId }?.isPrivate ?: false
            remaining.lastOrNull { !it.isArchived && it.isPrivate == closedPrivate }?.id
        } else {
            current.selectedTabId
        }
        mutableTabsState.value = current.copy(tabs = remaining, selectedTabId = nextSelected)
        return affected.size
    }

    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean {
        val current = mutableTabsState.value
        val target = current.tabs.firstOrNull { it.id == tabId } ?: return false
        closedTabIds += tabId
        undoRemovedTabs = if (target.isPrivate) emptyList() else listOf(target)
        undoPreviousSelectedId = if (target.id == current.selectedTabId) current.selectedTabId else null
        val remaining = current.tabs.filterNot { it.id == tabId }
        val nextSelected = if (current.selectedTabId == tabId) {
            remaining.lastOrNull { it.isPrivate == target.isPrivate }?.id
        } else {
            current.selectedTabId
        }
        mutableTabsState.value = current.copy(tabs = remaining, selectedTabId = nextSelected)
        return true
    }

    override fun closeTabs(tabIds: Set<String>): Int {
        val current = mutableTabsState.value
        val removed = current.tabs.filter { it.id in tabIds }
        if (removed.isEmpty()) return 0
        closedBatchHistory += tabIds
        val undoable = removed.filterNot { it.isPrivate }
        undoRemovedTabs = undoable
        undoPreviousSelectedId = current.selectedTabId?.takeIf { sel -> undoable.any { it.id == sel } }
        val remaining = current.tabs.filterNot { it.id in tabIds }
        val nextSelected = if (current.selectedTabId in tabIds) {
            val closedPrivate = removed.firstOrNull { it.id == current.selectedTabId }?.isPrivate ?: false
            remaining.lastOrNull { it.isPrivate == closedPrivate }?.id
        } else {
            current.selectedTabId
        }
        mutableTabsState.value = current.copy(tabs = remaining, selectedTabId = nextSelected)
        return removed.size
    }

    override fun undoCloseTabs(): Boolean {
        undoCloseCount++
        if (undoRemovedTabs.isEmpty()) return false
        val current = mutableTabsState.value
        val restoredIds = undoRemovedTabs.mapTo(hashSetOf()) { it.id }
        val combined = current.tabs.filterNot { it.id in restoredIds } + undoRemovedTabs
        val selected = undoPreviousSelectedId?.takeIf { id -> combined.any { it.id == id && !it.isArchived } }
            ?: current.selectedTabId
        mutableTabsState.value = BrowserTabsSnapshot(tabs = combined, selectedTabId = selected)
        undoRemovedTabs = emptyList()
        undoPreviousSelectedId = null
        return true
    }

    override fun clearUndoSnapshot() {
        clearUndoSnapshotCount++
        undoRemovedTabs = emptyList()
        undoPreviousSelectedId = null
    }

    override fun purgeExpiredTabs(tabIds: Set<String>) {
        if (tabIds.isEmpty()) return
        purgedBatches += tabIds
        val current = mutableTabsState.value
        mutableTabsState.value = current.copy(
            tabs = current.tabs.filterNot { it.id in tabIds && it.id != current.selectedTabId },
        )
    }

    override fun openUrlInActiveOrNewTab(url: String) {
        openedUrls += url
    }
}
