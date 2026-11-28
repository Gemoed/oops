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

import com.common.lore.core.data.repository.DomainAutocompleteRepository
import com.common.lore.core.data.test.repository.TestBookmarkRepository
import com.common.lore.core.data.test.repository.TestClipboardRepository
import com.common.lore.core.data.test.repository.TestHistoryRepository
import com.common.lore.core.data.test.repository.TestRecentSearchRepository
import com.common.lore.core.model.data.UserData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GetAddressBarSuggestionsUseCaseTest {

    @Test
    fun `search suggestions remain enabled in private tabs when showSearchSuggestions is true`() = runTest {
        val recentRepo = TestRecentSearchRepository()
        val historyRepo = TestHistoryRepository()
        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = recentRepo,
            historyRepository = historyRepo,
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            fetchRemoteSuggestions = { query, _ -> listOf("$query news", "$query docs") },
        )

        val result = useCase(
            query = "kotlin",
            isPrivate = true,
            userData = UserData(showSearchSuggestions = true),
        ).first { it.searchSuggestions.isNotEmpty() }

        assertEquals(listOf("kotlin news", "kotlin docs"), result.searchSuggestions.map { it.query })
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

        val blankWithClipboard = useCase("", isPrivate = false, userData = UserData()).first()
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
}
