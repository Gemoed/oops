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
package com.common.lore.core.model.browser

import com.common.lore.core.model.data.BangShortcut
import com.common.lore.core.model.data.SearchEngineId

/**
 * Recorded normal-mode daily page visit keyed by web address and local calendar day.
 */
data class HistoryEntry(
    val id: String,
    val url: String,
    val title: String,
    val visitDayEpochDay: Long,
    val lastVisitedEpochMs: Long,
)

/**
 * User-saved bookmark entry.
 */
data class BookmarkItem(
    val id: String,
    val url: String,
    val title: String,
    val createdAtEpochMs: Long,
)

/**
 * Origin of a local URL-bar autocomplete suggestion.
 */
enum class SuggestionSource {
    BOOKMARK,
    HISTORY,
}

/**
 * Ranked local autocomplete suggestion rendered above the bottom address bar.
 */
data class SearchSuggestion(
    val url: String,
    val title: String,
    val source: SuggestionSource,
    val lastVisitedEpochMs: Long? = null,
)

/**
 * Active per-tab Find in Page session state.
 */
data class FindInPageState(
    val isActive: Boolean = false,
    val query: String = "",
    val currentMatch: Int = 0,
    val totalMatches: Int = 0,
)

/**
 * Normal-mode page navigation event emitted by the browser engine for history recording.
 */
data class VisitedPageEvent(
    val url: String,
    val title: String,
    val visitedAtEpochMs: Long,
)

/**
 * Unified suggestion item displayed in the address bar / new-tab search sheet.
 */
sealed interface AddressBarSuggestion {
    data class TypedInput(val query: String) : AddressBarSuggestion

    data class HistoryMatch(val entry: HistoryEntry) : AddressBarSuggestion

    data class RecentSearch(
        val query: String,
        val timestampMs: Long,
        val searchEngineId: SearchEngineId? = null,
        val faviconUrl: String? = null,
    ) : AddressBarSuggestion

    data class SearchSuggestion(val query: String) : AddressBarSuggestion

    data class ClipboardLink(val url: String) : AddressBarSuggestion

    data class BangSuggestion(val shortcut: BangShortcut) : AddressBarSuggestion
}

/**
 * Inline domain autocompletion result for the address bar input.
 */
data class UrlAutocompleteResult(
    val input: String,
    val completedUrl: String,
    val completionSuffix: String,
)
