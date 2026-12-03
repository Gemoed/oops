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
package com.common.lore.feature.settings.impl.developer

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.domain.extensions.InstallExtensionUseCase
import com.common.lore.core.model.data.UserData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
internal data class DeveloperOptionsSlice(
    val developerOptionsEnabled: Boolean = false,
    val customAmoUser: String = "",
    val customAmoCollection: String = "",
)

internal sealed interface DeveloperOptionsEvent {
    data class ShowExtensionInstallResult(
        val success: Boolean,
        val errorMessage: String? = null,
    ) : DeveloperOptionsEvent
}

@HiltViewModel
internal class DeveloperOptionsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val installExtensionUseCase: InstallExtensionUseCase? = null,
    private val extensionRepository: ExtensionRepository? = null,
) : ViewModel() {

    private val _events = MutableSharedFlow<DeveloperOptionsEvent>(extraBufferCapacity = 8)
    val events: Flow<DeveloperOptionsEvent> = _events.asSharedFlow()

    val uiState: StateFlow<DeveloperOptionsSlice> = userDataRepository.userData
        .map { it.toSlice() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = (userDataRepository.cachedUserData ?: UserData()).toSlice(),
        )

    fun onToggleDeveloperOptions(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setDeveloperOptionsEnabled(enabled)
            extensionRepository?.invalidateCatalogCache()
        }
    }

    fun onSaveCustomAmoCollection(user: String, collection: String) {
        viewModelScope.launch {
            userDataRepository.setCustomAmoCollection(user, collection)
            extensionRepository?.invalidateCatalogCache()
        }
    }

    fun onInstallExtensionFromUri(uriString: String) {
        viewModelScope.launch {
            val result = installExtensionUseCase?.fromContentUri(uriString)
                ?: Result.failure(IllegalStateException("Extension installer unavailable"))
            _events.tryEmit(
                DeveloperOptionsEvent.ShowExtensionInstallResult(
                    success = result.isSuccess,
                    errorMessage = result.exceptionOrNull()?.localizedMessage,
                ),
            )
        }
    }

    private fun UserData.toSlice(): DeveloperOptionsSlice = DeveloperOptionsSlice(
        developerOptionsEnabled = developerOptionsEnabled,
        customAmoUser = customAmoUser,
        customAmoCollection = customAmoCollection,
    )
}
