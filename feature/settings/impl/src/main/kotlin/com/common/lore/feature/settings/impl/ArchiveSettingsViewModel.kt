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
package com.common.lore.feature.settings.impl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.data.repository.TabRepository
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.TabSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ArchiveSettingsUiState {
    data object Loading : ArchiveSettingsUiState

    data class Success(
        val archivedTabs: List<TabSummary>,
    ) : ArchiveSettingsUiState
}

@HiltViewModel
class ArchiveSettingsViewModel @Inject constructor(
    private val tabRepository: TabRepository,
    userDataRepository: UserDataRepository,
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
) : ViewModel() {
    val uiState: StateFlow<ArchiveSettingsUiState> = combine(
        tabRepository.tabs,
        userDataRepository.userData,
    ) { persistedTabs, userData ->
        val summaries = persistedTabs.map { tab ->
            TabSummary(
                id = tab.id,
                url = tab.url,
                title = tab.title,
                createdAtEpochMs = tab.createdAtEpochMs,
                lastAccessedAtEpochMs = tab.lastAccessedAtEpochMs,
                parentTabId = tab.parentTabId,
                faviconUrl = tab.faviconUrl,
                thumbnailPath = tab.thumbnailPath,
            )
        }
        val snapshot = BrowserTabsSnapshot(
            tabs = summaries,
            selectedTabId = persistedTabs.firstOrNull { it.isSelected }?.id,
        )
        val partitioned = getPartitionedTabs(
            snapshot = snapshot,
            autoArchiveDuration = userData.autoArchiveDuration,
        )
        ArchiveSettingsUiState.Success(archivedTabs = partitioned.archivedTabs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArchiveSettingsUiState.Loading,
    )

    fun onDeleteArchivedTab(tabId: String) {
        viewModelScope.launch {
            tabRepository.deleteTabs(setOf(tabId))
        }
    }

    fun onClearArchive() {
        val archivedIds = (uiState.value as? ArchiveSettingsUiState.Success)
            ?.archivedTabs
            ?.map { it.id }
            ?.toSet()
            .orEmpty()
        if (archivedIds.isEmpty()) return
        viewModelScope.launch {
            tabRepository.deleteTabs(archivedIds)
        }
    }
}
