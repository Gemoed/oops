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
package com.common.lore.core.domain

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.test.repository.TestHistoryRepository
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.VisitedPageEvent
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.TrackingProtectionLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClearBrowsingDataUseCaseTest {

    @Test
    fun `clearing history only calls history repository without engine storage clear`() = runTest {
        val historyRepository = TestHistoryRepository()
        historyRepository.recordVisit("https://example.org", "Example", 1_700_000_000_000L)
        val controller = FakeClearBrowserController()
        val useCase = ClearBrowsingDataUseCase(historyRepository, controller)

        val result = useCase(setOf(BrowsingDataCategory.HISTORY))

        assertTrue(result.isSuccess)
        assertEquals(1, historyRepository.clearAllCallCount)
        assertTrue(controller.clearedBatches.isEmpty())
    }

    @Test
    fun `clearing engine categories dispatches non-history categories to browser controller`() = runTest {
        val historyRepository = TestHistoryRepository()
        val controller = FakeClearBrowserController()
        val useCase = ClearBrowsingDataUseCase(historyRepository, controller)

        val result = useCase(
            setOf(
                BrowsingDataCategory.OPEN_TABS,
                BrowsingDataCategory.HISTORY,
                BrowsingDataCategory.COOKIES_AND_SITE_DATA,
                BrowsingDataCategory.CACHE,
                BrowsingDataCategory.SITE_PERMISSIONS,
            ),
        )

        assertTrue(result.isSuccess)
        assertEquals(1, historyRepository.clearAllCallCount)
        assertEquals(
            listOf(
                setOf(
                    BrowsingDataCategory.COOKIES_AND_SITE_DATA,
                    BrowsingDataCategory.CACHE,
                    BrowsingDataCategory.SITE_PERMISSIONS,
                ),
            ),
            controller.clearedBatches,
        )
    }

    @Test
    fun `engine failure propagates as Result failure`() = runTest {
        val historyRepository = TestHistoryRepository()
        val controller = FakeClearBrowserController(
            engineResult = Result.failure(IllegalStateException("Engine failed")),
        )
        val useCase = ClearBrowsingDataUseCase(historyRepository, controller)

        val result = useCase(setOf(BrowsingDataCategory.CACHE))

        assertTrue(result.isFailure)
    }

    @Test
    fun `clearing open tabs closes all current tabs without engine storage clear`() = runTest {
        val historyRepository = TestHistoryRepository()
        val controller = FakeClearBrowserController(
            initialTabs = listOf(
                com.common.lore.core.model.browser.TabSummary(
                    id = "t1",
                    url = "https://example.org",
                    title = "Example",
                    createdAtEpochMs = 1L,
                    lastAccessedAtEpochMs = 1L,
                ),
                com.common.lore.core.model.browser.TabSummary(
                    id = "t2",
                    url = "https://example.com",
                    title = "Example 2",
                    createdAtEpochMs = 2L,
                    lastAccessedAtEpochMs = 2L,
                ),
            ),
        )
        val useCase = ClearBrowsingDataUseCase(historyRepository, controller)

        val result = useCase(setOf(BrowsingDataCategory.OPEN_TABS))

        assertTrue(result.isSuccess)
        assertEquals(listOf(setOf("t1", "t2")), controller.closedTabBatches)
        assertTrue(controller.clearedBatches.isEmpty())
    }

    private class FakeClearBrowserController(
        private val engineResult: Result<Unit> = Result.success(Unit),
        initialTabs: List<com.common.lore.core.model.browser.TabSummary> = emptyList(),
    ) : BrowserController {
        val clearedBatches = mutableListOf<Set<BrowsingDataCategory>>()
        val closedTabBatches = mutableListOf<Set<String>>()

        override val sessionState: StateFlow<BrowserSessionState> = MutableStateFlow(BrowserSessionState())
        override val tabsState: StateFlow<BrowserTabsSnapshot> = MutableStateFlow(
            BrowserTabsSnapshot(tabs = initialTabs),
        )
        override val persistedSnapshot: Flow<List<PersistedTab>> = emptyFlow()
        override val visitedPages: Flow<VisitedPageEvent> = emptyFlow()
        override val interactionRequest: StateFlow<BrowserInteractionRequest?> = MutableStateFlow(null)
        override val externalUriEvents: Flow<BrowserExternalUriEvent> = emptyFlow()
        override val userMessages: Flow<String> = emptyFlow()

        override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> {
            clearedBatches += categories
            return engineResult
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
        override fun openUrlInActiveOrNewTab(url: String) = Unit
        override fun selectTab(tabId: String) = Unit
        override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean = false
        override fun closeTabs(tabIds: Set<String>): Int {
            closedTabBatches += tabIds
            return tabIds.size
        }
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
}
