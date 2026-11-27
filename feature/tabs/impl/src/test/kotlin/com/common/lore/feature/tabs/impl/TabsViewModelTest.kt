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
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.domain.TabLifecyclePolicy
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.model.browser.VisitedPageEvent
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.testing.util.TestDispatcherRule
import com.common.lore.feature.tabs.impl.components.TabBrowsingMode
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TabsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var controller: FakeTabsBrowserController
    private lateinit var userDataRepository: TestUserDataRepository
    private lateinit var viewModel: TabsViewModel

    @Before
    fun setup() {
        controller = FakeTabsBrowserController()
        userDataRepository = TestUserDataRepository()
        viewModel = TabsViewModel(
            controller = controller,
            getPartitionedTabs = GetPartitionedTabsUseCase(),
            userDataRepository = userDataRepository,
        )
    }

    @Test
    fun `uiState partitions active and archived tabs and purges 30 day expired tabs`() = runTest {
        val now = System.currentTimeMillis()
        controller.tabs.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "active",
                    url = "https://active.test",
                    createdAtEpochMs = now - 60_000L,
                    lastAccessedAtEpochMs = now - 60_000L,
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
            selectedTabId = "active",
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(listOf(setOf("expired")), controller.purgedBatches)
        val ready = assertIs<TabsUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("active"), ready.activeTabs.map { it.id })
        assertEquals(listOf("archived"), ready.archivedTabs.map { it.id })
        assertEquals("active", ready.selectedTabId)
        assertFalse(ready.isArchivedExpanded)
    }

    @Test
    fun `onNewTabClick and onTabClick open or select tab and dismiss sheet`() = runTest {
        viewModel.events.test {
            viewModel.onNewTabClick()
            assertEquals(1, controller.newTabCallCount)
            assertEquals(TabsEvent.DismissSheet, awaitItem())

            viewModel.onTabClick("t2")
            assertEquals(listOf("t2"), controller.selectedTabCalls)
            assertEquals(TabsEvent.DismissSheet, awaitItem())
        }
    }

    @Test
    fun `onCloseTab emits Undo and dismisses sheet when last active tab is closed`() = runTest {
        val now = System.currentTimeMillis()
        controller.tabs.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "t1",
                    url = "https://one.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
                TabSummary(
                    id = "t2",
                    url = "https://two.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
            ),
            selectedTabId = "t1",
        )

        viewModel.events.test {
            viewModel.onCloseTab("t1")
            assertIs<TabsEvent.ShowUndoSnackbar>(awaitItem())
            expectNoEvents()

            viewModel.onCloseTab("t2")
            assertIs<TabsEvent.ShowUndoSnackbar>(awaitItem())
            assertEquals(TabsEvent.DismissSheet, awaitItem())
        }
    }

    @Test
    fun `archived section toggle, restore, individual close, and clear all with Undo work`() = runTest {
        val now = System.currentTimeMillis()
        val oldTime = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 60_000L
        controller.tabs.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "active",
                    url = "https://active.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
                TabSummary(
                    id = "arch-1",
                    url = "https://a1.test",
                    createdAtEpochMs = oldTime,
                    lastAccessedAtEpochMs = oldTime,
                ),
                TabSummary(
                    id = "arch-2",
                    url = "https://a2.test",
                    createdAtEpochMs = oldTime,
                    lastAccessedAtEpochMs = oldTime,
                ),
                TabSummary(
                    id = "arch-3",
                    url = "https://a3.test",
                    createdAtEpochMs = oldTime,
                    lastAccessedAtEpochMs = oldTime,
                ),
            ),
            selectedTabId = "active",
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onToggleArchivedExpanded()
        assertTrue(assertIs<TabsUiState.Ready>(viewModel.uiState.value).isArchivedExpanded)

        viewModel.events.test {
            viewModel.onRestoreArchivedTab("arch-1")
            assertEquals(listOf("arch-1"), controller.selectedTabCalls)
            assertEquals(TabsEvent.DismissSheet, awaitItem())

            viewModel.onCloseArchivedTab("arch-2")
            assertIs<TabsEvent.ShowUndoSnackbar>(awaitItem())

            viewModel.onClearAllArchivedTabs()
            val clearEvent = assertIs<TabsEvent.ShowUndoSnackbar>(awaitItem())
            assertTrue(clearEvent.message.contains("2") || clearEvent.message.contains("1"))

            viewModel.onUndoClose()
            assertEquals(1, controller.undoCallCount)
        }
    }

    @Test
    fun `private mode toggle separates private tabs and creates private new tabs`() = runTest {
        val now = System.currentTimeMillis()
        controller.tabs.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "n1",
                    url = "https://normal.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
                TabSummary(
                    id = "p1",
                    url = "https://private.test",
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

        val normalState = assertIs<TabsUiState.Ready>(viewModel.uiState.value)
        assertEquals(TabBrowsingMode.NORMAL, normalState.selectedMode)
        assertEquals(listOf("n1"), normalState.activeTabs.map { it.id })
        assertEquals(listOf("p1"), normalState.privateTabs.map { it.id })

        viewModel.onSelectMode(TabBrowsingMode.PRIVATE)
        assertEquals(TabBrowsingMode.PRIVATE, assertIs<TabsUiState.Ready>(viewModel.uiState.value).selectedMode)

        viewModel.events.test {
            viewModel.onNewTabClick()
            assertEquals(TabsEvent.DismissSheet, awaitItem())
        }
        assertTrue(controller.tabs.value.tabs.last().isPrivate)
    }

    @Test
    fun `autoArchiveDuration preference updates archived partitioning`() = runTest {
        val now = System.currentTimeMillis()
        controller.tabs.value = BrowserTabsSnapshot(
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

        assertEquals(listOf("active", "15h"), assertIs<TabsUiState.Ready>(viewModel.uiState.value).activeTabs.map { it.id })

        userDataRepository.setAutoArchiveDuration(AutoArchiveDuration.HOURS_12)
        val updated = assertIs<TabsUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("active"), updated.activeTabs.map { it.id })
        assertEquals(listOf("15h"), updated.archivedTabs.map { it.id })
    }

    @Test
    fun `onToggleViewMode flips between stacked card and grid modes`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertFalse(assertIs<TabsUiState.Ready>(viewModel.uiState.value).isGridView)
        viewModel.onToggleViewMode()
        assertTrue(assertIs<TabsUiState.Ready>(viewModel.uiState.value).isGridView)
        viewModel.onToggleViewMode()
        assertFalse(assertIs<TabsUiState.Ready>(viewModel.uiState.value).isGridView)
    }

    @Test
    fun `onClearAllTabsInMode closes active normal tabs with undo or private tabs without undo`() = runTest {
        val now = System.currentTimeMillis()
        controller.tabs.value = BrowserTabsSnapshot(
            tabs = listOf(
                TabSummary(
                    id = "n1",
                    url = "https://one.test",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
                TabSummary(
                    id = "n2",
                    url = "https://two.test",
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
            viewModel.onClearAllTabsInMode()
            val snack = assertIs<TabsEvent.ShowUndoSnackbar>(awaitItem())
            assertTrue(snack.message.contains("2"))
            assertTrue(assertIs<TabsUiState.Ready>(viewModel.uiState.value).activeTabs.isEmpty())
            assertEquals(1, assertIs<TabsUiState.Ready>(viewModel.uiState.value).privateTabs.size)

            viewModel.onSelectMode(TabBrowsingMode.PRIVATE)
            viewModel.onClearAllTabsInMode()
            expectNoEvents()
            assertTrue(assertIs<TabsUiState.Ready>(viewModel.uiState.value).privateTabs.isEmpty())
        }
    }

    private class FakeTabsBrowserController : BrowserController {
        val tabs = MutableStateFlow(BrowserTabsSnapshot())
        override val tabsState: StateFlow<BrowserTabsSnapshot> = tabs.asStateFlow()

        private val _sessionState = MutableStateFlow(BrowserSessionState())
        override val sessionState: StateFlow<BrowserSessionState> = _sessionState.asStateFlow()

        private val _persistedSnapshot = MutableSharedFlow<List<PersistedTab>>()
        override val persistedSnapshot: Flow<List<PersistedTab>> = _persistedSnapshot.asSharedFlow()

        private val _visitedPages = MutableSharedFlow<VisitedPageEvent>()
        override val visitedPages: Flow<VisitedPageEvent> = _visitedPages.asSharedFlow()

        private val _interactionRequest = MutableStateFlow<BrowserInteractionRequest?>(null)
        override val interactionRequest: StateFlow<BrowserInteractionRequest?> = _interactionRequest.asStateFlow()

        private val _externalUriEvents = MutableSharedFlow<BrowserExternalUriEvent>()
        override val externalUriEvents: Flow<BrowserExternalUriEvent> = _externalUriEvents.asSharedFlow()

        private val _userMessages = MutableSharedFlow<String>()
        override val userMessages: Flow<String> = _userMessages.asSharedFlow()

        var newTabCallCount = 0
        val selectedTabCalls = mutableListOf<String>()
        val purgedBatches = mutableListOf<Set<String>>()
        var undoCallCount = 0

        override fun openNewTab(
            url: String?,
            parentTabId: String?,
            select: Boolean,
            isPrivate: Boolean,
        ): String {
            newTabCallCount++
            val now = System.currentTimeMillis()
            val id = "new-$newTabCallCount"
            tabs.value = tabs.value.copy(
                tabs = tabs.value.tabs + TabSummary(
                    id = id,
                    url = url.orEmpty(),
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                    isPrivate = isPrivate,
                ),
                selectedTabId = if (select) id else tabs.value.selectedTabId,
            )
            return id
        }

        override fun openUrlInActiveOrNewTab(url: String) = Unit
        override fun setTrackingProtectionLevel(level: TrackingProtectionLevel) = Unit
        override fun setHttpsOnlyMode(mode: com.common.lore.core.model.data.HttpsOnlyMode) = Unit
        override fun setDohSettings(
            level: com.common.lore.core.model.data.DohProtectionLevel,
            providerUri: String,
        ) = Unit
        override fun setGlobalPrivacyControlEnabled(enabled: Boolean) = Unit
        override fun setSitePermissionSettings(
            settings: com.common.lore.core.model.data.SitePermissionSettings,
        ) = Unit
        override fun allowHttpsOnlyBypassAndReload() = Unit
        override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> = Result.success(Unit)
        override fun startFindInPage() = Unit
        override fun findInPage(query: String) = Unit
        override fun findNextInPage(forward: Boolean) = Unit
        override fun clearFindInPage() = Unit

        override fun selectTab(tabId: String) {
            selectedTabCalls += tabId
        }

        override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean {
            val current = tabs.value.tabs
            if (current.none { it.id == tabId }) return false
            val remaining = current.filterNot { it.id == tabId }
            tabs.value = BrowserTabsSnapshot(
                tabs = remaining,
                selectedTabId = if (tabs.value.selectedTabId == tabId) remaining.firstOrNull()?.id else tabs.value.selectedTabId,
            )
            return true
        }

        override fun closeTabs(tabIds: Set<String>): Int {
            val before = tabs.value.tabs.size
            val remaining = tabs.value.tabs.filterNot { it.id in tabIds }
            tabs.value = tabs.value.copy(tabs = remaining)
            return before - remaining.size
        }

        override fun undoCloseTabs(): Boolean {
            undoCallCount++
            return true
        }

        override fun purgeExpiredTabs(tabIds: Set<String>) {
            purgedBatches += tabIds
            tabs.value = tabs.value.copy(tabs = tabs.value.tabs.filterNot { it.id in tabIds })
        }

        override fun loadUrl(url: String) = Unit
        override fun reload() = Unit
        override fun stopLoading() = Unit
        override fun goBack() = Unit
        override fun goForward() = Unit
        override fun exitFullscreen() = Unit
        override fun setDesktopMode(enabled: Boolean) = Unit
        override suspend fun processBackPressed(): Boolean = false
        override fun trimMemory(level: Int) = Unit
        override fun flushActiveSessionState() = Unit
        override fun captureActiveThumbnail() = Unit
        override fun restorePersistedSnapshot(tabs: List<PersistedTab>) = Unit
        override fun currentPersistedSnapshot(): List<PersistedTab> = emptyList()
        override fun dismissScriptPrompt(requestId: String) = Unit
        override fun confirmScriptDialog(requestId: String, accepted: Boolean) = Unit
        override fun submitScriptPrompt(requestId: String, value: String?) = Unit
        override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = Unit
        override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = Unit
        override fun resolveSitePermission(requestId: String, allow: Boolean) = Unit
        override fun resolveDownload(requestId: String, confirmed: Boolean) = Unit
    }
}
