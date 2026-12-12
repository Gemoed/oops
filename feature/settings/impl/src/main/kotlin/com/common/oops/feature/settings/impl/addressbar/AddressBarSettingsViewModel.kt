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
package com.common.oops.feature.settings.impl.addressbar

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.model.data.UserData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
internal data class AddressBarSlice(
    val searchBrowsingHistory: Boolean = false,
    val searchBookmarks: Boolean = true,
    val showClipboardSuggestions: Boolean = true,
    val autocompleteUrls: Boolean = true,
    val autoOpenKeyboardOnLaunch: Boolean = false,
)

@HiltViewModel
internal class AddressBarSettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
) : ViewModel() {

    val uiState: StateFlow<AddressBarSlice> = userDataRepository.userData
        .map { it.toSlice() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = (userDataRepository.cachedUserData ?: UserData()).toSlice(),
        )

    fun onToggleSearchBrowsingHistory(enabled: Boolean) {
        viewModelScope.launch { userDataRepository.setSearchBrowsingHistory(enabled) }
    }

    fun onToggleSearchBookmarks(enabled: Boolean) {
        viewModelScope.launch { userDataRepository.setSearchBookmarks(enabled) }
    }

    fun onToggleShowClipboardSuggestions(enabled: Boolean) {
        viewModelScope.launch { userDataRepository.setShowClipboardSuggestions(enabled) }
    }

    fun onToggleAutocompleteUrls(enabled: Boolean) {
        viewModelScope.launch { userDataRepository.setAutocompleteUrls(enabled) }
    }

    fun onToggleAutoOpenKeyboardOnLaunch(enabled: Boolean) {
        viewModelScope.launch { userDataRepository.setAutoOpenKeyboardOnLaunch(enabled) }
    }

    private fun UserData.toSlice(): AddressBarSlice = AddressBarSlice(
        searchBrowsingHistory = searchBrowsingHistory,
        searchBookmarks = searchBookmarks,
        showClipboardSuggestions = showClipboardSuggestions,
        autocompleteUrls = autocompleteUrls,
        autoOpenKeyboardOnLaunch = autoOpenKeyboardOnLaunch,
    )
}
