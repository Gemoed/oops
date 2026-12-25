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
package com.common.oops.feature.onboarding.impl

import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.data.platform.DefaultBrowserStatusChecker
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.domain.ApplyOnboardingProtectionPreferenceUseCase
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import com.common.oops.core.model.telemetry.TelemetryMetric
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * State-machine ViewModel governing the 4-step onboarding walkthrough, [SavedStateHandle]-backed
 * step/toggle continuity, deferred ad-block finalization, and Firefox/DuckDuckGo-parity
 * default-browser prompting.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val userDataRepository: UserDataRepository,
    private val applyOnboardingProtectionPreference: ApplyOnboardingProtectionPreferenceUseCase,
    private val defaultBrowserChecker: DefaultBrowserStatusChecker,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) : ViewModel() {

    private val currentStepIndexFlow = savedStateHandle.getStateFlow(
        key = KEY_CURRENT_STEP_INDEX,
        initialValue = OnboardingStep.WELCOME.index,
    )
    private val blockAdsOverrideFlow = savedStateHandle.getStateFlow<Boolean?>(
        key = KEY_BLOCK_ADS_ENABLED,
        initialValue = null,
    )
    private val isDefaultBrowserFlow = MutableStateFlow(false)
    private val isCompletingFlow = MutableStateFlow(false)
    private val completionStarted = AtomicBoolean(false)
    private val awaitingDefaultBrowserPromptResult = AtomicBoolean(false)

    private val _effects = Channel<OnboardingEffect>(capacity = Channel.BUFFERED)
    val effects: Flow<OnboardingEffect> = _effects.receiveAsFlow()

    private val initialUiState: OnboardingUiState = userDataRepository.cachedUserData?.let { cached ->
        buildReadyState(
            stepIndex = currentStepIndexFlow.value,
            blockAdsOverride = blockAdsOverrideFlow.value,
            userData = cached,
            isDefaultBrowser = isDefaultBrowserFlow.value,
            isCompleting = isCompletingFlow.value,
        )
    } ?: OnboardingUiState.Loading

    val uiState: StateFlow<OnboardingUiState> = combine(
        currentStepIndexFlow,
        blockAdsOverrideFlow,
        userDataRepository.userData,
        isDefaultBrowserFlow,
        isCompletingFlow,
    ) { stepIndex, blockAdsOverride, userData, isDefaultBrowser, isCompleting ->
        buildReadyState(
            stepIndex = stepIndex,
            blockAdsOverride = blockAdsOverride,
            userData = userData,
            isDefaultBrowser = isDefaultBrowser,
            isCompleting = isCompleting,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = initialUiState,
    )

    fun onStepSelected(step: OnboardingStep) {
        if (currentStepIndexFlow.value != step.index) {
            savedStateHandle[KEY_CURRENT_STEP_INDEX] = step.index
        }
    }

    fun onAdvanceStep() {
        if (isCompletingFlow.value) return
        val nextIndex = (currentStepIndexFlow.value + 1)
            .coerceAtMost(OnboardingStep.SET_DEFAULT.index)
        savedStateHandle[KEY_CURRENT_STEP_INDEX] = nextIndex
    }

    fun onNavigateBackStep(): Boolean {
        val currentIndex = currentStepIndexFlow.value
        if (isCompletingFlow.value || currentIndex <= 0) return false
        savedStateHandle[KEY_CURRENT_STEP_INDEX] = OnboardingStep.fromIndex(currentIndex - 1).index
        return true
    }

    fun onToggleBlockAds(enabled: Boolean) {
        savedStateHandle[KEY_BLOCK_ADS_ENABLED] = enabled
    }

    fun onSetDefaultClicked() {
        if (isCompletingFlow.value) return
        viewModelScope.launch {
            val (alreadyDefault, canRequestRole) = withContext(ioDispatcher) {
                defaultBrowserChecker.isDefaultBrowser() to defaultBrowserChecker.canRequestDefaultBrowserRole()
            }
            isDefaultBrowserFlow.value = alreadyDefault
            if (alreadyDefault) {
                completeOnboardingInternal()
                return@launch
            }
            val currentUserData = userDataRepository.cachedUserData ?: userDataRepository.userData.first()
            val useRolePrompt =
                currentUserData.defaultBrowserPromptAttempts < OnboardingUiState.MAX_ROLE_PROMPT_ATTEMPTS &&
                    canRequestRole
            if (useRolePrompt) {
                userDataRepository.incrementDefaultBrowserPromptAttempts()
            }
            awaitingDefaultBrowserPromptResult.set(true)
            _effects.send(OnboardingEffect.LaunchDefaultBrowserPrompt(useRolePrompt = useRolePrompt))
        }
    }

    suspend fun createDefaultBrowserPromptIntent(useRolePrompt: Boolean): Intent = withContext(ioDispatcher) {
        defaultBrowserChecker.createRequestDefaultBrowserIntent(allowRolePrompt = useRolePrompt)
    }

    fun onDefaultBrowserPromptReturned() {
        awaitingDefaultBrowserPromptResult.set(false)
        refreshDefaultBrowserStatus(completeIfDefault = true)
    }

    fun onDefaultBrowserPromptLaunchFailed() {
        awaitingDefaultBrowserPromptResult.set(false)
    }

    fun onRefreshDefaultBrowserStatus() {
        val completeIfDefault = awaitingDefaultBrowserPromptResult.getAndSet(false)
        refreshDefaultBrowserStatus(completeIfDefault = completeIfDefault)
    }

    fun onSkipOnboarding() {
        if (isCompletingFlow.value) return
        viewModelScope.launch {
            completeOnboardingInternal()
        }
    }

    private fun refreshDefaultBrowserStatus(completeIfDefault: Boolean) {
        viewModelScope.launch {
            val isDefault = withContext(ioDispatcher) {
                defaultBrowserChecker.isDefaultBrowser()
            }
            isDefaultBrowserFlow.value = isDefault
            if (completeIfDefault && isDefault && !isCompletingFlow.value) {
                completeOnboardingInternal()
            }
        }
    }

    private suspend fun completeOnboardingInternal() {
        if (!completionStarted.compareAndSet(false, true)) return
        isCompletingFlow.value = true
        val currentUserData = userDataRepository.cachedUserData ?: userDataRepository.userData.first()
        val blockAdsEnabled = blockAdsOverrideFlow.value
            ?: (currentUserData.trackingProtectionLevel != TrackingProtectionLevel.OFF)
        applyOnboardingProtectionPreference(blockAdsEnabled)
        userDataRepository.setHasCompletedOnboarding(true)
        telemetryRecorder.recordUsage(TelemetryMetric.OnboardingCompleted)
    }

    private fun buildReadyState(
        stepIndex: Int,
        blockAdsOverride: Boolean?,
        userData: UserData,
        isDefaultBrowser: Boolean,
        isCompleting: Boolean,
    ): OnboardingUiState.Ready = OnboardingUiState.Ready(
        currentStep = OnboardingStep.fromIndex(stepIndex),
        blockAdsEnabled = blockAdsOverride
            ?: (userData.trackingProtectionLevel != TrackingProtectionLevel.OFF),
        isDefaultBrowser = isDefaultBrowser,
        defaultBrowserPromptAttempts = userData.defaultBrowserPromptAttempts,
        isCompleting = isCompleting,
    )

    companion object {
        const val KEY_CURRENT_STEP_INDEX = "onboarding_current_step_index"
        const val KEY_BLOCK_ADS_ENABLED = "onboarding_block_ads_enabled"
    }
}
