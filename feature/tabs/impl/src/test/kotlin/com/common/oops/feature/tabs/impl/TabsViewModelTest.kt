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
package com.common.oops.feature.tabs.impl

import app.cash.turbine.test
import com.common.oops.core.browser.BrowserSurfaceHost
import com.common.oops.core.browser.testing.FakeBrowserController
import com.common.oops.core.data.test.repository.TestUserDataRepository
import com.common.oops.core.domain.GetPartitionedTabsUseCase
import com.common.oops.core.domain.TabLifecyclePolicy
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.model.browser.BrowserExternalUriEvent
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.model.browser.VisitedPageEvent
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TabsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var controller: FakeBrowserController
    private lateinit var userDataRepository: TestUserDataRepository
    private lateinit var viewModel: TabsViewModel

    @Before
    fun setup() {
        controller = FakeBrowserController()
        userDataRepository = TestUserDataRepository()
        viewModel = TabsViewModel(
            controller = controller,
            getPartitionedTabs = GetPartitionedTabsUseCase(),
            userDataRepository = userDataRepository,
        )
    }

    @Test
    fun `uiState combines normal and private tabs with active tab rightmost and purges 30 day expired tabs`() = runTest {
        val now = System.currentTimeMillis()
        controller.mutableTabsState.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "n1",
                    url = "https://one.test",
                    createdAtEpochMs = now - 60_000L,
                    lastAccessedAtEpochMs = now - 60_000L,
                ),
                TabSummary(
                    id = "p1",
                    url = "https://private.test",
                    createdAtEpochMs = now - 30_000L,
                    lastAccessedAtEpochMs = now - 30_000L,
                    isPrivate = true,
                ),
                TabSummary(
                    id = "n2",
                    url = "https://two.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
                TabSummary(
                    id = "archived",
                    url = "https://archived.test",
                    createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 10_000L,
                    lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 10_000L,
                ),
                TabSummary(
                    id = "expired",
                    url = "https://expired.test",
                    createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS - 10_000L,
                    lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS - 10_000L,
                ),
            ),
            selectedTabId = "n1",
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(listOf(setOf("expired")), controller.purgedBatches)
        val ready = assertIs<TabsUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("p1", "n2", "n1"), ready.tabs.map { it.id })
        assertEquals("n1", ready.selectedTabId)

        // Updating an unrelated display setting or re-collecting uiState must not re-purge the same batch
        userDataRepository.setAutoArchiveDuration(AutoArchiveDuration.DAYS_7)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(setOf("expired")), controller.purgedBatches)
    }

    @Test
    fun `switching selectedTabId moves newly active tab to rightmost slot`() = runTest {
        val now = System.currentTimeMillis()
        controller.mutableTabsState.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(id = "t1", url = "https://one.test", createdAtEpochMs = now, lastAccessedAtEpochMs = now),
                TabSummary(id = "t2", url = "https://two.test", createdAtEpochMs = now, lastAccessedAtEpochMs = now),
                TabSummary(id = "t3", url = "https://three.test", createdAtEpochMs = now, lastAccessedAtEpochMs = now),
            ),
            selectedTabId = "t2",
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val initialReady = assertIs<TabsUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("t1", "t3", "t2"), initialReady.tabs.map { it.id })

        controller.mutableTabsState.value = controller.mutableTabsState.value.copy(selectedTabId = "t1")
        val updatedReady = assertIs<TabsUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("t2", "t3", "t1"), updatedReady.tabs.map { it.id })
    }

    @Test
    fun `onTabClick selects tab and dismisses sheet`() = runTest {
        viewModel.events.test {
            viewModel.onTabClick("t2")
            assertEquals(listOf("t2"), controller.selectedTabCalls)
            assertEquals(TabsEvent.DismissSheet, awaitItem())
        }
    }

    @Test
    fun `onCloseTab emits Undo for normal tab and dismisses sheet when last open tab is closed`() = runTest {
        val now = System.currentTimeMillis()
        controller.mutableTabsState.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "t1",
                    url = "https://one.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
                TabSummary(
                    id = "p1",
                    url = "https://priv.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                    isPrivate = true,
                ),
            ),
            selectedTabId = "t1",
        )

        viewModel.events.test {
            viewModel.onCloseTab("t1")
            assertIs<TabsEvent.ShowUndoSnackbar>(awaitItem())
            expectNoEvents()

            viewModel.onCloseTab("p1")
            assertEquals(TabsEvent.DismissSheet, awaitItem())
        }
    }

    @Test
    fun `onClearAllTabs closes all open normal and private tabs atomically and dismisses sheet`() = runTest {
        val now = System.currentTimeMillis()
        controller.mutableTabsState.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "n1",
                    url = "https://one.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
                TabSummary(
                    id = "p1",
                    url = "https://priv.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                    isPrivate = true,
                ),
            ),
            selectedTabId = "n1",
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.events.test {
            viewModel.onClearAllTabs()
            assertEquals(TabsEvent.DismissSheet, awaitItem())
        }
        val ready = assertIs<TabsUiState.Ready>(viewModel.uiState.value)
        assertTrue(ready.tabs.isEmpty())
    }

    @Test
    fun `autoArchiveDuration preference excludes archived tabs from carousel`() = runTest {
        val now = System.currentTimeMillis()
        controller.mutableTabsState.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "active",
                    url = "https://active.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
                TabSummary(
                    id = "15h",
                    url = "https://fifteen.test",
                    createdAtEpochMs = now - 15L * 3_600_000L,
                    lastAccessedAtEpochMs = now - 15L * 3_600_000L,
                ),
            ),
            selectedTabId = "active",
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(
            listOf("15h", "active"),
            assertIs<TabsUiState.Ready>(viewModel.uiState.value).tabs.map { it.id },
        )

        userDataRepository.setAutoArchiveDuration(AutoArchiveDuration.HOURS_12)
        val updated = assertIs<TabsUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("active"), updated.tabs.map { it.id })
    }
}
