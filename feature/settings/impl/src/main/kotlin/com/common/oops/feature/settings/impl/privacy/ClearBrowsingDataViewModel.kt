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
package com.common.oops.feature.settings.impl.privacy

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.domain.ClearBrowsingDataUseCase
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.model.telemetry.SettingsPane
import com.common.oops.core.model.telemetry.TelemetryMetric
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
internal data class ClearBrowsingDataUiState(
    val openTabCount: Int = 0,
    val historyCount: Int = 0,
    val isClearingData: Boolean = false,
    val isClearDataDialogOpen: Boolean = false,
    val selectedCategories: Set<BrowsingDataCategory> = BrowsingDataCategory.entries.toSet(),
)

internal sealed interface ClearBrowsingDataEvent {
    data class ShowClearDataResult(val success: Boolean) : ClearBrowsingDataEvent
}

@HiltViewModel
internal class ClearBrowsingDataViewModel @Inject constructor(
    private val clearBrowsingData: ClearBrowsingDataUseCase,
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) : ViewModel() {

    init {
        telemetryRecorder.recordSettingsPaneOpened(SettingsPane.CLEAR_BROWSING_DATA)
    }

    private data class ClearDataSelectionState(
        val selectedCategories: Set<BrowsingDataCategory> = BrowsingDataCategory.entries.toSet(),
        val isClearingData: Boolean = false,
        val isDialogOpen: Boolean = false,
    )

    private val selectionState = MutableStateFlow(ClearDataSelectionState())
    private val _events = MutableSharedFlow<ClearBrowsingDataEvent>(extraBufferCapacity = 8)
    val events: Flow<ClearBrowsingDataEvent> = _events.asSharedFlow()

    val uiState: StateFlow<ClearBrowsingDataUiState> = combine(
        clearBrowsingData.observeOpenTabCount().onStart { emit(0) },
        clearBrowsingData.observeHistoryCount().onStart { emit(0) },
        selectionState,
    ) { openTabCount, historyCount, selection ->
        ClearBrowsingDataUiState(
            openTabCount = openTabCount,
            historyCount = historyCount,
            isClearingData = selection.isClearingData,
            isClearDataDialogOpen = selection.isDialogOpen,
            selectedCategories = selection.selectedCategories,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ClearBrowsingDataUiState(),
    )

    fun onToggleCategory(category: BrowsingDataCategory) {
        selectionState.update { current ->
            if (current.isClearingData) return@update current
            val updatedCategories = current.selectedCategories.toMutableSet().apply {
                if (!add(category)) {
                    remove(category)
                }
            }
            current.copy(selectedCategories = updatedCategories)
        }
    }

    fun onOpenClearDataDialog() {
        selectionState.update { current ->
            if (current.isClearingData || current.selectedCategories.isEmpty()) {
                current
            } else {
                current.copy(isDialogOpen = true)
            }
        }
    }

    fun onDismissClearDataDialog() {
        selectionState.update { current ->
            if (current.isClearingData) current else current.copy(isDialogOpen = false)
        }
    }

    fun onConfirmClearData() {
        val snapshot = selectionState.value
        val categories = snapshot.selectedCategories
        if (categories.isEmpty() || snapshot.isClearingData) return
        selectionState.update { it.copy(isClearingData = true) }
        viewModelScope.launch {
            val result = clearBrowsingData(categories)
            if (result.isSuccess) {
                telemetryRecorder.recordUsage(TelemetryMetric.ClearBrowsingData)
            }
            selectionState.value = ClearDataSelectionState(
                selectedCategories = categories,
                isClearingData = false,
                isDialogOpen = false,
            )
            _events.tryEmit(ClearBrowsingDataEvent.ShowClearDataResult(success = result.isSuccess))
        }
    }
}
