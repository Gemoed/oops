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
package com.common.lore.feature.extensions.impl.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.domain.extensions.ExtensionManagementUseCases
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionUpdateAttempt
import com.common.lore.core.model.data.PendingExtensionUpdate
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ExtensionDetailsUiState {
    data object Loading : ExtensionDetailsUiState
    data object NotFound : ExtensionDetailsUiState
    data class Content(
        val extension: Extension,
        val pendingUpdate: PendingExtensionUpdate? = null,
        val lastUpdateAttempt: ExtensionUpdateAttempt? = null,
        val showUpdaterInfoDialog: Boolean = false,
    ) : ExtensionDetailsUiState
}

@HiltViewModel(assistedFactory = ExtensionDetailsViewModel.Factory::class)
internal class ExtensionDetailsViewModel @AssistedInject constructor(
    @Assisted private val extensionId: String,
    extensionRepository: ExtensionRepository,
    private val managementUseCases: ExtensionManagementUseCases,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(extensionId: String): ExtensionDetailsViewModel
    }

    private val fetchedFallback = MutableStateFlow<Extension?>(null)
    private val showUpdaterInfo = MutableStateFlow(false)

    val uiState: StateFlow<ExtensionDetailsUiState> = combine(
        extensionRepository.extensions,
        fetchedFallback,
        extensionRepository.pendingUpdates,
        managementUseCases.observeLastUpdateAttempt(extensionId),
        showUpdaterInfo,
    ) { allExtensions, fallback, pendingUpdates, attempt, showInfo ->
        val ext = allExtensions.firstOrNull { it.id == extensionId } ?: fallback
        if (ext == null) {
            ExtensionDetailsUiState.Loading
        } else {
            ExtensionDetailsUiState.Content(
                extension = ext,
                pendingUpdate = pendingUpdates[extensionId],
                lastUpdateAttempt = attempt,
                showUpdaterInfoDialog = showInfo,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ExtensionDetailsUiState.Loading,
    )

    init {
        viewModelScope.launch {
            val loaded = managementUseCases.getExtensionById(extensionId)
            if (loaded != null) {
                fetchedFallback.value = loaded
            }
        }
    }

    fun onVersionLongPress() {
        val current = uiState.value as? ExtensionDetailsUiState.Content ?: return
        if (current.extension.isInstalled) {
            showUpdaterInfo.value = true
        }
    }

    fun onDismissUpdaterInfo() {
        showUpdaterInfo.value = false
    }

    fun onReviewPendingUpdate() {
        managementUseCases.reviewPendingUpdate(extensionId)
    }

    fun onDismissPendingUpdate() {
        managementUseCases.dismissPendingUpdate(extensionId)
    }
}
