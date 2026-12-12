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
package com.common.oops.feature.history.impl

import app.cash.turbine.test
import com.common.oops.core.browser.BrowserSurfaceHost
import com.common.oops.core.browser.testing.FakeBrowserController
import com.common.oops.core.data.test.repository.TestHistoryRepository
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.model.browser.BrowserExternalUriEvent
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.HistoryEntry
import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.VisitedPageEvent
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class HistoryViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var historyRepository: TestHistoryRepository
    private lateinit var controller: FakeBrowserController
    private lateinit var viewModel: HistoryViewModel

    @Before
    fun setup() {
        historyRepository = TestHistoryRepository()
        controller = FakeBrowserController()
        viewModel = HistoryViewModel(historyRepository, controller)
    }

    @Test
    fun `search filters entries and opening entry navigates controller`() = runTest {
        val h1 = HistoryEntry("1", "https://kotlinlang.org", "Kotlin", 20_000L, 2_000L)
        val h2 = HistoryEntry("2", "https://example.org", "Example", 20_000L, 1_000L)
        historyRepository.sendHistory(listOf(h1, h2))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val initial = assertIs<HistoryUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("1", "2"), initial.entries.map { it.id })

        viewModel.onSearchQueryChanged("kotlin")
        val filtered = assertIs<HistoryUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("1"), filtered.entries.map { it.id })

        viewModel.events.test {
            viewModel.onOpenEntry(h1)
            assertEquals(listOf("https://kotlinlang.org"), controller.openedUrls)
            assertEquals(HistoryEvent.OpenUrl, awaitItem())
        }
    }

    @Test
    fun `delete entry, undo, and clear all update repository`() = runTest {
        val h1 = HistoryEntry("1", "https://kotlinlang.org", "Kotlin", 20_000L, 2_000L)
        historyRepository.sendHistory(listOf(h1))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.events.test {
            viewModel.onDeleteEntry(h1)
            assertEquals(HistoryEvent.ShowDeletedUndo, awaitItem())
            assertEquals(emptyList(), assertIs<HistoryUiState.Ready>(viewModel.uiState.value).entries)

            viewModel.onUndoDelete()
            assertEquals(listOf("1"), assertIs<HistoryUiState.Ready>(viewModel.uiState.value).entries.map { it.id })

            viewModel.onClearAll()
            assertEquals(HistoryEvent.ShowCleared, awaitItem())
            assertEquals(emptyList(), assertIs<HistoryUiState.Ready>(viewModel.uiState.value).entries)
        }
    }
}
