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
package com.common.oops.feature.settings.impl.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.domain.CustomSearchValidationResult
import com.common.oops.core.domain.SearchEngineValidator
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.data.CustomSearchEngine
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.UserData
import com.common.oops.core.model.telemetry.SettingsPane
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal enum class CustomSearchUrlError {
    BLANK_OR_MALFORMED,
    INVALID_SCHEME,
    MISSING_PLACEHOLDER,
}

@Immutable
internal data class SearchSettingsSlice(
    val searchEngineId: SearchEngineId = SearchEngineId.GOOGLE,
    val customSearchEngines: List<CustomSearchEngine> = emptyList(),
    val selectedCustomSearchEngineId: String? = null,
    val showSearchSuggestions: Boolean = true,
    val showRecentSearches: Boolean = true,
    val bangsEnabled: Boolean = true,
    val searchBrowsingHistory: Boolean = false,
    val showClipboardSuggestions: Boolean = true,
    val autocompleteUrls: Boolean = true,
    val autoOpenKeyboardOnLaunch: Boolean = false,
) {
    val activeCustomSearchEngine: CustomSearchEngine?
        get() = selectedCustomSearchEngineId
            ?.let { id -> customSearchEngines.firstOrNull { it.id == id } }
            ?: if (searchEngineId == SearchEngineId.CUSTOM) customSearchEngines.firstOrNull() else null

    val customSearchEngineName: String
        get() = activeCustomSearchEngine?.name.orEmpty()

    val customSearchEngineUrl: String
        get() = activeCustomSearchEngine?.urlTemplate.orEmpty()
}

@Immutable
internal data class SearchSettingsUiState(
    val slice: SearchSettingsSlice = SearchSettingsSlice(),
    val isAddSearchEngineDialogOpen: Boolean = false,
    val addSearchEngineNameError: Boolean = false,
    val addSearchEngineUrlError: CustomSearchUrlError? = null,
    val editingCustomEngineId: String? = null,
) {
    val isEditingCustomEngine: Boolean
        get() = editingCustomEngineId != null
}

@HiltViewModel
internal class SearchSettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) : ViewModel() {

    fun onPaneOpened(pane: SettingsPane) {
        telemetryRecorder.recordSettingsPaneOpened(pane)
    }

    private data class DialogState(
        val isOpen: Boolean = false,
        val editingCustomEngineId: String? = null,
        val nameError: Boolean = false,
        val urlError: CustomSearchUrlError? = null,
    )

    private val dialogState = MutableStateFlow(DialogState())

    private val initialSlice = (userDataRepository.cachedUserData ?: UserData()).toSlice()

    val uiState: StateFlow<SearchSettingsUiState> = combine(
        userDataRepository.userData.map { it.toSlice() }.distinctUntilChanged(),
        dialogState,
    ) { slice, dialog ->
        SearchSettingsUiState(
            slice = slice,
            isAddSearchEngineDialogOpen = dialog.isOpen,
            addSearchEngineNameError = dialog.nameError,
            addSearchEngineUrlError = dialog.urlError,
            editingCustomEngineId = dialog.editingCustomEngineId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchSettingsUiState(slice = initialSlice),
    )

    fun onSelectSearchEngine(
        searchEngineId: SearchEngineId,
        selectedCustomEngineId: String? = null,
    ) {
        viewModelScope.launch {
            userDataRepository.selectSearchEngine(searchEngineId, selectedCustomEngineId)
        }
    }

    fun onToggleShowSearchSuggestions(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setShowSearchSuggestions(enabled)
        }
    }

    fun onToggleShowRecentSearches(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setShowRecentSearches(enabled)
        }
    }

    fun onToggleBangsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setBangsEnabled(enabled)
        }
    }

    fun onToggleSearchBrowsingHistory(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setSearchBrowsingHistory(enabled)
        }
    }

    fun onToggleShowClipboardSuggestions(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setShowClipboardSuggestions(enabled)
        }
    }

    fun onToggleAutocompleteUrls(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setAutocompleteUrls(enabled)
        }
    }

    fun onToggleAutoOpenKeyboardOnLaunch(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setAutoOpenKeyboardOnLaunch(enabled)
        }
    }

    fun onOpenAddSearchEngineDialog() {
        dialogState.value = DialogState(isOpen = true)
    }

    fun onOpenEditCustomEngineDialog(id: String) {
        dialogState.value = DialogState(
            isOpen = true,
            editingCustomEngineId = id,
        )
    }

    fun onDismissAddSearchEngineDialog() {
        dialogState.value = DialogState(isOpen = false)
    }

    fun onClearAddSearchEngineErrors() {
        dialogState.update { current ->
            if (!current.nameError && current.urlError == null) {
                current
            } else {
                current.copy(nameError = false, urlError = null)
            }
        }
    }

    fun onAddCustomSearchEngine(name: String, url: String) {
        onSaveCustomSearchEngine(name, url)
    }

    fun onSaveCustomSearchEngine(name: String, url: String) {
        val trimmedName = name.trim()
        val isNameBlank = trimmedName.isEmpty()
        val urlValidation = SearchEngineValidator.validateCustomTemplate(url)
        val urlError = mapValidationError(urlValidation)

        if (isNameBlank || urlError != null) {
            dialogState.update {
                it.copy(
                    nameError = isNameBlank,
                    urlError = urlError,
                )
            }
            return
        }

        val normalizedTemplate = (urlValidation as CustomSearchValidationResult.Valid).normalizedTemplate
        val editingId = dialogState.value.editingCustomEngineId
        dialogState.value = DialogState(isOpen = false)
        viewModelScope.launch {
            if (editingId == null) {
                userDataRepository.addCustomSearchEngine(
                    name = trimmedName,
                    urlTemplate = normalizedTemplate,
                )
            } else {
                userDataRepository.updateCustomSearchEngine(
                    id = editingId,
                    name = trimmedName,
                    urlTemplate = normalizedTemplate,
                )
            }
        }
    }

    fun onDeleteCustomSearchEngine(id: String) {
        viewModelScope.launch {
            userDataRepository.deleteCustomSearchEngine(id)
        }
    }

    private fun UserData.toSlice(): SearchSettingsSlice = SearchSettingsSlice(
        searchEngineId = searchEngineId,
        customSearchEngines = customSearchEngines,
        selectedCustomSearchEngineId = selectedCustomSearchEngineId,
        showSearchSuggestions = showSearchSuggestions,
        showRecentSearches = showRecentSearches,
        bangsEnabled = bangsEnabled,
        searchBrowsingHistory = searchBrowsingHistory,
        showClipboardSuggestions = showClipboardSuggestions,
        autocompleteUrls = autocompleteUrls,
        autoOpenKeyboardOnLaunch = autoOpenKeyboardOnLaunch,
    )

    private fun mapValidationError(result: CustomSearchValidationResult): CustomSearchUrlError? = when (result) {
        is CustomSearchValidationResult.Valid -> null
        CustomSearchValidationResult.BlankOrMalformed -> CustomSearchUrlError.BLANK_OR_MALFORMED
        CustomSearchValidationResult.InvalidScheme -> CustomSearchUrlError.INVALID_SCHEME
        CustomSearchValidationResult.MissingPlaceholder -> CustomSearchUrlError.MISSING_PLACEHOLDER
    }
}
