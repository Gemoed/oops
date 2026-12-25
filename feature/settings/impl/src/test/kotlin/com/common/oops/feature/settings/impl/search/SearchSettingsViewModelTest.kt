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
package com.common.oops.feature.settings.impl.search

import com.common.oops.core.data.test.repository.TestUserDataRepository
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.testing.util.TestDispatcherRule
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
import kotlin.test.assertNotNull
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
    fun `multi custom engines can be added selected without overwrite and persist in slice`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onOpenAddSearchEngineDialog()
        viewModel.onSaveCustomSearchEngine(
            name = "First",
            url = "https://first.example/search?q=%s",
        )
        viewModel.onOpenAddSearchEngineDialog()
        viewModel.onSaveCustomSearchEngine(
            name = "Second",
            url = "https://second.example/search?q=%s",
        )

        val userData = userDataRepository.userData.first()
        assertEquals(listOf("First", "Second"), userData.customSearchEngines.map { it.name })
        assertEquals(2, userData.customSearchEngines.map { it.id }.distinct().size)
        val second = userData.customSearchEngines.last()
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals(second.id, userData.selectedCustomSearchEngineId)

        val slice = viewModel.uiState.value.slice
        assertEquals(userData.customSearchEngines, slice.customSearchEngines)
        assertEquals(second.id, slice.selectedCustomSearchEngineId)
        assertEquals("Second", slice.customSearchEngineName)
        assertEquals("https://second.example/search?q=%s", slice.customSearchEngineUrl)

        val first = userData.customSearchEngines.first()
        viewModel.onSelectSearchEngine(SearchEngineId.CUSTOM, first.id)
        val selected = userDataRepository.userData.first()
        assertEquals(first.id, selected.selectedCustomSearchEngineId)
        assertEquals("First", selected.customSearchEngineName)
        assertEquals("https://first.example/search?q=%s", selected.customSearchEngineUrl)
        assertEquals(first.id, viewModel.uiState.value.slice.selectedCustomSearchEngineId)

        viewModel.onSelectSearchEngine(SearchEngineId.KAGI)
        val builtIn = userDataRepository.userData.first()
        assertEquals(SearchEngineId.KAGI, builtIn.searchEngineId)
        assertNull(builtIn.selectedCustomSearchEngineId)
        assertEquals("", builtIn.customSearchEngineUrl)
        assertEquals(listOf("First", "Second"), builtIn.customSearchEngines.map { it.name })
    }

    @Test
    fun `edit dialog prefills state validates with add parity and updates engine`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        viewModel.onOpenAddSearchEngineDialog()
        viewModel.onSaveCustomSearchEngine(
            name = "First",
            url = "https://first.example/search?q=%s",
        )
        val first = userDataRepository.userData.first().customSearchEngines.single()

        viewModel.onOpenEditCustomEngineDialog(first.id)
        val openState = viewModel.uiState.value
        assertTrue(openState.isAddSearchEngineDialogOpen)
        assertTrue(openState.isEditingCustomEngine)
        assertEquals(first.id, openState.editingCustomEngineId)

        viewModel.onSaveCustomSearchEngine(name = "   ", url = "https://invalid.example/search")
        val invalidState = viewModel.uiState.value
        assertTrue(invalidState.isAddSearchEngineDialogOpen)
        assertTrue(invalidState.addSearchEngineNameError)
        assertEquals(CustomSearchUrlError.MISSING_PLACEHOLDER, invalidState.addSearchEngineUrlError)
        assertEquals(first, userDataRepository.userData.first().customSearchEngines.single())

        viewModel.onClearAddSearchEngineErrors()
        assertFalse(viewModel.uiState.value.addSearchEngineNameError)
        assertNull(viewModel.uiState.value.addSearchEngineUrlError)

        viewModel.onSaveCustomSearchEngine(
            name = "First Updated",
            url = "https://first.example/search?term=%s",
        )
        val savedState = viewModel.uiState.value
        assertFalse(savedState.isAddSearchEngineDialogOpen)
        assertNull(savedState.editingCustomEngineId)
        assertFalse(savedState.isEditingCustomEngine)
        val updated = userDataRepository.userData.first()
        val engine = updated.customSearchEngines.single()
        assertEquals(first.id, engine.id)
        assertEquals("First Updated", engine.name)
        assertEquals("https://first.example/search?term=%s", engine.urlTemplate)
        assertEquals(first.id, updated.selectedCustomSearchEngineId)
        assertEquals(SearchEngineId.CUSTOM, updated.searchEngineId)
        assertEquals("First Updated", updated.customSearchEngineName)
        assertEquals("https://first.example/search?term=%s", updated.customSearchEngineUrl)

        viewModel.onOpenEditCustomEngineDialog(first.id)
        viewModel.onDismissAddSearchEngineDialog()
        assertFalse(viewModel.uiState.value.isAddSearchEngineDialogOpen)
        assertNull(viewModel.uiState.value.editingCustomEngineId)
        assertEquals(engine, userDataRepository.userData.first().customSearchEngines.single())
    }

    @Test
    fun `delete active custom engine falls back to Google while non-active delete preserves selection`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        viewModel.onOpenAddSearchEngineDialog()
        viewModel.onSaveCustomSearchEngine("First", "https://first.example/search?q=%s")
        viewModel.onOpenAddSearchEngineDialog()
        viewModel.onSaveCustomSearchEngine("Second", "https://second.example/search?q=%s")
        val engines = userDataRepository.userData.first().customSearchEngines
        val first = engines[0]
        val second = engines[1]

        viewModel.onDeleteCustomSearchEngine(first.id)
        val afterNonActiveDelete = userDataRepository.userData.first()
        assertEquals(listOf(second), afterNonActiveDelete.customSearchEngines)
        assertEquals(SearchEngineId.CUSTOM, afterNonActiveDelete.searchEngineId)
        assertEquals(second.id, afterNonActiveDelete.selectedCustomSearchEngineId)
        assertEquals("Second", afterNonActiveDelete.customSearchEngineName)
        assertNotNull(viewModel.uiState.value.slice.customSearchEngines.singleOrNull())

        viewModel.onDeleteCustomSearchEngine(second.id)
        val afterActiveDelete = userDataRepository.userData.first()
        assertTrue(afterActiveDelete.customSearchEngines.isEmpty())
        assertEquals(SearchEngineId.GOOGLE, afterActiveDelete.searchEngineId)
        assertNull(afterActiveDelete.selectedCustomSearchEngineId)
        assertEquals("", afterActiveDelete.customSearchEngineUrl)
        assertTrue(viewModel.uiState.value.slice.customSearchEngines.isEmpty())
    }

    @Test
    fun `search suggestions, recent searches, bangs, and address bar toggles persist`() = runTest {
        viewModel.onToggleShowSearchSuggestions(false)
        viewModel.onToggleShowRecentSearches(false)
        viewModel.onToggleBangsEnabled(false)
        viewModel.onToggleSearchBrowsingHistory(true)
        viewModel.onToggleShowClipboardSuggestions(false)
        viewModel.onToggleAutocompleteUrls(false)
        viewModel.onToggleAutoOpenKeyboardOnLaunch(true)

        val userData = userDataRepository.userData.first()
        assertFalse(userData.showSearchSuggestions)
        assertFalse(userData.showRecentSearches)
        assertFalse(userData.bangsEnabled)
        assertTrue(userData.searchBrowsingHistory)
        assertFalse(userData.showClipboardSuggestions)
        assertFalse(userData.autocompleteUrls)
        assertTrue(userData.autoOpenKeyboardOnLaunch)
    }
}
