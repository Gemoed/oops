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
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.domain.TabLifecyclePolicy
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.model.browser.VisitedPageEvent
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.HttpsOnlyMode
import com.common.lore.core.model.data.SitePermissionSettings
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.testing.util.TestDispatcherRule
import com.google.common.truth.Truth.assertThat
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

class ArchivedTabsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var controller: FakeArchivedBrowserController
    private lateinit var userDataRepository: TestUserDataRepository

    @Before
    fun setup() {
        controller = FakeArchivedBrowserController()
        userDataRepository = TestUserDataRepository()
    }

    @Test
    fun `partitions archived tabs and excludes active tabs`() = runTest {
        val now = System.currentTimeMillis()
        userDataRepository.setAutoArchiveDuration(AutoArchiveDuration.HOURS_24)
        controller.tabs.value = BrowserTabsSnapshot(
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
        controller.tabs.value = BrowserTabsSnapshot(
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

        assertThat(controller.tabs.value.selectedTabId).isEqualTo("archived-1")
        val updatedState = viewModel.uiState.value as ArchivedTabsUiState.Success
        assertThat(updatedState.archivedTabs).isEmpty()
    }

    @Test
    fun `delete single and clear all remove archived tabs without removing active tabs`() = runTest {
        val now = System.currentTimeMillis()
        userDataRepository.setAutoArchiveDuration(AutoArchiveDuration.HOURS_24)
        controller.tabs.value = BrowserTabsSnapshot(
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
        assertThat(controller.tabs.value.tabs.map { it.id }).containsExactly("active")
    }
}

private class FakeArchivedBrowserController : BrowserController {
    val tabs = MutableStateFlow(BrowserTabsSnapshot())
    override val tabsState: StateFlow<BrowserTabsSnapshot> = tabs.asStateFlow()
    override val activeProgressState: StateFlow<ActiveTabProgressState> = MutableStateFlow(ActiveTabProgressState())
    override val activeNavigationState: StateFlow<ActiveTabNavigationState> = MutableStateFlow(ActiveTabNavigationState())
    override val surfaceHost: BrowserSurfaceHost = object : BrowserSurfaceHost {
        override fun attachView(view: android.view.View, selectedTabId: String?) = Unit
    }
    override val persistedSnapshot: Flow<List<PersistedTab>> = MutableSharedFlow<List<PersistedTab>>().asSharedFlow()
    override val visitedPages: Flow<VisitedPageEvent> = MutableSharedFlow<VisitedPageEvent>().asSharedFlow()
    override val interactionRequest: StateFlow<BrowserInteractionRequest?> = MutableStateFlow(null)
    override val externalUriEvents: Flow<BrowserExternalUriEvent> =
        MutableSharedFlow<BrowserExternalUriEvent>().asSharedFlow()
    override val userMessages: Flow<String> = MutableSharedFlow<String>().asSharedFlow()

    override fun openNewTab(
        url: String?,
        parentTabId: String?,
        select: Boolean,
        isPrivate: Boolean,
    ): String = "unused"

    override fun openUrlInActiveOrNewTab(url: String) = Unit
    override fun setTrackingProtectionLevel(level: TrackingProtectionLevel) = Unit
    override fun setHttpsOnlyMode(mode: HttpsOnlyMode) = Unit
    override fun setDohSettings(level: DohProtectionLevel, providerUri: String) = Unit
    override fun setGlobalPrivacyControlEnabled(enabled: Boolean) = Unit
    override fun setSitePermissionSettings(settings: SitePermissionSettings) = Unit
    override fun allowHttpsOnlyBypassAndReload() = Unit
    override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> = Result.success(Unit)
    override fun startFindInPage() = Unit
    override fun findInPage(query: String) = Unit
    override fun findNextInPage(forward: Boolean) = Unit
    override fun clearFindInPage() = Unit

    override fun selectTab(tabId: String) {
        val now = System.currentTimeMillis()
        tabs.value = tabs.value.copy(
            tabs = tabs.value.tabs.map { tab ->
                if (tab.id == tabId) tab.copy(lastAccessedAtEpochMs = now) else tab
            },
            selectedTabId = tabId,
        )
    }

    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean = closeTabs(setOf(tabId)) > 0

    override fun closeTabs(tabIds: Set<String>): Int {
        val current = tabs.value.tabs
        val remaining = current.filterNot { it.id in tabIds }
        tabs.value = tabs.value.copy(tabs = remaining)
        return current.size - remaining.size
    }

    override fun undoCloseTabs(): Boolean = false
    override fun purgeExpiredTabs(tabIds: Set<String>) = Unit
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
