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
package com.common.lore.feature.settings.impl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.browser.BrowserTranslationsPort
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.model.browser.LanguageModelInfo
import com.common.lore.core.model.browser.LanguagePolicy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UI state backing the on-device translation settings hierarchy.
 */
data class TranslationSettingsUiState(
    val isLoading: Boolean = true,
    val isSupported: Boolean = true,
    val offerPopupEnabled: Boolean = true,
    val languageModels: List<LanguageModelInfo> = emptyList(),
    val neverTranslateSites: List<String> = emptyList(),
    val busyLanguageCodes: Set<String> = emptySet(),
    val languagePolicies: Map<String, LanguagePolicy> = emptyMap(),
)

/**
 * Coordinates user preferences and GeckoView translation model/exception state.
 */
@HiltViewModel
class TranslationSettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val translationsPort: BrowserTranslationsPort,
) : ViewModel() {

    private data class EngineTranslationSnapshot(
        val isLoading: Boolean = true,
        val isSupported: Boolean = true,
        val languageModels: List<LanguageModelInfo> = emptyList(),
        val neverTranslateSites: List<String> = emptyList(),
        val busyLanguageCodes: Set<String> = emptySet(),
        val languagePolicies: Map<String, LanguagePolicy> = emptyMap(),
    )

    private val engineState = MutableStateFlow(EngineTranslationSnapshot())

    val uiState: StateFlow<TranslationSettingsUiState> = combine(
        userDataRepository.userData,
        engineState,
    ) { userData, snapshot ->
        TranslationSettingsUiState(
            isLoading = snapshot.isLoading,
            isSupported = snapshot.isSupported,
            offerPopupEnabled = userData.translationOfferPopupEnabled,
            languageModels = snapshot.languageModels,
            neverTranslateSites = snapshot.neverTranslateSites,
            busyLanguageCodes = snapshot.busyLanguageCodes,
            languagePolicies = snapshot.languagePolicies,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TranslationSettingsUiState(),
    )

    init {
        refreshEngineState()
    }

    fun refreshEngineState() {
        viewModelScope.launch {
            val supported = translationsPort.isSupported()
            val models = if (supported) translationsPort.getLanguageModelStates() else emptyList()
            val sites = if (supported) translationsPort.getNeverTranslateSites() else emptyList()
            val policies = if (supported) translationsPort.getLanguagePolicies() else emptyMap()
            engineState.update { current ->
                current.copy(
                    isLoading = false,
                    isSupported = supported,
                    languageModels = models,
                    neverTranslateSites = sites,
                    languagePolicies = policies,
                )
            }
        }
    }

    fun onToggleOfferPopup(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setTranslationOfferPopupEnabled(enabled)
        }
    }

    fun onManageLanguageModel(languageCode: String, download: Boolean) {
        if (languageCode.isBlank()) return
        viewModelScope.launch {
            engineState.update { it.copy(busyLanguageCodes = it.busyLanguageCodes + languageCode) }
            translationsPort.manageLanguageModel(languageCode = languageCode, download = download)
            val refreshedModels = translationsPort.getLanguageModelStates()
            engineState.update {
                it.copy(
                    languageModels = refreshedModels,
                    busyLanguageCodes = it.busyLanguageCodes - languageCode,
                )
            }
        }
    }

    fun onRemoveNeverTranslateSite(origin: String) {
        if (origin.isBlank()) return
        viewModelScope.launch {
            translationsPort.setNeverTranslateSite(origin = origin, neverTranslate = false)
            val refreshedSites = translationsPort.getNeverTranslateSites()
            engineState.update { it.copy(neverTranslateSites = refreshedSites) }
        }
    }
}
