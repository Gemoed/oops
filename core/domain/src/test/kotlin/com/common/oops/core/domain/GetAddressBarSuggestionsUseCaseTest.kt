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
package com.common.oops.core.domain

import app.cash.turbine.test
import com.common.oops.core.data.repository.ClipboardRepository
import com.common.oops.core.data.repository.DomainAutocompleteRepository
import com.common.oops.core.data.test.repository.TestBookmarkRepository
import com.common.oops.core.data.test.repository.TestClipboardRepository
import com.common.oops.core.data.test.repository.TestHistoryRepository
import com.common.oops.core.data.test.repository.TestRecentSearchRepository
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.UserData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GetAddressBarSuggestionsUseCaseTest {

    @Test
    fun `private tabs suppress remote search suggestions, recent searches, and browsing history while keeping bookmarks`() = runTest {
        val recentRepo = TestRecentSearchRepository().apply {
            recordSearch("kotlin coroutines", isPrivate = false, timestampMs = 1_000L)
        }
        val historyRepo = TestHistoryRepository().apply {
            recordVisit("https://kotlinlang.org/", "Kotlin", 1_000L)
        }
        val bookmarkRepo = TestBookmarkRepository().apply {
            toggleBookmark("https://kotlinlang.org/docs", "Kotlin Docs")
        }
        var remoteCalls = 0
        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = recentRepo,
            historyRepository = historyRepo,
            bookmarkRepository = bookmarkRepo,
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            fetchRemoteSuggestions = { query, _ ->
                remoteCalls++
                listOf("$query docs")
            },
        )

        val result = useCase(
            query = "kot",
            isPrivate = true,
            userData = UserData(
                showSearchSuggestions = true,
                showRecentSearches = true,
                searchBrowsingHistory = true,
                searchBookmarks = true,
            ),
        ).first()

        assertEquals(0, remoteCalls)
        assertTrue(result.recentSearches.isEmpty())
        assertTrue(result.historyMatches.isEmpty())
        assertTrue(result.searchSuggestions.isEmpty())
        assertEquals(listOf("https://kotlinlang.org/docs"), result.bookmarkMatches.map { it.url })
        assertEquals("kot", result.typedInput?.query)
    }

    @Test
    fun `typedInput is emitted for non-blank queries and null for blank queries`() = runTest {
        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = TestRecentSearchRepository(),
            historyRepository = TestHistoryRepository(),
            domainAutocompleteRepository = DomainAutocompleteRepository(),
        )

        val blankResult = useCase(
            query = "   ",
            isPrivate = false,
            userData = UserData(),
        ).first()
        assertNull(blankResult.typedInput)

        val nonBlankResult = useCase(
            query = "  kotlin  ",
            isPrivate = false,
            userData = UserData(),
        ).first()
        assertEquals("kotlin", nonBlankResult.typedInput?.query)
    }

    @Test
    fun `recent searches are not recorded in private tabs`() = runTest {
        val recentRepo = TestRecentSearchRepository()
        recentRepo.recordSearch("private query", isPrivate = true)
        assertTrue(recentRepo.observeRecentSearches().first().isEmpty())

        recentRepo.recordSearch("normal query", isPrivate = false)
        assertEquals(listOf("normal query"), recentRepo.observeRecentSearches().first().map { it.query })
    }

    @Test
    fun `toggles suppress disabled suggestion categories`() = runTest {
        val recentRepo = TestRecentSearchRepository()
        recentRepo.recordSearch("mozilla", isPrivate = false)
        val historyRepo = TestHistoryRepository()
        historyRepo.recordVisit("https://mozilla.org/", "Mozilla", 1000L)

        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = recentRepo,
            historyRepository = historyRepo,
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            fetchRemoteSuggestions = { query, _ -> listOf("$query remote") },
        )

        val defaultResult = useCase(
            query = "moz",
            isPrivate = false,
            userData = UserData(),
        ).first()
        assertTrue(defaultResult.historyMatches.isEmpty())

        val enabled = useCase(
            query = "moz",
            isPrivate = false,
            userData = UserData(searchBrowsingHistory = true),
        ).first { it.searchSuggestions.isNotEmpty() }
        assertNotNull(enabled.urlAutocomplete)
        assertTrue(enabled.recentSearches.isNotEmpty())
        assertTrue(enabled.historyMatches.isNotEmpty())

        val disabled = useCase(
            query = "moz",
            isPrivate = false,
            userData = UserData(
                showSearchSuggestions = false,
                showRecentSearches = false,
                searchBrowsingHistory = false,
                autocompleteUrls = false,
            ),
        ).first()
        assertNull(disabled.urlAutocomplete)
        assertTrue(disabled.recentSearches.isEmpty())
        assertTrue(disabled.historyMatches.isEmpty())
        assertTrue(disabled.searchSuggestions.isEmpty())
    }

    @Test
    fun `searchBookmarks and showClipboardSuggestions gate bookmark and clipboard suggestions`() = runTest {
        val recentRepo = TestRecentSearchRepository()
        val historyRepo = TestHistoryRepository()
        val bookmarkRepo = TestBookmarkRepository().apply {
            toggleBookmark("https://kotlinlang.org/", "Kotlin")
        }
        val clipboardRepo = TestClipboardRepository().apply {
            currentCopiedUrl = "https://mozilla.org/"
        }

        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = recentRepo,
            historyRepository = historyRepo,
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            bookmarkRepository = bookmarkRepo,
            clipboardRepository = clipboardRepo,
        )

        val blankWithClipboard = useCase("", isPrivate = false, userData = UserData())
            .first { it.clipboardLink != null }
        assertEquals("https://mozilla.org/", blankWithClipboard.clipboardLink?.url)

        val blankNoClipboard = useCase(
            "",
            isPrivate = false,
            userData = UserData(showClipboardSuggestions = false),
        ).first()
        assertNull(blankNoClipboard.clipboardLink)

        val queryWithBookmark = useCase("kot", isPrivate = false, userData = UserData()).first()
        assertEquals(listOf("https://kotlinlang.org/"), queryWithBookmark.bookmarkMatches.map { it.url })

        val queryNoBookmark = useCase(
            "kot",
            isPrivate = false,
            userData = UserData(searchBookmarks = false),
        ).first()
        assertTrue(queryNoBookmark.bookmarkMatches.isEmpty())
    }

    @Test
    fun `backspacing skips autocomplete, local suggestions emit before delayed remote, and clipboard suspends cleanly`() = runTest {
        val recentRepo = TestRecentSearchRepository().apply {
            recordSearch("mozilla", isPrivate = false, timestampMs = 1_000L)
        }
        val historyRepo = TestHistoryRepository().apply {
            recordVisit("https://mozilla.org/", "Mozilla", 1_000L)
        }
        var clipboardCalls = 0
        val slowClipboardRepo = object : ClipboardRepository {
            override suspend fun getCopiedUrl(): String {
                clipboardCalls++
                delay(50L)
                return "https://example.org/copied"
            }

            override suspend fun copyText(label: String, text: String) = Unit
        }
        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = recentRepo,
            historyRepository = historyRepo,
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            bookmarkRepository = TestBookmarkRepository(),
            clipboardRepository = slowClipboardRepo,
            fetchRemoteSuggestions = { query, _ ->
                delay(500L)
                listOf("$query remote-hit")
            },
        )

        val forwardTyped = useCase(
            query = "moz",
            isPrivate = false,
            userData = UserData(),
            previousQuery = "mo",
        ).first()
        assertNotNull(forwardTyped.urlAutocomplete)

        val backspaced = useCase(
            query = "mo",
            isPrivate = false,
            userData = UserData(),
            previousQuery = "moz",
        ).first()
        assertNull(backspaced.urlAutocomplete)

        useCase(
            query = "moz",
            isPrivate = false,
            userData = UserData(searchBrowsingHistory = true),
            previousQuery = "mo",
        ).test {
            val localOnly = awaitItem()
            assertTrue(localOnly.searchSuggestions.isEmpty())
            assertTrue(localOnly.historyMatches.isNotEmpty())

            val withRemote = awaitItem()
            assertEquals(listOf("moz remote-hit"), withRemote.searchSuggestions.map { it.query })
            cancelAndIgnoreRemainingEvents()
        }

        val blankClipboard = useCase("", isPrivate = false, userData = UserData())
            .first { it.clipboardLink != null }
        assertEquals(1, clipboardCalls)
        assertEquals("https://example.org/copied", blankClipboard.clipboardLink?.url)
    }

    @Test
    fun `recent searches preserve originating engine attribution when default engine changes`() = runTest {
        val recentRepo = TestRecentSearchRepository()
        recentRepo.recordSearch(
            query = "android compose",
            isPrivate = false,
            searchEngineId = SearchEngineId.GOOGLE,
            faviconUrl = "https://www.google.com/favicon.ico",
            timestampMs = 1_000L,
        )
        recentRepo.recordSearch(
            query = "kotlin flow",
            isPrivate = false,
            searchEngineId = SearchEngineId.PERPLEXITY,
            faviconUrl = "https://www.perplexity.ai/favicon.ico",
            timestampMs = 2_000L,
        )

        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = recentRepo,
            historyRepository = TestHistoryRepository(),
            domainAutocompleteRepository = DomainAutocompleteRepository(),
        )

        val result = useCase(
            query = "",
            isPrivate = false,
            userData = UserData(searchEngineId = SearchEngineId.PERPLEXITY),
        ).first()

        val googleEntry = result.recentSearches.first { it.query == "android compose" }
        val perplexityEntry = result.recentSearches.first { it.query == "kotlin flow" }
        assertEquals(SearchEngineId.GOOGLE, googleEntry.searchEngineId)
        assertEquals("https://www.google.com/favicon.ico", googleEntry.faviconUrl)
        assertEquals(SearchEngineId.PERPLEXITY, perplexityEntry.searchEngineId)
        assertEquals("https://www.perplexity.ai/favicon.ico", perplexityEntry.faviconUrl)
    }

    @Test
    fun `pinned sites are emitted only when query and active bang are blank`() = runTest {
        val bookmarkRepo = TestBookmarkRepository().apply {
            toggleBookmark("https://kotlinlang.org/", "Kotlin")
            toggleBookmark("https://developer.android.com/", "Android Developers")
        }
        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = TestRecentSearchRepository(),
            historyRepository = TestHistoryRepository(),
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            bookmarkRepository = bookmarkRepo,
        )

        val blankResult = useCase(
            query = "",
            isPrivate = false,
            userData = UserData(searchBookmarks = false),
        ).first()
        assertEquals(
            setOf("https://kotlinlang.org/", "https://developer.android.com/"),
            blankResult.pinnedSites.map { it.url }.toSet(),
        )

        val queryResult = useCase(
            query = "kot",
            isPrivate = false,
            userData = UserData(),
        ).first()
        assertTrue(queryResult.pinnedSites.isEmpty())
    }
}
