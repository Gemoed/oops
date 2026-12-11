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
package com.common.lore.core.browser.internal.finder

import com.common.lore.core.model.browser.FindInPageState

/**
 * Pure state-transition helper mapping GeckoView `FinderResult` counts into [FindInPageState].
 */
internal object FindInPageMapper {

    fun openBar(current: FindInPageState): FindInPageState = if (current.isActive) current else FindInPageState(isActive = true)

    fun startSearch(query: String): FindInPageState = FindInPageState(
        isActive = true,
        query = query,
        currentMatch = 0,
        totalMatches = 0,
    )

    fun applyResult(
        current: FindInPageState,
        query: String,
        currentOrdinal: Int,
        totalMatches: Int,
    ): FindInPageState {
        if (!current.isActive) return current
        val safeTotal = totalMatches.coerceAtLeast(0)
        // Match Firefox `GeckoEngineSession`: convert 1-based Gecko `FinderResult.current` to 0-based ordinal.
        val zeroBased = if (currentOrdinal > 0) currentOrdinal - 1 else currentOrdinal
        val safeCurrent = if (safeTotal == 0) 0 else zeroBased.coerceIn(0, safeTotal - 1)
        return current.copy(
            query = query,
            currentMatch = safeCurrent,
            totalMatches = safeTotal,
        )
    }

    fun cleared(): FindInPageState = FindInPageState()
}
