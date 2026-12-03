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
package com.common.lore.feature.settings.impl.search

import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SearchSettingsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var userDataRepository: TestUserDataRepository
    private lateinit var viewModel: SearchSettingsViewModel

    @Before
    fun setup() {
        userDataRepository = TestUserDataRepository()
        viewModel = SearchSettingsViewModel(userDataRepository = userDataRepository)
    }

    @Test
    fun `search engine preset and valid custom engine persist while invalid input shows and clears errors`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onSelectSearchEngine(SearchEngineId.KAGI)
        assertEquals(SearchEngineId.KAGI, userDataRepository.userData.first().searchEngineId)

        viewModel.onOpenAddSearchEngineDialog()
        assertTrue(viewModel.uiState.value.isAddSearchEngineDialogOpen)

        viewModel.onAddCustomSearchEngine(name = "   ", url = "https://invalid.example/search")
        val invalidState = viewModel.uiState.value
        assertTrue(invalidState.isAddSearchEngineDialogOpen)
        assertTrue(invalidState.addSearchEngineNameError)
        assertEquals(CustomSearchUrlError.MISSING_PLACEHOLDER, invalidState.addSearchEngineUrlError)
        assertEquals(SearchEngineId.KAGI, userDataRepository.userData.first().searchEngineId)

        viewModel.onClearAddSearchEngineErrors()
        assertFalse(viewModel.uiState.value.addSearchEngineNameError)
        assertNull(viewModel.uiState.value.addSearchEngineUrlError)

        viewModel.onAddCustomSearchEngine(
            name = " Startpage ",
            url = "https://www.startpage.com/sp/search?q=%s",
        )
        val validState = viewModel.uiState.value
        assertFalse(validState.isAddSearchEngineDialogOpen)
        assertFalse(validState.addSearchEngineNameError)
        assertNull(validState.addSearchEngineUrlError)

        val userData = userDataRepository.userData.first()
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals("Startpage", userData.customSearchEngineName)
        assertEquals("https://www.startpage.com/sp/search?q=%s", userData.customSearchEngineUrl)

        viewModel.onOpenAddSearchEngineDialog()
        viewModel.onDismissAddSearchEngineDialog()
        assertFalse(viewModel.uiState.value.isAddSearchEngineDialogOpen)
    }

    @Test
    fun `search suggestions, recent searches, and bangs toggles persist`() = runTest {
        viewModel.onToggleShowSearchSuggestions(false)
        viewModel.onToggleShowRecentSearches(false)
        viewModel.onToggleBangsEnabled(false)

        val userData = userDataRepository.userData.first()
        assertFalse(userData.showSearchSuggestions)
        assertFalse(userData.showRecentSearches)
        assertFalse(userData.bangsEnabled)
    }
}
