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

import app.cash.turbine.test
import com.common.oops.core.data.repository.DomainAutocompleteRepository
import com.common.oops.core.data.test.repository.FakeBangRepository
import com.common.oops.core.data.test.repository.TestBookmarkRepository
import com.common.oops.core.data.test.repository.TestHistoryRepository
import com.common.oops.core.data.test.repository.TestRecentSearchRepository
import com.common.oops.core.data.test.repository.TestUserDataRepository
import com.common.oops.core.domain.GetAddressBarSuggestionsUseCase
import com.common.oops.core.domain.ResolveNavigationInputUseCase
import com.common.oops.core.model.data.BangCategory
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.UserData
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchSheetStateBuilderTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    @Test
    fun `consecutive non-blank queries retain prior suggestions until active query emits and discard stale fetches`() = runTest {
        val userDataRepo = TestUserDataRepository()
        userDataRepo.setShowSearchSuggestions(true)
        userDataRepo.setShowRecentSearches(false)
        val searchDraft = MutableStateFlow<SearchDraft?>(
            SearchDraft(
                target = SearchSheetTarget.NEW_TAB,
                query = "h",
                isPrivate = false,
            ),
        )
        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = TestRecentSearchRepository(),
            historyRepository = TestHistoryRepository(),
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            bookmarkRepository = TestBookmarkRepository(),
            fetchRemoteSuggestions = { query, _ ->
                when (query) {
                    "h" -> {
                        delay(50L)
                        listOf("hello", "how")
                    }

                    "ha" -> {
                        delay(300L)
                        listOf("stale ha result")
                    }

                    else -> {
                        delay(80L)
                        listOf("hank", "happy")
                    }
                }
            },
        )

        buildSearchSuggestionsFlow(
            searchDraft = searchDraft,
            userDataRepository = userDataRepo,
            latestUserDataProvider = { UserData() },
            getAddressBarSuggestions = useCase,
        ).test {
            // Initial "h" local emission then remote suggestions
            val hLocal = awaitItem()
            assertEquals("h", hLocal.first?.query)
            assertTrue(hLocal.second.searchSuggestions.isEmpty())

            val hRemote = awaitItem()
            assertEquals(listOf("hello", "how"), hRemote.second.searchSuggestions.map { it.query })

            // Typing "ha" retains ["hello", "how"] immediately without flashing empty
            searchDraft.value = SearchDraft(
                target = SearchSheetTarget.NEW_TAB,
                query = "ha",
                previousQuery = "h",
                isPrivate = false,
            )
            val haRetained = awaitItem()
            assertEquals("ha", haRetained.first?.query)
            assertEquals(listOf("hello", "how"), haRetained.second.searchSuggestions.map { it.query })

            // Rapidly superseding "ha" with "han" cancels "ha"'s slow fetch and still retains ["hello", "how"]
            searchDraft.value = SearchDraft(
                target = SearchSheetTarget.NEW_TAB,
                query = "han",
                previousQuery = "ha",
                isPrivate = false,
            )
            val hanRetained = awaitItem()
            assertEquals("han", hanRetained.first?.query)
            assertEquals(listOf("hello", "how"), hanRetained.second.searchSuggestions.map { it.query })

            // Only "han"'s results arrive; "stale ha result" is never emitted
            val hanRemote = awaitItem()
            assertEquals("han", hanRemote.first?.query)
            assertEquals(listOf("hank", "happy"), hanRemote.second.searchSuggestions.map { it.query })

            // Clearing back to blank resets retained suggestions
            searchDraft.value = SearchDraft(
                target = SearchSheetTarget.NEW_TAB,
                query = "",
                previousQuery = "han",
                isPrivate = false,
            )
            val cleared = awaitItem()
            assertEquals("", cleared.first?.query)
            assertTrue(cleared.second.searchSuggestions.isEmpty())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `clearing to blank or whitespace drops retained and delayed remote suggestions while keeping local recents`() = runTest {
        val userDataRepo = TestUserDataRepository()
        userDataRepo.setShowSearchSuggestions(true)
        userDataRepo.setShowRecentSearches(true)
        val recentSearchRepo = TestRecentSearchRepository().apply {
            recordSearch(
                query = "the browser company",
                isPrivate = false,
                searchEngineId = SearchEngineId.GOOGLE,
                faviconUrl = null,
                timestampMs = 1_000L,
            )
        }
        val searchDraft = MutableStateFlow<SearchDraft?>(
            SearchDraft(
                target = SearchSheetTarget.NEW_TAB,
                query = "the",
                isPrivate = false,
            ),
        )
        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = recentSearchRepo,
            historyRepository = TestHistoryRepository(),
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            bookmarkRepository = TestBookmarkRepository(),
            fetchRemoteSuggestions = { query, _ ->
                delay(400L)
                listOf("stale remote $query")
            },
        )

        buildSearchSuggestionsFlow(
            searchDraft = searchDraft,
            userDataRepository = userDataRepo,
            latestUserDataProvider = { userDataRepo.cachedUserData ?: UserData() },
            getAddressBarSuggestions = useCase,
        ).test {
            val nonBlankLocal = awaitItem()
            assertEquals("the", nonBlankLocal.first?.query)
            assertTrue(nonBlankLocal.second.searchSuggestions.isEmpty())

            // Clear while the prior remote fetch is still delayed/in-flight.
            searchDraft.value = SearchDraft(
                target = SearchSheetTarget.NEW_TAB,
                query = "",
                previousQuery = "the",
                isPrivate = false,
            )
            val cleared = awaitItem()
            assertEquals("", cleared.first?.query)
            assertTrue(cleared.second.searchSuggestions.isEmpty())
            assertEquals(
                listOf("the browser company"),
                cleared.second.recentSearches.map { it.query },
            )

            testScheduler.advanceTimeBy(600L)
            expectNoEvents()

            // Whitespace-only queries behave like blank: local recents stay, remote stays empty.
            searchDraft.value = SearchDraft(
                target = SearchSheetTarget.NEW_TAB,
                query = "   ",
                previousQuery = "",
                isPrivate = false,
            )
            val whitespace = awaitItem()
            assertEquals("   ", whitespace.first?.query)
            assertTrue(whitespace.second.searchSuggestions.isEmpty())
            assertEquals(
                listOf("the browser company"),
                whitespace.second.recentSearches.map { it.query },
            )

            testScheduler.advanceTimeBy(600L)
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `bang prefix suppresses OpenSearch network calls and surfaces AI vs Search suggestions`() = runTest {
        val userDataRepo = TestUserDataRepository()
        userDataRepo.setShowSearchSuggestions(true)
        var remoteCalls = 0
        val searchDraft = MutableStateFlow<SearchDraft?>(
            SearchDraft(
                target = SearchSheetTarget.NEW_TAB,
                query = "!c",
                isPrivate = false,
            ),
        )
        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = TestRecentSearchRepository(),
            historyRepository = TestHistoryRepository(),
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            bookmarkRepository = TestBookmarkRepository(),
            bangRepository = FakeBangRepository(),
            fetchRemoteSuggestions = { _, _ ->
                remoteCalls++
                listOf("leaked")
            },
        )

        buildSearchSuggestionsFlow(
            searchDraft = searchDraft,
            userDataRepository = userDataRepo,
            latestUserDataProvider = { UserData() },
            getAddressBarSuggestions = useCase,
        ).test {
            val emission = awaitItem()
            assertTrue(emission.second.bangSuggestions.any { it.shortcut.category == BangCategory.AI })
            assertTrue(emission.second.searchSuggestions.isEmpty())
            testScheduler.advanceTimeBy(300L)
            assertEquals(0, remoteCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `blank search sheet state includes pinned sites from bookmark repository`() = runTest {
        val userDataRepo = TestUserDataRepository()
        val bookmarkRepo = TestBookmarkRepository().apply {
            toggleBookmark("https://youtube.com", "Official VG Music - YouTube")
        }
        val searchDraft = MutableStateFlow<SearchDraft?>(
            SearchDraft(
                target = SearchSheetTarget.NEW_TAB,
                query = "",
                isPrivate = false,
            ),
        )
        val useCase = GetAddressBarSuggestionsUseCase(
            recentSearchRepository = TestRecentSearchRepository(),
            historyRepository = TestHistoryRepository(),
            domainAutocompleteRepository = DomainAutocompleteRepository(),
            bookmarkRepository = bookmarkRepo,
        )

        buildSearchSuggestionsFlow(
            searchDraft = searchDraft,
            userDataRepository = userDataRepo,
            latestUserDataProvider = { UserData() },
            getAddressBarSuggestions = useCase,
        ).test {
            val (draft, suggestions) = awaitItem()
            val sheetState = buildSearchSheetState(
                draft = requireNotNull(draft),
                suggestions = suggestions,
                userData = UserData(),
                resolveNavigationInput = ResolveNavigationInputUseCase(),
            )
            assertEquals(listOf("Official VG Music - YouTube"), sheetState.pinnedSites.map { it.title })
            cancelAndIgnoreRemainingEvents()
        }
    }
}
