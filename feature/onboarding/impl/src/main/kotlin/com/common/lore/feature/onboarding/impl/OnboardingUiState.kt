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
data class OnboardingUiState(
    val currentStep: OnboardingStep = OnboardingStep.WELCOME,
    val blockAdsEnabled: Boolean = true,
    val isDefaultBrowser: Boolean = false,
    val isCompleting: Boolean = false,
) {
    val isPrimaryCtaEnabled: Boolean
        get() = !isCompleting
}
