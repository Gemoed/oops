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
package com.common.lore.feature.settings.impl.websites

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.data.browser.BrowserTranslationsPort
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.model.browser.LanguageModelInfo
import com.common.lore.core.model.browser.LanguagePolicy
import com.common.lore.core.model.data.UserData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UI state backing the on-device translation settings hierarchy.
 */
@Immutable
internal data class TranslationSettingsUiState(
    val isEngineLoading: Boolean = true,
    val isSupported: Boolean = true,
    val offerPopupEnabled: Boolean = true,
    val languageModels: List<LanguageModelInfo> = emptyList(),
    val neverTranslateSites: List<String> = emptyList(),
    val busyLanguageCodes: Set<String> = emptySet(),
    val languagePolicies: Map<String, LanguagePolicy> = emptyMap(),
)

internal sealed interface TranslationSettingsEvent {
    data class ShowError(val message: String?) : TranslationSettingsEvent
}

/**
 * Coordinates user preferences and GeckoView translation model/exception state.
 */
@HiltViewModel
internal class TranslationSettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val translationsPort: BrowserTranslationsPort,
) : ViewModel() {

    private data class EngineTranslationSnapshot(
        val isEngineLoading: Boolean = true,
        val isSupported: Boolean = true,
        val languageModels: List<LanguageModelInfo> = emptyList(),
        val neverTranslateSites: List<String> = emptyList(),
        val busyLanguageCodes: Set<String> = emptySet(),
        val languagePolicies: Map<String, LanguagePolicy> = emptyMap(),
    )

    private val engineState = MutableStateFlow(EngineTranslationSnapshot())
    private val _events = MutableSharedFlow<TranslationSettingsEvent>(extraBufferCapacity = 8)
    val events: Flow<TranslationSettingsEvent> = _events.asSharedFlow()

    private val initialOfferPopup: Boolean =
        (userDataRepository.cachedUserData ?: UserData()).translationOfferPopupEnabled

    val uiState: StateFlow<TranslationSettingsUiState> = combine(
        userDataRepository.userData
            .map { it.translationOfferPopupEnabled }
            .distinctUntilChanged(),
        engineState,
    ) { offerPopupEnabled, snapshot ->
        TranslationSettingsUiState(
            isEngineLoading = snapshot.isEngineLoading,
            isSupported = snapshot.isSupported,
            offerPopupEnabled = offerPopupEnabled,
            languageModels = snapshot.languageModels,
            neverTranslateSites = snapshot.neverTranslateSites,
            busyLanguageCodes = snapshot.busyLanguageCodes,
            languagePolicies = snapshot.languagePolicies,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TranslationSettingsUiState(
            offerPopupEnabled = initialOfferPopup,
        ),
    )

    init {
        refreshEngineState()
    }

    fun refreshEngineState() {
        viewModelScope.launch {
            val supported = translationsPort.isSupported()
            if (!supported) {
                engineState.update { current ->
                    current.copy(
                        isEngineLoading = false,
                        isSupported = false,
                        languageModels = emptyList(),
                        neverTranslateSites = emptyList(),
                        languagePolicies = emptyMap(),
                    )
                }
                return@launch
            }
            coroutineScope {
                val modelsDeferred = async { translationsPort.getLanguageModelStates() }
                val sitesDeferred = async { translationsPort.getNeverTranslateSites() }
                val policiesDeferred = async { translationsPort.getLanguagePolicies() }
                engineState.update { current ->
                    current.copy(
                        isEngineLoading = false,
                        isSupported = true,
                        languageModels = modelsDeferred.await(),
                        neverTranslateSites = sitesDeferred.await(),
                        languagePolicies = policiesDeferred.await(),
                    )
                }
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
            val result = translationsPort.manageLanguageModel(languageCode = languageCode, download = download)
            val refreshedModels = translationsPort.getLanguageModelStates()
            engineState.update {
                it.copy(
                    languageModels = refreshedModels,
                    busyLanguageCodes = it.busyLanguageCodes - languageCode,
                )
            }
            result.exceptionOrNull()?.let { error ->
                _events.tryEmit(TranslationSettingsEvent.ShowError(error.localizedMessage))
            }
        }
    }

    fun onRemoveNeverTranslateSite(origin: String) {
        if (origin.isBlank()) return
        viewModelScope.launch {
            val result = translationsPort.setNeverTranslateSite(origin = origin, neverTranslate = false)
            val refreshedSites = translationsPort.getNeverTranslateSites()
            engineState.update { it.copy(neverTranslateSites = refreshedSites) }
            result.exceptionOrNull()?.let { error ->
                _events.tryEmit(TranslationSettingsEvent.ShowError(error.localizedMessage))
            }
        }
    }
}
