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
import com.common.oops.core.model.browser.AddressBarSuggestion
import com.common.oops.core.model.browser.BookmarkItem
import com.common.oops.core.model.browser.HistoryEntry
import com.common.oops.core.model.browser.SpeculativeIntent
import com.common.oops.core.model.browser.UrlAutocompleteResult
import com.common.oops.core.model.data.UserData
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpeculativeIntentSelectorTest {
    private val draft = SearchDraft(target = SearchSheetTarget.NEW_TAB, query = "goo", isPrivate = false)
    private val userData = UserData()

    @Test
    fun `private drafts never emit speculative intents`() {
        val suggestions = AddressBarSuggestionsResult(
            clipboardLink = AddressBarSuggestion.ClipboardLink("https://clip.example"),
            urlAutocomplete = UrlAutocompleteResult("goo", "google.com", "gle.com"),
        )
        assertNull(
            selectTopSpeculativeIntent(
                draft.copy(isPrivate = true, query = ""),
                suggestions,
                userData,
            ),
        )
    }

    @Test
    fun `inline autocomplete wins as single top candidate but is skipped on deletion`() {
        val suggestions = AddressBarSuggestionsResult(
            urlAutocomplete = UrlAutocompleteResult("goo", "google.com", "gle.com"),
            bookmarkMatches = listOf(BookmarkItem("1", "https://book.example", "Book", 1L)),
            searchSuggestions = listOf(AddressBarSuggestion.SearchSuggestion("google")),
        )
        val intent = selectTopSpeculativeIntent(draft, suggestions, userData)
        assertEquals(SpeculativeIntent.InlineAutocomplete("https://google.com"), intent)

        val deletingDraft = draft.copy(query = "go", previousQuery = "goo")
        val fallback = selectTopSpeculativeIntent(deletingDraft, suggestions, userData)
        assertEquals(SpeculativeIntent.BookmarkOrHistoryTopHit("https://book.example"), fallback)
    }

    @Test
    fun `bookmark or history top hit and search suggestions respect single candidate`() {
        val topHit = selectTopSpeculativeIntent(
            draft,
            AddressBarSuggestionsResult(
                bookmarkMatches = listOf(BookmarkItem("1", "https://book.example", "Book", 1L)),
                historyMatches = listOf(
                    AddressBarSuggestion.HistoryMatch(
                        HistoryEntry("h1", "https://history.example", "History", 1L, 1L),
                    ),
                ),
            ),
            userData,
        )
        assertEquals(SpeculativeIntent.BookmarkOrHistoryTopHit("https://book.example"), topHit)

        val search = selectTopSpeculativeIntent(
            draft,
            AddressBarSuggestionsResult(
                searchSuggestions = listOf(
                    AddressBarSuggestion.SearchSuggestion("google maps"),
                    AddressBarSuggestion.SearchSuggestion("google docs"),
                ),
            ),
            userData,
        )
        val searchIntent = search as? SpeculativeIntent.SearchSuggestion
        assertTrue(searchIntent?.url?.startsWith("https://www.google.com/search?q=") == true)
    }

    @Test
    fun `clipboard url is emitted only on blank opened sheet with lookup allowed`() {
        val suggestions = AddressBarSuggestionsResult(
            clipboardLink = AddressBarSuggestion.ClipboardLink("https://clip.example/path"),
        )
        val blankDraft = draft.copy(query = "")
        assertEquals(
            SpeculativeIntent.ClipboardUrl("https://clip.example/path"),
            selectTopSpeculativeIntent(blankDraft, suggestions, userData),
        )
        assertNull(
            selectTopSpeculativeIntent(
                blankDraft.copy(allowClipboardLookup = false),
                suggestions,
                userData,
            ),
        )
    }

    @Test
    fun `non-http candidates are rejected`() {
        val suggestions = AddressBarSuggestionsResult(
            urlAutocomplete = UrlAutocompleteResult("x", "javascript:alert(1)", ""),
            bookmarkMatches = listOf(BookmarkItem("1", "file:///etc/passwd", "Bad", 1L)),
        )
        assertNull(selectTopSpeculativeIntent(draft, suggestions, userData))
    }
}
