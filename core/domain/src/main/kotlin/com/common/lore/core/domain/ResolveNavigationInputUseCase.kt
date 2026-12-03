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
import com.common.lore.core.model.data.ActiveBangSelection
import com.common.lore.core.model.data.BangCatalogSnapshot
import com.common.lore.core.model.data.BangCatalogSource
import com.common.lore.core.model.data.SearchEngineId
import javax.inject.Inject

/**
 * Classifies raw address-bar text (and optional [ActiveBangSelection]) into [NavigationInput.Empty],
 * [NavigationInput.Bang], [NavigationInput.Url], or a configured [NavigationInput.Search].
 */
class ResolveNavigationInputUseCase @Inject constructor() {
    operator fun invoke(
        rawInput: String,
        searchEngineId: SearchEngineId = SearchEngineId.GOOGLE,
        customSearchUrl: String = "",
        activeBang: ActiveBangSelection? = null,
        bangCatalog: BangCatalogSnapshot = BangCatalogSnapshot.EmptyDisabled,
    ): NavigationInput {
        val trimmed = rawInput.trim()

        if (activeBang != null && bangCatalog.source != BangCatalogSource.DISABLED) {
            val shortcut = activeBang.toShortcut()
            return NavigationInput.Bang(
                rawInput = rawInput,
                trigger = shortcut.trigger,
                siteName = shortcut.siteName,
                query = trimmed,
                resolvedUrl = BangQueryResolver.buildTargetUrl(shortcut, trimmed),
                isEmptyQuery = trimmed.isEmpty(),
            )
        }

        if (trimmed.isEmpty()) {
            return NavigationInput.Empty
        }

        BangQueryResolver.extractBang(trimmed, bangCatalog)?.let { extracted ->
            return NavigationInput.Bang(
                rawInput = rawInput,
                trigger = extracted.shortcut.trigger,
                siteName = extracted.shortcut.siteName,
                query = extracted.remainingQuery,
                resolvedUrl = BangQueryResolver.buildTargetUrl(
                    shortcut = extracted.shortcut,
                    remainingQuery = extracted.remainingQuery,
                ),
                isEmptyQuery = extracted.remainingQuery.isEmpty(),
            )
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
                searchUrl = SearchEngineCatalog.buildSearchUrl(
                    query = trimmed,
                    searchEngineId = searchEngineId,
                    customSearchUrl = customSearchUrl,
                ),
            )
        }
    }
}
