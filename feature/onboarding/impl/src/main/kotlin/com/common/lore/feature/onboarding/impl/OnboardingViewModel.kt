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
package com.common.lore.feature.onboarding.impl

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.browser.EphemeralBrowserSessionHost
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.data.platform.DefaultBrowserStatusChecker
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.domain.BangQueryResolver
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.data.CookieBannerMode
import com.common.lore.core.model.data.TrackingProtectionLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Single state-machine ViewModel governing the 5-step onboarding walkthrough, interactive
 * `!bangs` / ad-block demos, OS default-browser prompting, and one-time completion persistence.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val defaultBrowserChecker: DefaultBrowserStatusChecker,
    private val ephemeralBrowserHost: EphemeralBrowserSessionHost,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    val demoBrowserSurfaceHost: BrowserSurfaceHost
        get() = ephemeralBrowserHost.surfaceHost

    val demoBrowserNavigationState: StateFlow<ActiveTabNavigationState>
        get() = ephemeralBrowserHost.navigationState

    val demoBrowserProgressState: StateFlow<ActiveTabProgressState>
        get() = ephemeralBrowserHost.progressState

    init {
        refreshDefaultBrowserStatus(completeIfDefault = false)
    }

    fun onStepSelected(step: OnboardingStep) {
        _uiState.update { state ->
            if (state.currentStep == step) state else state.copy(currentStep = step)
        }
    }

    fun onAdvanceStep() {
        _uiState.update { state ->
            if (!state.isPrimaryCtaEnabled) return@update state
            val nextIndex = (state.currentStep.index + 1).coerceAtMost(OnboardingStep.SET_DEFAULT.index)
            state.copy(currentStep = OnboardingStep.fromIndex(nextIndex))
        }
    }

    fun onNavigateBackStep(): Boolean {
        val current = _uiState.value.currentStep
        if (current.index <= 0) return false
        _uiState.update { state ->
            state.copy(currentStep = OnboardingStep.fromIndex(state.currentStep.index - 1))
        }
        return true
    }

    fun onSelectDemoBang(sample: DemoBangSample?) {
        _uiState.update { it.copy(selectedDemoBang = sample) }
        if (sample != null) {
            val targetUrl = BangQueryResolver.buildTargetUrl(
                shortcut = sample.toBangShortcut(),
                remainingQuery = sample.sampleQuery,
            )
            ephemeralBrowserHost.loadUrl(targetUrl)
        } else {
            ephemeralBrowserHost.close()
        }
    }

    fun onReloadDemoPage() {
        ephemeralBrowserHost.reload()
    }

    fun onToggleBlockAds(enabled: Boolean) {
        _uiState.update { it.copy(blockAdsEnabled = enabled) }
        viewModelScope.launch {
            val protectionLevel = if (enabled) {
                TrackingProtectionLevel.STRICT
            } else {
                TrackingProtectionLevel.OFF
            }
            val cookieBannerMode = if (enabled) {
                CookieBannerMode.REJECT_ALL
            } else {
                CookieBannerMode.DISABLED
            }
            userDataRepository.setTrackingProtectionLevel(protectionLevel)
            userDataRepository.setCookieBannerModes(
                normalMode = cookieBannerMode,
                privateMode = cookieBannerMode,
            )
        }
    }

    fun onSetDefaultClicked(launchSystemPrompt: (Intent) -> Unit) {
        if (_uiState.value.isCompleting) return
        viewModelScope.launch {
            val alreadyDefault = withContext(ioDispatcher) {
                defaultBrowserChecker.isDefaultBrowser()
            }
            _uiState.update { it.copy(isDefaultBrowser = alreadyDefault) }
            if (alreadyDefault) {
                completeOnboardingInternal()
            } else {
                launchSystemPrompt(defaultBrowserChecker.createRequestDefaultBrowserIntent())
            }
        }
    }

    fun onDefaultBrowserPromptReturned() {
        refreshDefaultBrowserStatus(completeIfDefault = true)
    }

    fun onSkipOnboarding() {
        if (_uiState.value.isCompleting) return
        viewModelScope.launch {
            completeOnboardingInternal()
        }
    }

    private fun refreshDefaultBrowserStatus(completeIfDefault: Boolean) {
        viewModelScope.launch {
            val isDefault = withContext(ioDispatcher) {
                defaultBrowserChecker.isDefaultBrowser()
            }
            _uiState.update { it.copy(isDefaultBrowser = isDefault) }
            if (completeIfDefault && isDefault && !_uiState.value.isCompleting) {
                completeOnboardingInternal()
            }
        }
    }

    private suspend fun completeOnboardingInternal() {
        _uiState.update { it.copy(isCompleting = true) }
        ephemeralBrowserHost.close()
        userDataRepository.setHasCompletedOnboarding(true)
    }

    override fun onCleared() {
        ephemeralBrowserHost.close()
        super.onCleared()
    }
}
