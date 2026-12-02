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
package com.common.lore.feature.extensions.impl.manager

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.domain.extensions.ExtensionManagementUseCases
import com.common.lore.core.domain.extensions.ExtensionsOverview
import com.common.lore.core.domain.extensions.InstallExtensionUseCase
import com.common.lore.core.domain.extensions.ObserveExtensionsOverviewUseCase
import com.common.lore.core.model.data.Extension
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ExtensionsManagerUiState {
    data object Loading : ExtensionsManagerUiState
    data class Content(
        val overview: ExtensionsOverview,
        val isRefreshingCatalog: Boolean = false,
        val pendingRemovalExtension: Extension? = null,
    ) : ExtensionsManagerUiState
}

@HiltViewModel
internal class ExtensionsManagerViewModel @Inject constructor(
    private val observeOverview: ObserveExtensionsOverviewUseCase,
    private val installExtension: InstallExtensionUseCase,
    private val managementUseCases: ExtensionManagementUseCases,
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(true)
    private val pendingRemoval = MutableStateFlow<Extension?>(null)

    val uiState: StateFlow<ExtensionsManagerUiState> = combine(
        observeOverview(),
        isRefreshing,
        pendingRemoval,
    ) { overview, refreshing, removal ->
        ExtensionsManagerUiState.Content(
            overview = overview,
            isRefreshingCatalog = refreshing,
            pendingRemovalExtension = removal,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ExtensionsManagerUiState.Loading,
    )

    init {
        refreshCatalog(allowCache = true)
    }

    fun refreshCatalog(allowCache: Boolean = true) {
        viewModelScope.launch {
            isRefreshing.value = true
            observeOverview.refreshCatalog(allowCache = allowCache)
            isRefreshing.value = false
        }
    }

    fun onInstallRecommended(extension: Extension) {
        installExtension.fromCatalog(extension)
    }

    fun onRequestRemove(extension: Extension) {
        pendingRemoval.value = extension
    }

    fun onDismissRemoveDialog() {
        pendingRemoval.value = null
    }

    fun onConfirmRemove() {
        val target = pendingRemoval.value ?: return
        pendingRemoval.value = null
        viewModelScope.launch {
            managementUseCases.uninstall(target.id)
        }
    }

    fun onReviewPendingUpdate(extensionId: String) {
        managementUseCases.reviewPendingUpdate(extensionId)
    }

    fun onDismissPendingUpdate(extensionId: String) {
        managementUseCases.dismissPendingUpdate(extensionId)
    }

    fun onRestartExtensionsProcess() {
        managementUseCases.retryExtensionProcessSpawning()
    }
}
