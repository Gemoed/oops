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
package com.common.oops.feature.onboarding.impl.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.common.oops.feature.onboarding.api.OnboardingNavKey
import com.common.oops.feature.onboarding.impl.OnboardingRoute

/**
 * Registers the onboarding flow entry in Navigation 3's [EntryProviderScope], encapsulating
 * [OnboardingRoute] inside `:feature:onboarding:impl`.
 */
fun EntryProviderScope<NavKey>.onboardingEntry(
    onOnboardingCompleted: () -> Unit = {},
) {
    entry<OnboardingNavKey> {
        OnboardingRoute(
            onOnboardingCompleted = onOnboardingCompleted,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
