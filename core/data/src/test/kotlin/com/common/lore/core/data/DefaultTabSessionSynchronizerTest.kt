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
package com.common.lore.core.data

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.browser.DefaultTabSessionSynchronizer
import com.common.lore.core.data.repository.TabRepository
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.VisitedPageEvent
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.TrackingProtectionLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultTabSessionSynchronizerTest {

    @Test
    fun `ensureRestored hydrates non-expired tabs and deletes 30 day expired tabs`() = runTest {
        val now = 10_000_000_000L
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repository = FakeTabRepository(
            initial = listOf(
                PersistedTab(
                    id = "live",
                    orderIndex = 0,
                    url = "https://live.test",
                    createdAtEpochMs = now - 10_000L,
                    lastAccessedAtEpochMs = now - 10_000L,
                    isSelected = true,
                ),
                PersistedTab(
                    id = "expired",
                    orderIndex = 1,
                    url = "https://expired.test",
                    createdAtEpochMs = now - 3_000_000_000L,
                    lastAccessedAtEpochMs = now - 3_000_000_000L,
                    isSelected = false,
                ),
            ),
        )
        val controller = FakeSyncBrowserController()
        val synchronizer = DefaultTabSessionSynchronizer(
            browserController = controller,
            tabRepository = repository,
            userDataRepository = null,
            historyRepository = null,
            appScope = backgroundScope,
            ioDispatcher = dispatcher,
            autoSaveDebounceMs = 500L,
            clock = { now },
        )

        synchronizer.ensureRestored()

        assertTrue(synchronizer.isRestored.value)
        assertEquals(listOf("live"), controller.restoredTabs.map { it.id })
        assertEquals(listOf(setOf("expired")), repository.deletedBatches)
    }

    @Test
    fun `ensureRestored prewarms top two bottom-bar preview tabs concurrently with snapshot restoration`() = runTest {
        val now = 10_000_000_000L
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repository = FakeTabRepository(
            initial = listOf(
                PersistedTab(
                    id = "older-bg",
                    orderIndex = 0,
                    url = "https://older.test",
                    thumbnailPath = "/tmp/older.jpg",
                    createdAtEpochMs = now - 20_000L,
                    lastAccessedAtEpochMs = now - 20_000L,
                    isSelected = false,
                ),
                PersistedTab(
                    id = "bg",
                    orderIndex = 1,
                    url = "https://bg.test",
                    thumbnailPath = "/tmp/bg.jpg",
                    createdAtEpochMs = now - 5_000L,
                    lastAccessedAtEpochMs = now - 5_000L,
                    isSelected = false,
                ),
                PersistedTab(
                    id = "sel",
                    orderIndex = 2,
                    url = "https://sel.test",
                    thumbnailPath = "/tmp/sel.jpg",
                    createdAtEpochMs = now - 1_000L,
                    lastAccessedAtEpochMs = now - 1_000L,
                    isSelected = true,
                ),
            ),
        )
        val controller = FakeSyncBrowserController()
        val prewarmed = mutableListOf<Pair<String, String?>>()
        val synchronizer = DefaultTabSessionSynchronizer(
            browserController = controller,
            tabRepository = repository,
            userDataRepository = null,
            historyRepository = null,
            appScope = backgroundScope,
            ioDispatcher = dispatcher,
            autoSaveDebounceMs = 500L,
            clock = { now },
            prewarmThumbnail = { tabId, path -> prewarmed += tabId to path },
        )

        synchronizer.ensureRestored()

        assertTrue(synchronizer.isRestored.value)
        assertEquals(
            setOf("sel" to "/tmp/sel.jpg", "bg" to "/tmp/bg.jpg"),
            prewarmed.toSet(),
        )
        assertEquals(2, prewarmed.size)
        assertEquals(listOf("older-bg", "bg", "sel"), controller.restoredTabs.map { it.id })
    }

    @Test
    fun `startObserving debounces metadata edits and flushes on background`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val repository = FakeTabRepository()
            val controller = FakeSyncBrowserController()
            val synchronizer = DefaultTabSessionSynchronizer(
                browserController = controller,
                tabRepository = repository,
                userDataRepository = null,
                historyRepository = null,
                appScope = scope,
                ioDispatcher = dispatcher,
                autoSaveDebounceMs = 500L,
                clock = { 1_000L },
            )

            synchronizer.startObserving()
            advanceUntilIdle()

            // Structural change (1 tab added) saves immediately (0ms debounce)
            val tab1 = PersistedTab(
                id = "t1",
                orderIndex = 0,
                url = "https://one.test",
                createdAtEpochMs = 1_000L,
                lastAccessedAtEpochMs = 1_000L,
                isSelected = true,
            )
            controller.emitSnapshot(listOf(tab1))
            advanceUntilIdle()
            assertEquals(1, repository.saveCalls.size)

            // Non-structural metadata update waits for debounce window
            val updatedTab1 = tab1.copy(title = "Updated Title", serializedSessionState = "{\"k\":1}")
            controller.emitSnapshot(listOf(updatedTab1))
            advanceTimeBy(200L)
            assertEquals(1, repository.saveCalls.size)

            advanceTimeBy(400L)
            advanceUntilIdle()
            assertEquals(2, repository.saveCalls.size)
            assertEquals("Updated Title", repository.savedTabs.single().title)

            // Background flush saves latest currentPersistedSnapshot immediately
            val flushedTab1 = updatedTab1.copy(serializedSessionState = "{\"k\":2}")
            controller.currentSnapshot = listOf(flushedTab1)
            synchronizer.onAppBackgrounded()
            advanceUntilIdle()

            assertEquals(1, controller.flushCount)
            assertEquals(1, controller.captureThumbnailCount)
            assertEquals("{\"k\":2}", repository.savedTabs.single().serializedSessionState)
        } finally {
            scope.cancel()
        }
    }

    private class FakeTabRepository(
        initial: List<PersistedTab> = emptyList(),
    ) : TabRepository {
        var savedTabs: List<PersistedTab> = initial
        val saveCalls = mutableListOf<List<PersistedTab>>()
        val deletedBatches = mutableListOf<Set<String>>()

        override val tabs: Flow<List<PersistedTab>> = MutableStateFlow(initial)

        override suspend fun loadSnapshot(): List<PersistedTab> = savedTabs

        override suspend fun saveSnapshot(tabs: List<PersistedTab>) {
            savedTabs = tabs
            saveCalls += tabs
        }

        override suspend fun deleteTabs(tabIds: Set<String>) {
            deletedBatches += tabIds
            savedTabs = savedTabs.filterNot { it.id in tabIds }
        }
    }

    private class FakeSyncBrowserController : BrowserController {
        private val _sessionState = MutableStateFlow(BrowserSessionState())
        override val sessionState: StateFlow<BrowserSessionState> = _sessionState.asStateFlow()

        private val _tabsState = MutableStateFlow(BrowserTabsSnapshot())
        override val tabsState: StateFlow<BrowserTabsSnapshot> = _tabsState.asStateFlow()

        private val _persistedSnapshot = MutableSharedFlow<List<PersistedTab>>(
            replay = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        override val persistedSnapshot: Flow<List<PersistedTab>> = _persistedSnapshot.asSharedFlow()

        private val _visitedPages = MutableSharedFlow<VisitedPageEvent>()
        override val visitedPages: Flow<VisitedPageEvent> = _visitedPages.asSharedFlow()

        private val _interactionRequest = MutableStateFlow<BrowserInteractionRequest?>(null)
        override val interactionRequest: StateFlow<BrowserInteractionRequest?> = _interactionRequest.asStateFlow()

        private val _externalUriEvents = MutableSharedFlow<BrowserExternalUriEvent>()
        override val externalUriEvents: Flow<BrowserExternalUriEvent> = _externalUriEvents.asSharedFlow()

        private val _userMessages = MutableSharedFlow<String>()
        override val userMessages: Flow<String> = _userMessages.asSharedFlow()

        var restoredTabs: List<PersistedTab> = emptyList()
        var currentSnapshot: List<PersistedTab> = emptyList()
        var flushCount = 0
        var captureThumbnailCount = 0

        fun emitSnapshot(tabs: List<PersistedTab>) {
            currentSnapshot = tabs
            _persistedSnapshot.tryEmit(tabs)
        }

        override fun restorePersistedSnapshot(tabs: List<PersistedTab>) {
            restoredTabs = tabs
            currentSnapshot = tabs
        }

        override fun currentPersistedSnapshot(): List<PersistedTab> = currentSnapshot

        override fun flushActiveSessionState() {
            flushCount++
        }

        override fun captureActiveThumbnail() {
            captureThumbnailCount++
        }

        override fun loadUrl(url: String) = Unit
        override fun reload() = Unit
        override fun stopLoading() = Unit
        override fun goBack() = Unit
        override fun goForward() = Unit
        override fun exitFullscreen() = Unit
        override fun setDesktopMode(enabled: Boolean) = Unit
        override suspend fun processBackPressed(): Boolean = false
        override fun openNewTab(
            url: String?,
            parentTabId: String?,
            select: Boolean,
            isPrivate: Boolean,
        ): String = "tab"
        override fun openUrlInActiveOrNewTab(url: String) = Unit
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
        override fun dismissScriptPrompt(requestId: String) = Unit
        override fun confirmScriptDialog(requestId: String, accepted: Boolean) = Unit
        override fun submitScriptPrompt(requestId: String, value: String?) = Unit
        override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = Unit
        override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = Unit
        override fun resolveSitePermission(requestId: String, allow: Boolean) = Unit
        override fun resolveDownload(requestId: String, confirmed: Boolean) = Unit
    }
}
