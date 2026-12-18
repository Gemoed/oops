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
package com.common.oops.feature.browser.impl.components.search

import com.common.oops.feature.browser.impl.SearchSheetTarget

internal data class SuggestionScrollState(
    val isBlankQuery: Boolean,
    val target: SearchSheetTarget,
)

/**
 * Scroll resets are required when entering/leaving the blank-query target or switching sheet
 * targets so local section headers stay anchored above their first row (`data-model.md` §6).
 */
internal fun shouldResetSuggestionScroll(
    previous: SuggestionScrollState?,
    current: SuggestionScrollState,
): Boolean = previous == null ||
    previous.isBlankQuery != current.isBlankQuery ||
    previous.target != current.target
