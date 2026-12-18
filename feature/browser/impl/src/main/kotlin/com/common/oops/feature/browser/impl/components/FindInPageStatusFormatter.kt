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
package com.common.oops.feature.browser.impl.components

import com.common.oops.core.model.browser.FindInPageState

/**
 * Derived Find-in-page match status per `data-model.md` §5. Inactive or blank queries produce
 * [FindInPageStatus.None] so the bar never shows a misleading `0/0` count before a query is entered.
 */
internal sealed interface FindInPageStatus {
    data object None : FindInPageStatus

    data object NoMatches : FindInPageStatus

    data class Matches(
        val current: Int,
        val total: Int,
    ) : FindInPageStatus
}

/**
 * Pure formatter mapping [FindInPageState] (`query`, `currentMatch`, `totalMatches`) into the
 * user-visible and accessible match status.
 */
internal object FindInPageStatusFormatter {

    fun format(state: FindInPageState): FindInPageStatus {
        if (!state.isActive || state.query.isBlank()) return FindInPageStatus.None
        val totalMatches = state.totalMatches.coerceAtLeast(0)
        if (totalMatches == 0) return FindInPageStatus.NoMatches
        val currentMatch = (state.currentMatch + 1).coerceIn(1, totalMatches)
        return FindInPageStatus.Matches(current = currentMatch, total = totalMatches)
    }
}
