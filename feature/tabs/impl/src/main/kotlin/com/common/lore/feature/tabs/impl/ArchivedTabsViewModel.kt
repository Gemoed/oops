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
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.model.browser.TabSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface ArchivedTabsUiState {
    data object Loading : ArchivedTabsUiState

    data class Success(
        val archivedTabs: List<TabSummary>,
    ) : ArchivedTabsUiState
}

sealed interface ArchivedTabsEvent {
    data object OpenRestoredTab : ArchivedTabsEvent
}

@HiltViewModel
class ArchivedTabsViewModel @Inject constructor(
    private val browserController: BrowserController,
    userDataRepository: UserDataRepository,
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
    @Dispatcher(LoreDispatchers.Default) defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val _events = MutableSharedFlow<ArchivedTabsEvent>(extraBufferCapacity = 8)
    val events: Flow<ArchivedTabsEvent> = _events.asSharedFlow()

    private val initialUiState: ArchivedTabsUiState = userDataRepository.cachedUserData?.let { cached ->
        val partitioned = getPartitionedTabs(
            snapshot = browserController.tabsState.value,
            autoArchiveDuration = cached.autoArchiveDuration,
        )
        ArchivedTabsUiState.Success(archivedTabs = partitioned.archivedTabs)
    } ?: ArchivedTabsUiState.Loading

    val uiState: StateFlow<ArchivedTabsUiState> = combine(
        browserController.tabsState,
        userDataRepository.userData.map { it.autoArchiveDuration }.distinctUntilChanged(),
    ) { snapshot, autoArchiveDuration ->
        val partitioned = getPartitionedTabs(
            snapshot = snapshot,
            autoArchiveDuration = autoArchiveDuration,
        )
        ArchivedTabsUiState.Success(archivedTabs = partitioned.archivedTabs)
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = initialUiState,
        )

    fun onRestoreArchivedTab(tabId: String) {
        browserController.selectTab(tabId)
        _events.tryEmit(ArchivedTabsEvent.OpenRestoredTab)
    }

    fun onDeleteArchivedTab(tabId: String) {
        browserController.closeTabs(setOf(tabId))
    }

    fun onClearArchive() {
        val archivedIds = (uiState.value as? ArchivedTabsUiState.Success)
            ?.archivedTabs
            ?.mapTo(mutableSetOf()) { it.id }
            .orEmpty()
        if (archivedIds.isEmpty()) return
        browserController.closeTabs(archivedIds)
    }
}
