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
package com.common.oops.feature.browser.impl

import com.common.oops.core.domain.AddressBarSuggestionsResult
import com.common.oops.core.domain.SearchEngineCatalog
import com.common.oops.core.model.browser.SpeculativeIntent
import com.common.oops.core.model.data.UserData

/**
 * Picks at most one top/winning speculative candidate from the current search-sheet state.
 * Never emits anything in private mode and never emits inline autocomplete on deletion.
 */
internal fun selectTopSpeculativeIntent(
    draft: SearchDraft,
    suggestions: AddressBarSuggestionsResult,
    userData: UserData,
): SpeculativeIntent? {
    if (draft.isPrivate) return null
    val query = draft.query.trim()
    val previous = draft.previousQuery.trim()
    val isDeletion = query.length < previous.length &&
        previous.startsWith(query, ignoreCase = true)

    if (query.isEmpty() && draft.allowClipboardLookup) {
        suggestions.clipboardLink?.url
            ?.let(::normalizeHttpUrl)
            ?.let { return SpeculativeIntent.ClipboardUrl(it) }
    }

    if (!isDeletion) {
        suggestions.urlAutocomplete?.completedUrl
            ?.let(::normalizeHttpUrl)
            ?.let { return SpeculativeIntent.InlineAutocomplete(it) }
    }

    suggestions.bookmarkMatches.firstOrNull()?.url
        ?.let(::normalizeHttpUrl)
        ?.let { return SpeculativeIntent.BookmarkOrHistoryTopHit(it) }
    suggestions.historyMatches.firstOrNull()?.entry?.url
        ?.let(::normalizeHttpUrl)
        ?.let { return SpeculativeIntent.BookmarkOrHistoryTopHit(it) }

    if (!isDeletion && query.isNotEmpty()) {
        suggestions.searchSuggestions.firstOrNull()?.query
            ?.takeIf { it.isNotBlank() }
            ?.let { suggestionQuery ->
                val url = SearchEngineCatalog.buildSearchUrl(
                    query = suggestionQuery,
                    searchEngineId = userData.searchEngineId,
                    customSearchUrl = userData.customSearchEngineUrl,
                )
                normalizeHttpUrl(url)?.let { return SpeculativeIntent.SearchSuggestion(it) }
            }
    }

    return null
}

private fun normalizeHttpUrl(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
    val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
    return candidate.takeIf(SpeculativeIntent::isHttpOrHttpsUrl)
}
