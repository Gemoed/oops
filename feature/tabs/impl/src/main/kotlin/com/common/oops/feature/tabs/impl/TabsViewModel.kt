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
package com.common.oops.feature.tabs.impl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.domain.GetPartitionedTabsUseCase
import com.common.oops.core.domain.port.TabControlPort
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.data.AutoArchiveDuration
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class TabsViewModel @Inject constructor(
    private val controller: TabControlPort,
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
    userDataRepository: UserDataRepository,
) : ViewModel() {

    private var latestAutoArchiveDuration =
        userDataRepository.cachedUserData?.autoArchiveDuration ?: AutoArchiveDuration.DAYS_7
    private val _events = MutableSharedFlow<TabsEvent>(extraBufferCapacity = 16)
    val events: Flow<TabsEvent> = _events.asSharedFlow()

    val activeLoadingTabId: StateFlow<String?> = controller.activeLoadingTabId

    val uiState: StateFlow<TabsUiState> = combine(
        controller.tabsState,
        userDataRepository.userData,
    ) { snapshot, userData ->
        latestAutoArchiveDuration = userData.autoArchiveDuration
        buildTabsReadyState(
            snapshot = snapshot,
            autoArchiveDuration = userData.autoArchiveDuration,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = buildTabsReadyState(
            snapshot = controller.tabsState.value,
            autoArchiveDuration = latestAutoArchiveDuration,
        ),
    )

    private fun buildTabsReadyState(
        snapshot: BrowserTabsSnapshot,
        autoArchiveDuration: AutoArchiveDuration,
    ): TabsUiState.Ready {
        val partitioned = getPartitionedTabs(
            snapshot = snapshot,
            autoArchiveDuration = autoArchiveDuration,
        )
        val archivedIds = partitioned.archivedTabs.mapTo(hashSetOf()) { it.id }
        val openTabs = snapshot.tabs.filterNot {
            it.id in archivedIds || it.id in partitioned.expiredTabIds
        }
        val selectedId = partitioned.selectedTabId
        val selectedTab = openTabs.firstOrNull { it.id == selectedId }
        val orderedTabs = if (selectedTab != null) {
            openTabs.filterNot { it.id == selectedTab.id } + selectedTab
        } else {
            openTabs
        }
        return TabsUiState.Ready(
            tabs = orderedTabs,
            selectedTabId = selectedId,
        )
    }

    init {
        viewModelScope.launch {
            combine(
                controller.tabsState,
                userDataRepository.userData,
            ) { snapshot, userData ->
                getPartitionedTabs(
                    snapshot = snapshot,
                    autoArchiveDuration = userData.autoArchiveDuration,
                ).expiredTabIds
            }
                .distinctUntilChanged()
                .collect { expiredIds ->
                    if (expiredIds.isNotEmpty()) {
                        controller.purgeExpiredTabs(expiredIds)
                    }
                }
        }
    }

    fun onTabClick(tabId: String) {
        controller.selectTab(tabId)
        _events.tryEmit(TabsEvent.DismissSheet)
    }

    fun onCloseTab(tabId: String) {
        val snapshotBefore = controller.tabsState.value
        val wasPrivate = snapshotBefore.tabs.firstOrNull { it.id == tabId }?.isPrivate == true
        if (!controller.archiveTab(tabId)) return
        if (!wasPrivate) {
            _events.tryEmit(TabsEvent.ShowUndoSnackbar)
        }
        val remaining = getPartitionedTabs(
            snapshot = controller.tabsState.value,
            autoArchiveDuration = latestAutoArchiveDuration,
        )
        val openRemaining = remaining.activeTabs + remaining.privateTabs
        if (openRemaining.isEmpty()) {
            _events.tryEmit(TabsEvent.DismissSheet)
        } else if (controller.tabsState.value.selectedTabId == null) {
            val fallbackId = if (wasPrivate) {
                remaining.activeTabs.lastOrNull()?.id ?: remaining.privateTabs.lastOrNull()?.id
            } else {
                remaining.privateTabs.lastOrNull()?.id ?: remaining.activeTabs.lastOrNull()?.id
            }
            if (fallbackId != null) {
                controller.selectTab(fallbackId)
            }
        }
    }

    fun onClearAllTabs() {
        val currentTabs = (uiState.value as? TabsUiState.Ready)?.tabs
            ?: run {
                val partitioned = getPartitionedTabs(
                    snapshot = controller.tabsState.value,
                    autoArchiveDuration = latestAutoArchiveDuration,
                )
                partitioned.activeTabs + partitioned.privateTabs
            }
        val ids = currentTabs.mapTo(mutableSetOf()) { it.id }
        if (ids.isNotEmpty()) {
            controller.archiveTabs(ids)
            controller.clearUndoSnapshot()
        }
        _events.tryEmit(TabsEvent.DismissSheet)
    }

    fun onUndoClose() {
        controller.undoCloseTabs()
    }

    fun onUndoDismissed() {
        controller.clearUndoSnapshot()
    }
}
