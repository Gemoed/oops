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
package com.common.lore.feature.extensions.impl.permissions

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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ExtensionPermissionsUiState {
    data object Loading : ExtensionPermissionsUiState
    data object NotFound : ExtensionPermissionsUiState
    data class Content(
        val extension: Extension,
        val pendingUpdate: PendingExtensionUpdate? = null,
    ) : ExtensionPermissionsUiState
}

@HiltViewModel(assistedFactory = ExtensionPermissionsViewModel.Factory::class)
internal class ExtensionPermissionsViewModel @AssistedInject constructor(
    @Assisted private val extensionId: String,
    extensionRepository: ExtensionRepository,
    private val managementUseCases: ExtensionManagementUseCases,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(extensionId: String): ExtensionPermissionsViewModel
    }

    val uiState: StateFlow<ExtensionPermissionsUiState> = combine(
        extensionRepository.extensions,
        extensionRepository.pendingUpdates,
    ) { allExtensions, pendingUpdates ->
        val ext = allExtensions.firstOrNull { it.id == extensionId && it.isInstalled }
        if (ext == null) {
            ExtensionPermissionsUiState.NotFound
        } else {
            ExtensionPermissionsUiState.Content(
                extension = ext,
                pendingUpdate = pendingUpdates[extensionId],
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ExtensionPermissionsUiState.Loading,
    )

    fun onToggleOptionalPermission(
        permissionName: String,
        granted: Boolean,
        onError: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = managementUseCases.setOptionalPermissions(
                extensionId = extensionId,
                granted = granted,
                permissions = listOf(permissionName),
            )
            if (result.isFailure) onError()
        }
    }

    fun onToggleOptionalOrigin(
        originPattern: String,
        granted: Boolean,
        onError: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = managementUseCases.setOptionalPermissions(
                extensionId = extensionId,
                granted = granted,
                origins = listOf(originPattern),
            )
            if (result.isFailure) onError()
        }
    }

    fun onToggleOptionalDataCollection(
        dataKey: String,
        granted: Boolean,
        onError: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = managementUseCases.setOptionalPermissions(
                extensionId = extensionId,
                granted = granted,
                dataCollectionPermissions = listOf(dataKey),
            )
            if (result.isFailure) onError()
        }
    }

    fun onReviewPendingUpdate() {
        managementUseCases.reviewPendingUpdate(extensionId)
    }

    fun onDismissPendingUpdate() {
        managementUseCases.dismissPendingUpdate(extensionId)
    }
}
