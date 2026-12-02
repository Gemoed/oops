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
package com.common.lore.feature.extensions.impl.installed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.domain.extensions.ExtensionManagementUseCases
import com.common.lore.core.model.data.Extension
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

sealed interface InstalledExtensionUiState {
    data object Loading : InstalledExtensionUiState
    data object NotFound : InstalledExtensionUiState
    data class Content(
        val extension: Extension,
        val pendingUpdate: PendingExtensionUpdate? = null,
        val showRemoveDialog: Boolean = false,
    ) : InstalledExtensionUiState
}

@HiltViewModel(assistedFactory = InstalledExtensionViewModel.Factory::class)
internal class InstalledExtensionViewModel @AssistedInject constructor(
    @Assisted private val extensionId: String,
    extensionRepository: ExtensionRepository,
    private val managementUseCases: ExtensionManagementUseCases,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(extensionId: String): InstalledExtensionViewModel
    }

    private val showRemoveDialog = MutableStateFlow(false)

    val uiState: StateFlow<InstalledExtensionUiState> = combine(
        extensionRepository.extensions,
        extensionRepository.pendingUpdates,
        showRemoveDialog,
    ) { allExtensions, pendingUpdates, removeDialog ->
        val ext = allExtensions.firstOrNull { it.id == extensionId && it.isInstalled }
        if (ext == null) {
            InstalledExtensionUiState.NotFound
        } else {
            InstalledExtensionUiState.Content(
                extension = ext,
                pendingUpdate = pendingUpdates[extensionId],
                showRemoveDialog = removeDialog,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = InstalledExtensionUiState.Loading,
    )

    fun onToggleEnabled(enabled: Boolean) {
        val ext = (uiState.value as? InstalledExtensionUiState.Content)?.extension ?: return
        viewModelScope.launch {
            managementUseCases.setEnabled(ext, enabled)
        }
    }

    fun onTogglePrivateBrowsing(allowed: Boolean) {
        viewModelScope.launch {
            managementUseCases.setAllowedInPrivateBrowsing(extensionId, allowed)
        }
    }

    fun onShowRemoveDialog() {
        showRemoveDialog.value = true
    }

    fun onDismissRemoveDialog() {
        showRemoveDialog.value = false
    }

    fun onConfirmRemove(onRemoved: () -> Unit) {
        showRemoveDialog.value = false
        viewModelScope.launch {
            val res = managementUseCases.uninstall(extensionId)
            if (res.isSuccess) {
                onRemoved()
            }
        }
    }

    fun onReviewPendingUpdate() {
        managementUseCases.reviewPendingUpdate(extensionId)
    }

    fun onDismissPendingUpdate() {
        managementUseCases.dismissPendingUpdate(extensionId)
    }
}
