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
package com.common.oops.feature.settings.impl.privacy

import app.cash.turbine.test
import com.common.oops.core.data.test.repository.TestHistoryRepository
import com.common.oops.core.domain.ClearBrowsingDataUseCase
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.testing.domain.TestBrowsingDataCleanupPort
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClearBrowsingDataViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private class Fixture {
        val historyRepository = TestHistoryRepository()
        val cleanupPort = TestBrowsingDataCleanupPort()
        val viewModel = ClearBrowsingDataViewModel(
            clearBrowsingData = ClearBrowsingDataUseCase(historyRepository, cleanupPort),
        )
    }

    @Test
    fun `initial selection includes all categories and toggling updates live state`() = runTest {
        val fixture = Fixture()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            fixture.viewModel.uiState.collect()
        }

        assertEquals(
            BrowsingDataCategory.entries.toSet(),
            fixture.viewModel.uiState.value.selectedCategories,
        )

        fixture.viewModel.onToggleCategory(BrowsingDataCategory.CACHE)
        assertFalse(
            BrowsingDataCategory.CACHE in fixture.viewModel.uiState.value.selectedCategories,
        )

        fixture.viewModel.onToggleCategory(BrowsingDataCategory.CACHE)
        assertTrue(
            BrowsingDataCategory.CACHE in fixture.viewModel.uiState.value.selectedCategories,
        )
    }

    @Test
    fun `zero selection blocks opening dialog and confirming clear`() = runTest {
        val fixture = Fixture()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            fixture.viewModel.uiState.collect()
        }

        BrowsingDataCategory.entries.forEach(fixture.viewModel::onToggleCategory)
        assertTrue(fixture.viewModel.uiState.value.selectedCategories.isEmpty())

        fixture.viewModel.onOpenClearDataDialog()
        assertFalse(fixture.viewModel.uiState.value.isClearDataDialogOpen)

        fixture.viewModel.onConfirmClearData()
        assertFalse(fixture.viewModel.uiState.value.isClearingData)
        assertFalse(fixture.viewModel.uiState.value.isClearDataDialogOpen)
        assertEquals(0, fixture.historyRepository.clearAllCallCount)
        assertTrue(fixture.cleanupPort.clearedBatches.isEmpty())
    }

    @Test
    fun `clear browsing data clears only selected categories and emits result event`() = runTest {
        val fixture = Fixture()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            fixture.viewModel.uiState.collect()
        }

        fixture.viewModel.events.test {
            BrowsingDataCategory.entries
                .filterNot { it == BrowsingDataCategory.HISTORY || it == BrowsingDataCategory.CACHE }
                .forEach(fixture.viewModel::onToggleCategory)

            fixture.viewModel.onOpenClearDataDialog()
            assertTrue(fixture.viewModel.uiState.value.isClearDataDialogOpen)

            fixture.viewModel.onConfirmClearData()
            assertEquals(ClearBrowsingDataEvent.ShowClearDataResult(success = true), awaitItem())
            assertFalse(fixture.viewModel.uiState.value.isClearDataDialogOpen)
            assertEquals(
                setOf(BrowsingDataCategory.HISTORY, BrowsingDataCategory.CACHE),
                fixture.viewModel.uiState.value.selectedCategories,
            )
            assertEquals(1, fixture.historyRepository.clearAllCallCount)
            assertEquals(listOf(setOf(BrowsingDataCategory.CACHE)), fixture.cleanupPort.clearedBatches)
        }
    }

    @Test
    fun `dismissing dialog leaves selection and data unchanged`() = runTest {
        val fixture = Fixture()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            fixture.viewModel.uiState.collect()
        }

        fixture.viewModel.onToggleCategory(BrowsingDataCategory.OPEN_TABS)
        val selectionBeforeDismiss = fixture.viewModel.uiState.value.selectedCategories

        fixture.viewModel.onOpenClearDataDialog()
        assertTrue(fixture.viewModel.uiState.value.isClearDataDialogOpen)

        fixture.viewModel.onDismissClearDataDialog()
        assertFalse(fixture.viewModel.uiState.value.isClearDataDialogOpen)
        assertEquals(selectionBeforeDismiss, fixture.viewModel.uiState.value.selectedCategories)
        assertEquals(0, fixture.historyRepository.clearAllCallCount)
        assertTrue(fixture.cleanupPort.clearedBatches.isEmpty())
    }
}
