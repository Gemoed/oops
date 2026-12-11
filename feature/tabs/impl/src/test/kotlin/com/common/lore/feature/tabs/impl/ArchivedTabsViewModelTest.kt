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
package com.common.lore.feature.tabs.impl

import app.cash.turbine.test
import com.common.lore.core.browser.testing.FakeBrowserController
import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.domain.TabLifecyclePolicy
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.testing.util.TestDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ArchivedTabsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var controller: FakeBrowserController
    private lateinit var userDataRepository: TestUserDataRepository

    @Before
    fun setup() {
        controller = FakeBrowserController()
        userDataRepository = TestUserDataRepository()
    }

    @Test
    fun `partitions archived tabs and excludes active tabs`() = runTest {
        val now = System.currentTimeMillis()
        userDataRepository.setAutoArchiveDuration(AutoArchiveDuration.HOURS_24)
        controller.mutableTabsState.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "active",
                    url = "https://active.test",
                    createdAtEpochMs = now - 1_000L,
                    lastAccessedAtEpochMs = now - 1_000L,
                ),
                TabSummary(
                    id = "archived-1",
                    url = "https://archived1.test",
                    createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 10_000L,
                    lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 10_000L,
                ),
            ),
            selectedTabId = "active",
        )

        val viewModel = ArchivedTabsViewModel(
            browserController = controller,
            userDataRepository = userDataRepository,
            getPartitionedTabs = GetPartitionedTabsUseCase(),
            defaultDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val state = viewModel.uiState.value as ArchivedTabsUiState.Success
        assertThat(state.archivedTabs.map { it.id }).containsExactly("archived-1")
    }

    @Test
    fun `restoring archived tab selects tab updates access time and emits OpenRestoredTab`() = runTest {
        val now = System.currentTimeMillis()
        userDataRepository.setAutoArchiveDuration(AutoArchiveDuration.HOURS_24)
        controller.mutableTabsState.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "active",
                    url = "https://active.test",
                    createdAtEpochMs = now - 1_000L,
                    lastAccessedAtEpochMs = now - 1_000L,
                ),
                TabSummary(
                    id = "archived-1",
                    url = "https://archived1.test",
                    createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 10_000L,
                    lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 10_000L,
                ),
            ),
            selectedTabId = "active",
        )

        val viewModel = ArchivedTabsViewModel(
            browserController = controller,
            userDataRepository = userDataRepository,
            getPartitionedTabs = GetPartitionedTabsUseCase(),
            defaultDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.events.test {
            viewModel.onRestoreArchivedTab("archived-1")
            assertThat(awaitItem()).isEqualTo(ArchivedTabsEvent.OpenRestoredTab)
        }

        assertThat(controller.mutableTabsState.value.selectedTabId).isEqualTo("archived-1")
        val updatedState = viewModel.uiState.value as ArchivedTabsUiState.Success
        assertThat(updatedState.archivedTabs).isEmpty()
    }

    @Test
    fun `delete single and clear all remove archived tabs without removing active tabs`() = runTest {
        val now = System.currentTimeMillis()
        userDataRepository.setAutoArchiveDuration(AutoArchiveDuration.HOURS_24)
        controller.mutableTabsState.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "active",
                    url = "https://active.test",
                    createdAtEpochMs = now - 1_000L,
                    lastAccessedAtEpochMs = now - 1_000L,
                ),
                TabSummary(
                    id = "archived-1",
                    url = "https://archived1.test",
                    createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 10_000L,
                    lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 10_000L,
                ),
                TabSummary(
                    id = "archived-2",
                    url = "https://archived2.test",
                    createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 20_000L,
                    lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 20_000L,
                ),
            ),
            selectedTabId = "active",
        )

        val viewModel = ArchivedTabsViewModel(
            browserController = controller,
            userDataRepository = userDataRepository,
            getPartitionedTabs = GetPartitionedTabsUseCase(),
            defaultDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onDeleteArchivedTab("archived-1")
        assertThat((viewModel.uiState.value as ArchivedTabsUiState.Success).archivedTabs.map { it.id })
            .containsExactly("archived-2")

        viewModel.onClearArchive()
        assertThat((viewModel.uiState.value as ArchivedTabsUiState.Success).archivedTabs).isEmpty()
        assertThat(controller.mutableTabsState.value.tabs.map { it.id }).containsExactly("active")
    }
}
