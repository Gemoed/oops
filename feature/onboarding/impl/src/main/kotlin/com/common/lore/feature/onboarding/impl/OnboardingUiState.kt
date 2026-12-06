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

import com.common.lore.core.model.data.ActiveBangSelection
import com.common.lore.core.model.data.BangCategory
import com.common.lore.core.model.data.BangShortcut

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
    val templateUrl: String,
    val sampleQuery: String,
    val category: BangCategory,
) {
    fun toBangShortcut(id: Int = 0): BangShortcut = BangShortcut(
        id = id,
        trigger = trigger,
        siteName = siteName,
        templateUrl = templateUrl,
        category = category,
    )

    fun toActiveSelection(): ActiveBangSelection = ActiveBangSelection(
        trigger = trigger,
        siteName = siteName,
        templateUrl = templateUrl,
        category = category,
    )
}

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
            templateUrl = "https://en.wikipedia.org/w/index.php?search={searchTerms}",
            sampleQuery = "Florida Man",
            category = BangCategory.SEARCH,
        ),
        DemoBangSample(
            trigger = "yt",
            siteName = "YouTube",
            templateUrl = "https://www.youtube.com/results?search_query={searchTerms}",
            sampleQuery = "how to look busy in a 3 hour meeting",
            category = BangCategory.SEARCH,
        ),
        DemoBangSample(
            trigger = "ddg",
            siteName = "DuckDuckGo",
            templateUrl = "https://duckduckgo.com/?q={searchTerms}",
            sampleQuery = "is my smart fridge selling my data",
            category = BangCategory.SEARCH,
        ),
        DemoBangSample(
            trigger = "chatgpt",
            siteName = "ChatGPT",
            templateUrl = "https://chatgpt.com/?q={searchTerms}",
            sampleQuery = "polite email saying this meeting was pointless",
            category = BangCategory.AI,
        ),
    )
}
