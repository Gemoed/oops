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
package com.common.lore.feature.history.impl

import app.cash.turbine.test
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.data.test.repository.TestHistoryRepository
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.VisitedPageEvent
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.testing.util.TestDispatcherRule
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
    private lateinit var controller: FakeHistoryBrowserController
    private lateinit var viewModel: HistoryViewModel

    @Before
    fun setup() {
        historyRepository = TestHistoryRepository()
        controller = FakeHistoryBrowserController()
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

internal class FakeHistoryBrowserController : BrowserController {
    val openedUrls = mutableListOf<String>()

    override val activeProgressState: StateFlow<ActiveTabProgressState> =
        MutableStateFlow(ActiveTabProgressState())
    override val activeNavigationState: StateFlow<ActiveTabNavigationState> =
        MutableStateFlow(ActiveTabNavigationState())
    override val surfaceHost: BrowserSurfaceHost = object : BrowserSurfaceHost {
        override fun attachView(view: android.view.View, selectedTabId: String?) = Unit
    }
    override val tabsState: StateFlow<BrowserTabsSnapshot> = MutableStateFlow(BrowserTabsSnapshot())
    override val persistedSnapshot: Flow<List<PersistedTab>> = emptyFlow()
    override val visitedPages: Flow<VisitedPageEvent> = emptyFlow()
    override val interactionRequest: StateFlow<BrowserInteractionRequest?> = MutableStateFlow(null)
    override val externalUriEvents: Flow<BrowserExternalUriEvent> = emptyFlow()
    override val userMessages: Flow<String> = emptyFlow()

    override fun openUrlInActiveOrNewTab(url: String) {
        openedUrls += url
    }

    override fun loadUrl(url: String) = Unit
    override fun reload() = Unit
    override fun stopLoading() = Unit
    override fun goBack() = Unit
    override fun goForward() = Unit
    override fun exitFullscreen() = Unit
    override fun setDesktopMode(enabled: Boolean) = Unit
    override suspend fun processBackPressed(): Boolean = false
    override fun openNewTab(url: String?, parentTabId: String?, select: Boolean, isPrivate: Boolean): String = "t"
    override fun selectTab(tabId: String) = Unit
    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean = false
    override fun closeTabs(tabIds: Set<String>): Int = 0
    override fun undoCloseTabs(): Boolean = false
    override fun purgeExpiredTabs(tabIds: Set<String>) = Unit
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
