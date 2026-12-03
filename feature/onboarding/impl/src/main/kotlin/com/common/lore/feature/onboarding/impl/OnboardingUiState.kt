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

import com.common.lore.core.model.data.BangCategory

/**
 * Ordered 5-step onboarding progression within the single unified onboarding host.
 */
enum class OnboardingStep(val index: Int) {
    WELCOME(0),
    HIGHLIGHTS(1),
    BANGS_SHOWCASE(2),
    BLOCK_ADS(3),
    SET_DEFAULT(4),
    ;

    companion object {
        fun fromIndex(index: Int): OnboardingStep = entries.getOrElse(index.coerceIn(0, entries.lastIndex)) {
            WELCOME
        }
    }
}

/**
 * Interactive `!bang` demonstration item rendered inside the Step 3 phone emulator.
 */
data class DemoBangSample(
    val trigger: String,
    val siteName: String,
    val sampleQuery: String,
    val category: BangCategory,
    val resultTitle: String,
    val resultHost: String,
    val resultSnippet: String,
)

/**
 * Immutable UI state for the unified 5-screen onboarding flow.
 */
data class OnboardingUiState(
    val currentStep: OnboardingStep = OnboardingStep.WELCOME,
    val selectedDemoBang: DemoBangSample? = null,
    val blockAdsEnabled: Boolean = true,
    val isDefaultBrowser: Boolean = false,
    val isCompleting: Boolean = false,
) {
    val isPrimaryCtaEnabled: Boolean
        get() = !isCompleting && (currentStep != OnboardingStep.BANGS_SHOWCASE || selectedDemoBang != null)
}

internal object OnboardingDemoCatalog {
    val samples: List<DemoBangSample> = listOf(
        DemoBangSample(
            trigger = "w",
            siteName = "Wikipedia",
            sampleQuery = "quantum physics",
            category = BangCategory.SEARCH,
            resultTitle = "Quantum mechanics",
            resultHost = "en.wikipedia.org/wiki/Quantum_mechanics",
            resultSnippet = "Quantum mechanics is the fundamental physical theory that describes nature at atomic and subatomic scales.",
        ),
        DemoBangSample(
            trigger = "yt",
            siteName = "YouTube",
            sampleQuery = "ambient focus",
            category = BangCategory.SEARCH,
            resultTitle = "Ambient Focus Mix — Deep Work",
            resultHost = "youtube.com/results?search_query=ambient+focus",
            resultSnippet = "Opened YouTube search results directly without loading an intermediate search page.",
        ),
        DemoBangSample(
            trigger = "gh",
            siteName = "GitHub",
            sampleQuery = "kotlin coroutines",
            category = BangCategory.SEARCH,
            resultTitle = "Kotlin / kotlinx.coroutines",
            resultHost = "github.com/Kotlin/kotlinx.coroutines",
            resultSnippet = "Library support for Kotlin coroutines with structured concurrency and Flow primitives.",
        ),
        DemoBangSample(
            trigger = "claude",
            siteName = "Claude",
            sampleQuery = "explain async flows",
            category = BangCategory.AI,
            resultTitle = "Claude • Direct Prompt",
            resultHost = "claude.ai/new?q=explain+async+flows",
            resultSnippet = "Sent directly to Claude with zero intermediate search tracking or extra round-trips.",
        ),
    )
}
