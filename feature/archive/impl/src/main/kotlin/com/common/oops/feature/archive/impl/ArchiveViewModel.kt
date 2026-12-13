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
package com.common.oops.feature.archive.impl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.domain.GetPartitionedTabsUseCase
import com.common.oops.core.domain.TabLifecyclePolicy
import com.common.oops.core.domain.port.TabControlPort
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.model.data.AutoArchiveDuration
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import javax.inject.Inject

/**
 * ViewModel for the archived tabs manager, supporting chronological grouping, search filtering,
 * single-tab restoration, undoable deletion, and bulk archive clearance.
 */
@HiltViewModel
class ArchiveViewModel internal constructor(
    private val browserController: TabControlPort,
    userDataRepository: UserDataRepository,
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
    defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val calendarProvider: () -> Calendar = { Calendar.getInstance() },
) : ViewModel() {

    @Inject
    constructor(
        browserController: TabControlPort,
        userDataRepository: UserDataRepository,
        getPartitionedTabs: GetPartitionedTabsUseCase,
        @Dispatcher(OopsDispatchers.Default) defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    ) : this(
        browserController = browserController,
        userDataRepository = userDataRepository,
        getPartitionedTabs = getPartitionedTabs,
        defaultDispatcher = defaultDispatcher,
        calendarProvider = { Calendar.getInstance() },
    )

    private var latestAutoArchiveDuration: AutoArchiveDuration =
        userDataRepository.cachedUserData?.autoArchiveDuration ?: AutoArchiveDuration.HOURS_24

    private val searchQuery = MutableStateFlow("")
    private val _events = MutableSharedFlow<ArchiveEvent>(extraBufferCapacity = 16)
    val events: Flow<ArchiveEvent> = _events.asSharedFlow()

    private val initialUiState: ArchiveUiState = userDataRepository.cachedUserData?.let { cached ->
        buildReadyState(
            snapshot = browserController.tabsState.value,
            autoArchiveDuration = cached.autoArchiveDuration,
            query = "",
        )
    } ?: ArchiveUiState.Loading

    val uiState: StateFlow<ArchiveUiState> = combine(
        browserController.tabsState,
        userDataRepository.userData.map { it.autoArchiveDuration }.distinctUntilChanged(),
        searchQuery,
    ) { snapshot, autoArchiveDuration, query ->
        latestAutoArchiveDuration = autoArchiveDuration
        buildReadyState(
            snapshot = snapshot,
            autoArchiveDuration = autoArchiveDuration,
            query = query,
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = initialUiState,
        )

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun onClearSearch() {
        searchQuery.value = ""
    }

    fun onRestoreArchivedTab(tabId: String) {
        browserController.selectTab(tabId)
        _events.tryEmit(ArchiveEvent.OpenRestoredTab)
    }

    fun onDeleteArchivedTab(tab: TabSummary) {
        val closed = browserController.closeTabs(setOf(tab.id))
        if (closed > 0) {
            val label = OopsUrlUtils.extractDisplayHost(tab.url).ifBlank { tab.title }
            _events.tryEmit(ArchiveEvent.ShowDeletedUndo(itemLabel = label))
        }
    }

    fun onUndoDelete() {
        browserController.undoCloseTabs()
    }

    fun onClearArchive() {
        val archivedIds = getPartitionedTabs(
            snapshot = browserController.tabsState.value,
            autoArchiveDuration = latestAutoArchiveDuration,
            nowEpochMs = calendarProvider().timeInMillis,
        ).archivedTabs.mapTo(mutableSetOf()) { it.id }
        if (archivedIds.isEmpty()) return
        val closed = browserController.closeTabs(archivedIds)
        if (closed > 0) {
            _events.tryEmit(ArchiveEvent.ShowCleared)
        }
    }

    private fun buildReadyState(
        snapshot: BrowserTabsSnapshot,
        autoArchiveDuration: AutoArchiveDuration,
        query: String,
    ): ArchiveUiState.Ready {
        val archived = getPartitionedTabs(
            snapshot = snapshot,
            autoArchiveDuration = autoArchiveDuration,
            nowEpochMs = calendarProvider().timeInMillis,
        ).archivedTabs
            .sortedByDescending { tab ->
                TabLifecyclePolicy.lastActiveTime(tab.createdAtEpochMs, tab.lastAccessedAtEpochMs)
            }

        val trimmedQuery = query.trim()
        val filtered = if (trimmedQuery.isEmpty()) {
            archived
        } else {
            archived.filter { tab ->
                tab.title.contains(trimmedQuery, ignoreCase = true) ||
                    tab.url.contains(trimmedQuery, ignoreCase = true)
            }
        }

        val classifier = ArchiveTimeGroup.Classifier(calendarProvider)
        val grouped = filtered.groupBy { tab ->
            classifier.groupFor(
                TabLifecyclePolicy.lastActiveTime(tab.createdAtEpochMs, tab.lastAccessedAtEpochMs),
            )
        }
        val sections = ArchiveTimeGroup.entries.mapNotNull { group ->
            val items = grouped[group]
            if (items.isNullOrEmpty()) null else ArchiveTimeGroupSection(group = group, tabs = items)
        }

        return ArchiveUiState.Ready(
            query = query,
            hasAnyArchivedTabs = archived.isNotEmpty(),
            sections = sections,
        )
    }
}
