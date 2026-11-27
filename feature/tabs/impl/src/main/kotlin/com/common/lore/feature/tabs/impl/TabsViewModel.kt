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
package com.common.lore.feature.tabs.impl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.feature.tabs.impl.components.TabBrowsingMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

sealed interface TabsUiState {
    data class Ready(
        val activeTabs: List<TabSummary> = emptyList(),
        val archivedTabs: List<TabSummary> = emptyList(),
        val privateTabs: List<TabSummary> = emptyList(),
        val selectedTabId: String? = null,
        val selectedMode: TabBrowsingMode = TabBrowsingMode.NORMAL,
        val isArchivedExpanded: Boolean = false,
        val isGridView: Boolean = false,
    ) : TabsUiState
}

sealed interface TabsEvent {
    data object DismissSheet : TabsEvent
    data class ShowUndoSnackbar(val message: String) : TabsEvent
}

@HiltViewModel
class TabsViewModel @Inject constructor(
    private val controller: BrowserController,
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
    userDataRepository: UserDataRepository,
) : ViewModel() {

    private val isArchivedExpanded = MutableStateFlow(false)
    private val isGridView = MutableStateFlow(false)
    private val userSelectedMode = MutableStateFlow<TabBrowsingMode?>(null)
    private val _events = MutableSharedFlow<TabsEvent>(extraBufferCapacity = 16)
    val events: Flow<TabsEvent> = _events.asSharedFlow()

    val uiState: StateFlow<TabsUiState> = combine(
        controller.tabsState,
        userDataRepository.userData,
        isArchivedExpanded,
        userSelectedMode,
        isGridView,
    ) { snapshot, userData, expanded, modeOverride, gridView ->
        val partitioned = getPartitionedTabs(
            snapshot = snapshot,
            autoArchiveDuration = userData.autoArchiveDuration,
        )
        if (partitioned.expiredTabIds.isNotEmpty()) {
            controller.purgeExpiredTabs(partitioned.expiredTabIds)
        }
        val activeTabIsPrivate = snapshot.tabs
            .firstOrNull { it.id == snapshot.selectedTabId }
            ?.isPrivate == true
        val effectiveMode = modeOverride ?: if (activeTabIsPrivate) {
            TabBrowsingMode.PRIVATE
        } else {
            TabBrowsingMode.NORMAL
        }
        TabsUiState.Ready(
            activeTabs = partitioned.activeTabs,
            archivedTabs = partitioned.archivedTabs,
            privateTabs = partitioned.privateTabs,
            selectedTabId = partitioned.selectedTabId,
            selectedMode = effectiveMode,
            isArchivedExpanded = expanded,
            isGridView = gridView,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TabsUiState.Ready(),
    )

    fun onSelectMode(mode: TabBrowsingMode) {
        userSelectedMode.value = mode
    }

    fun onToggleViewMode() {
        isGridView.update { !it }
    }

    fun onNewTabClick() {
        val currentMode = (uiState.value as? TabsUiState.Ready)?.selectedMode ?: TabBrowsingMode.NORMAL
        val isPrivate = currentMode == TabBrowsingMode.PRIVATE
        controller.openNewTab(
            url = null,
            parentTabId = null,
            select = true,
            isPrivate = isPrivate,
        )
        _events.tryEmit(TabsEvent.DismissSheet)
    }

    fun onTabClick(tabId: String) {
        controller.selectTab(tabId)
        _events.tryEmit(TabsEvent.DismissSheet)
    }

    fun onCloseTab(tabId: String) {
        val wasPrivate = controller.tabsState.value.tabs.firstOrNull { it.id == tabId }?.isPrivate == true
        if (!controller.closeTab(tabId)) return
        if (!wasPrivate) {
            _events.tryEmit(TabsEvent.ShowUndoSnackbar("Tab closed"))
            val remainingActive = getPartitionedTabs(controller.tabsState.value).activeTabs
            if (remainingActive.isEmpty()) {
                _events.tryEmit(TabsEvent.DismissSheet)
            }
        }
    }

    fun onClearAllTabsInMode() {
        val currentReady = uiState.value as? TabsUiState.Ready ?: return
        val targetTabs = if (currentReady.selectedMode == TabBrowsingMode.PRIVATE) {
            currentReady.privateTabs
        } else {
            currentReady.activeTabs
        }
        if (targetTabs.isEmpty()) return
        val closedCount = controller.closeTabs(targetTabs.mapTo(mutableSetOf()) { it.id })
        if (closedCount > 0 && currentReady.selectedMode == TabBrowsingMode.NORMAL) {
            val message = if (closedCount == 1) {
                "Tab closed"
            } else {
                "Closed $closedCount tabs"
            }
            _events.tryEmit(TabsEvent.ShowUndoSnackbar(message))
        }
    }

    fun onToggleArchivedExpanded() {
        isArchivedExpanded.update { !it }
    }

    fun onRestoreArchivedTab(tabId: String) {
        controller.selectTab(tabId)
        _events.tryEmit(TabsEvent.DismissSheet)
    }

    fun onCloseArchivedTab(tabId: String) {
        if (controller.closeTab(tabId)) {
            _events.tryEmit(TabsEvent.ShowUndoSnackbar("Tab closed"))
        }
    }

    fun onClearAllArchivedTabs() {
        val archivedIds = getPartitionedTabs(controller.tabsState.value)
            .archivedTabs
            .mapTo(mutableSetOf()) { it.id }
        val closedCount = controller.closeTabs(archivedIds)
        if (closedCount > 0) {
            isArchivedExpanded.value = false
            val message = if (closedCount == 1) {
                "Cleared 1 archived tab"
            } else {
                "Cleared $closedCount archived tabs"
            }
            _events.tryEmit(TabsEvent.ShowUndoSnackbar(message))
        }
    }

    fun onUndoClose() {
        controller.undoCloseTabs()
    }
}
