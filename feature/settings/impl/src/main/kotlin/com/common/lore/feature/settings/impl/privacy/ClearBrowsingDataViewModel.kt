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
package com.common.lore.feature.settings.impl.privacy

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.domain.ClearBrowsingDataUseCase
import com.common.lore.core.model.data.BrowsingDataCategory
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
)

internal sealed interface ClearBrowsingDataEvent {
    data class ShowClearDataResult(val success: Boolean) : ClearBrowsingDataEvent
}

@HiltViewModel
internal class ClearBrowsingDataViewModel @Inject constructor(
    private val clearBrowsingData: ClearBrowsingDataUseCase,
) : ViewModel() {

    private data class DialogState(
        val isClearingData: Boolean = false,
        val isDialogOpen: Boolean = false,
    )

    private val dialogState = MutableStateFlow(DialogState())
    private val _events = MutableSharedFlow<ClearBrowsingDataEvent>(extraBufferCapacity = 8)
    val events: Flow<ClearBrowsingDataEvent> = _events.asSharedFlow()

    val uiState: StateFlow<ClearBrowsingDataUiState> = combine(
        clearBrowsingData.observeOpenTabCount().onStart { emit(0) },
        clearBrowsingData.observeHistoryCount().onStart { emit(0) },
        dialogState,
    ) { openTabCount, historyCount, dialog ->
        ClearBrowsingDataUiState(
            openTabCount = openTabCount,
            historyCount = historyCount,
            isClearingData = dialog.isClearingData,
            isClearDataDialogOpen = dialog.isDialogOpen,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ClearBrowsingDataUiState(),
    )

    fun onOpenClearDataDialog() {
        dialogState.update { it.copy(isDialogOpen = true) }
    }

    fun onDismissClearDataDialog() {
        if (dialogState.value.isClearingData) return
        dialogState.update { it.copy(isDialogOpen = false) }
    }

    fun onConfirmClearData(categories: Set<BrowsingDataCategory>) {
        if (categories.isEmpty() || dialogState.value.isClearingData) return
        dialogState.update { it.copy(isClearingData = true) }
        viewModelScope.launch {
            val result = clearBrowsingData(categories)
            dialogState.value = DialogState(isClearingData = false, isDialogOpen = false)
            _events.tryEmit(ClearBrowsingDataEvent.ShowClearDataResult(success = result.isSuccess))
        }
    }
}
