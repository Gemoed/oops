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
package com.common.oops.core.ui

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.oops.core.model.browser.BookmarkItem
import com.common.oops.core.model.browser.FindInPageState
import com.common.oops.core.model.browser.HistoryEntry
import com.common.oops.core.model.browser.SearchSuggestion
import com.common.oops.core.model.browser.SuggestionSource
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.ThemeBrand
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData

/**
 * Shared representative sample data for Compose `@Preview`s across `:core:ui` and feature modules,
 * following the Now in Android `PreviewParameterData` pattern.
 */
object OopsPreviewParameterData {
    val sampleHistoryEntries: List<HistoryEntry> = listOf(
        HistoryEntry(
            id = "hist-1",
            url = "https://developer.android.com/jetpack/compose",
            title = "Jetpack Compose Documentation",
            visitDayEpochDay = 20_785L,
            lastVisitedEpochMs = 1_795_778_400_000L,
        ),
        HistoryEntry(
            id = "hist-2",
            url = "https://kotlinlang.org/docs/coroutines-overview.html",
            title = "Kotlin Coroutines Guide",
            visitDayEpochDay = 20_785L,
            lastVisitedEpochMs = 1_795_774_800_000L,
        ),
        HistoryEntry(
            id = "hist-3",
            url = "https://en.wikipedia.org/wiki/Mobile_browser",
            title = "Mobile browser - Wikipedia",
            visitDayEpochDay = 20_784L,
            lastVisitedEpochMs = 1_795_688_400_000L,
        ),
    )

    val sampleBookmarks: List<BookmarkItem> = listOf(
        BookmarkItem(
            id = "bm-1",
            url = "https://developer.android.com/jetpack/compose",
            title = "Jetpack Compose",
            createdAtEpochMs = 1_795_770_000_000L,
        ),
        BookmarkItem(
            id = "bm-2",
            url = "https://duckduckgo.com",
            title = "DuckDuckGo",
            createdAtEpochMs = 1_795_760_000_000L,
        ),
        BookmarkItem(
            id = "bm-3",
            url = "https://kagi.com",
            title = "Kagi Search",
            createdAtEpochMs = 1_795_750_000_000L,
        ),
    )

    val sampleSearchSuggestions: List<SearchSuggestion> = listOf(
        SearchSuggestion(
            url = "https://developer.android.com/jetpack/compose",
            title = "Jetpack Compose",
            source = SuggestionSource.BOOKMARK,
        ),
        SearchSuggestion(
            url = "https://kotlinlang.org/docs/coroutines-overview.html",
            title = "Kotlin Coroutines Guide",
            source = SuggestionSource.HISTORY,
            lastVisitedEpochMs = 1_795_774_800_000L,
        ),
        SearchSuggestion(
            url = "https://en.wikipedia.org/wiki/Mobile_browser",
            title = "Mobile browser - Wikipedia",
            source = SuggestionSource.HISTORY,
            lastVisitedEpochMs = 1_795_688_400_000L,
        ),
    )

    val sampleUserData: UserData = UserData(
        themeBrand = ThemeBrand.DEFAULT,
        darkThemeConfig = DarkThemeConfig.FOLLOW_SYSTEM,
        useDynamicColor = true,
        trackingProtectionLevel = TrackingProtectionLevel.STANDARD,
        searchEngineId = SearchEngineId.GOOGLE,
        customSearchEngineUrl = "https://search.example.org/?q=%s",
        autoArchiveDuration = AutoArchiveDuration.HOURS_24,
    )

    val sampleFindInPageStates: List<FindInPageState> = listOf(
        FindInPageState(isActive = true, query = "compose", currentMatch = 2, totalMatches = 7),
        FindInPageState(isActive = true, query = "missing", currentMatch = 0, totalMatches = 0),
        FindInPageState(isActive = false),
    )
}

/**
 * Provides populated and empty [HistoryEntry] lists for `@Preview` composables.
 */
class HistoryEntriesPreviewParameterProvider : PreviewParameterProvider<List<HistoryEntry>> {
    override val values: Sequence<List<HistoryEntry>> = sequenceOf(
        OopsPreviewParameterData.sampleHistoryEntries,
        emptyList(),
    )
}

/**
 * Provides populated and empty [BookmarkItem] lists for `@Preview` composables.
 */
class BookmarksPreviewParameterProvider : PreviewParameterProvider<List<BookmarkItem>> {
    override val values: Sequence<List<BookmarkItem>> = sequenceOf(
        OopsPreviewParameterData.sampleBookmarks,
        emptyList(),
    )
}

/**
 * Provides populated and empty [SearchSuggestion] lists for `@Preview` composables.
 */
class SearchSuggestionsPreviewParameterProvider : PreviewParameterProvider<List<SearchSuggestion>> {
    override val values: Sequence<List<SearchSuggestion>> = sequenceOf(
        OopsPreviewParameterData.sampleSearchSuggestions,
        emptyList(),
    )
}
