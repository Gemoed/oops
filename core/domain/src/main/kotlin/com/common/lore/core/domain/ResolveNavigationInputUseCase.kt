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
package com.common.lore.core.domain

import com.common.lore.core.model.browser.NavigationInput
import javax.inject.Inject

/**
 * Classifies raw address-bar text into [NavigationInput.Empty], [NavigationInput.Url],
 * or a Google [NavigationInput.Search].
 */
class ResolveNavigationInputUseCase @Inject constructor() {
    operator fun invoke(rawInput: String): NavigationInput {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return NavigationInput.Empty
        }
        return if (UrlInputClassifier.isUrlLike(trimmed)) {
            NavigationInput.Url(
                rawInput = rawInput,
                normalizedUrl = UrlInputClassifier.toNormalizedUrl(trimmed),
            )
        } else {
            NavigationInput.Search(
                rawInput = rawInput,
                query = trimmed,
                searchUrl = UrlInputClassifier.buildGoogleSearchUrl(trimmed),
            )
        }
    }
}
