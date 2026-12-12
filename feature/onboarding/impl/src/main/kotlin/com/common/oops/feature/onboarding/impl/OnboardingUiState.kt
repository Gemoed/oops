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

/**
 * Ordered 4-step onboarding progression within the single unified onboarding host.
 */
enum class OnboardingStep(val index: Int) {
    WELCOME(0),
    HIGHLIGHTS(1),
    BLOCK_ADS(2),
    SET_DEFAULT(3),
    ;

    companion object {
        fun fromIndex(index: Int): OnboardingStep = entries.getOrElse(index.coerceIn(0, entries.lastIndex)) {
            WELCOME
        }
    }
}

/**
 * Immutable UI state for the unified 4-screen onboarding flow.
 */
sealed interface OnboardingUiState {
    data object Loading : OnboardingUiState

    data class Ready(
        val currentStep: OnboardingStep = OnboardingStep.WELCOME,
        val blockAdsEnabled: Boolean = true,
        val isDefaultBrowser: Boolean = false,
        val defaultBrowserPromptAttempts: Int = 0,
        val isCompleting: Boolean = false,
    ) : OnboardingUiState {
        val isPrimaryCtaEnabled: Boolean
            get() = !isCompleting

        val isBackNavigationEnabled: Boolean
            get() = currentStep.index > 0 && !isCompleting

        val canUseRoleManagerPrompt: Boolean
            get() = defaultBrowserPromptAttempts < MAX_ROLE_PROMPT_ATTEMPTS
    }

    companion object {
        const val MAX_ROLE_PROMPT_ATTEMPTS = 2
    }
}

/**
 * One-shot UI effects emitted by [OnboardingViewModel] for [OnboardingRoute].
 */
sealed interface OnboardingEffect {
    data class LaunchDefaultBrowserPrompt(val useRolePrompt: Boolean) : OnboardingEffect
}
