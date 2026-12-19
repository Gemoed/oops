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
package com.common.oops.core.data

import com.common.oops.core.browser.testing.FakeBrowserController
import com.common.oops.core.data.browser.DefaultTabSessionSynchronizer
import com.common.oops.core.data.repository.TabRepository
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.TabPersistenceDiff
import com.common.oops.core.model.data.AdBlockerPolicy
import com.common.oops.core.model.data.AppIconVariant
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.AutoplayPolicy
import com.common.oops.core.model.data.ConfigurableSitePermission
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.DohProtectionLevel
import com.common.oops.core.model.data.DohProviderId
import com.common.oops.core.model.data.GlobalPermissionPolicy
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.ThemeBrand
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
        val controller = FakeBrowserController()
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
    fun `ensureRestored marks restored before prewarming top two bottom-bar preview tabs`() = runTest {
        val now = 10_000_000_000L
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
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
            val controller = FakeBrowserController()
            val prewarmed = mutableListOf<Pair<String, String?>>()
            val synchronizer = DefaultTabSessionSynchronizer(
                browserController = controller,
                tabRepository = repository,
                userDataRepository = null,
                historyRepository = null,
                appScope = scope,
                ioDispatcher = dispatcher,
                autoSaveDebounceMs = 500L,
                clock = { now },
                prewarmThumbnail = { tabId, path -> prewarmed += tabId to path },
            )

            synchronizer.ensureRestored()

            assertTrue(synchronizer.isRestored.value)
            assertEquals(listOf("older-bg", "bg", "sel"), controller.restoredTabs.map { it.id })
            assertTrue(prewarmed.isEmpty())

            advanceUntilIdle()
            assertEquals(
                setOf("sel" to "/tmp/sel.jpg", "bg" to "/tmp/bg.jpg"),
                prewarmed.toSet(),
            )
            assertEquals(2, prewarmed.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `startObserving debounces metadata edits and flushes on background`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val repository = FakeTabRepository()
            val controller = FakeBrowserController()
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
            controller.tryEmitPersistedSnapshot(listOf(tab1))
            advanceUntilIdle()
            assertEquals(1, repository.saveCalls.size)

            // Non-structural metadata update waits for debounce window
            val updatedTab1 = tab1.copy(title = "Updated Title", serializedSessionState = "{\"k\":1}")
            controller.tryEmitPersistedSnapshot(listOf(updatedTab1))
            advanceTimeBy(200L)
            assertEquals(1, repository.saveCalls.size)

            advanceTimeBy(400L)
            advanceUntilIdle()
            assertEquals(2, repository.saveCalls.size)
            assertEquals("Updated Title", repository.savedTabs.single().title)

            // Pause captures thumbnail while SurfaceView is visible; background flush saves snapshot
            synchronizer.onAppPaused()
            assertEquals(1, controller.captureThumbnailCount)

            val flushedTab1 = updatedTab1.copy(serializedSessionState = "{\"k\":2}")
            controller.persistedTabsSnapshot = listOf(flushedTab1)
            synchronizer.onAppBackgrounded()
            advanceUntilIdle()

            assertEquals(1, controller.flushCount)
            assertEquals(1, controller.captureThumbnailCount)
            assertEquals("{\"k\":2}", repository.savedTabs.single().serializedSessionState)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `startObserving uses diff persistence and applies only changed user data settings`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val repository = FakeTabRepository()
            val controller = FakeBrowserController()
            val userDataFlow = MutableStateFlow(UserData())
            val userDataRepo = object : UserDataRepository {
                override val userData: Flow<UserData> = userDataFlow.asStateFlow()
                override suspend fun setThemeBrand(themeBrand: ThemeBrand) = Unit
                override suspend fun setDarkThemeConfig(darkThemeConfig: DarkThemeConfig) = Unit
                override suspend fun setDynamicColorPreference(useDynamicColor: Boolean) = Unit
                override suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) = Unit
                override suspend fun setSearchEngine(searchEngineId: SearchEngineId, customUrlTemplate: String?, customName: String?) = Unit
                override suspend fun addCustomSearchEngine(name: String, urlTemplate: String) = com.common.oops.core.model.data.CustomSearchEngineOperationResult.NotFound
                override suspend fun updateCustomSearchEngine(id: String, name: String, urlTemplate: String) = com.common.oops.core.model.data.CustomSearchEngineOperationResult.NotFound
                override suspend fun deleteCustomSearchEngine(id: String) = Unit
                override suspend fun setAutoArchiveDuration(duration: AutoArchiveDuration) = Unit
                override suspend fun setShowSearchSuggestions(enabled: Boolean) = Unit
                override suspend fun setShowRecentSearches(enabled: Boolean) = Unit
                override suspend fun setSearchBrowsingHistory(enabled: Boolean) = Unit
                override suspend fun setSearchBookmarks(enabled: Boolean) = Unit
                override suspend fun setShowClipboardSuggestions(enabled: Boolean) = Unit
                override suspend fun setAutocompleteUrls(enabled: Boolean) = Unit
                override suspend fun setAutoOpenKeyboardOnLaunch(enabled: Boolean) = Unit
                override suspend fun setAppIcon(variant: AppIconVariant) = Unit
                override suspend fun setPullToRefreshEnabled(enabled: Boolean) = Unit
                override suspend fun setScrollToHideToolbarEnabled(enabled: Boolean) = Unit
                override suspend fun setSwipeAddressBarToSwitchTabsEnabled(enabled: Boolean) = Unit
                override suspend fun setHttpsOnlyMode(mode: HttpsOnlyMode) = Unit
                override suspend fun setDohProtectionLevel(level: DohProtectionLevel) = Unit
                override suspend fun setDohProvider(providerId: DohProviderId, customUrl: String) = Unit
                override suspend fun setGlobalPrivacyControlEnabled(enabled: Boolean) = Unit
                override suspend fun setOpenLinksInAppsMode(mode: OpenLinksInAppsMode) = Unit
                override suspend fun setAutoplayPolicy(policy: AutoplayPolicy) = Unit
                override suspend fun setSitePermissionPolicy(permission: ConfigurableSitePermission, policy: GlobalPermissionPolicy) = Unit
                override suspend fun setBlockPrivateScreenshotsEnabled(enabled: Boolean) = Unit
                override suspend fun setCookieBannerModes(
                    normalMode: com.common.oops.core.model.data.CookieBannerMode,
                    privateMode: com.common.oops.core.model.data.CookieBannerMode,
                ) = Unit
                override suspend fun setBangsEnabled(enabled: Boolean) = Unit
                override suspend fun setHasCompletedOnboarding(completed: Boolean) = Unit
                override suspend fun incrementDefaultBrowserPromptAttempts() = Unit
                override suspend fun setAdBlockEnabled(enabled: Boolean) = Unit
                override suspend fun setForceDarkThemeEnabled(enabled: Boolean) = Unit
                override suspend fun setAdBlockSiteEnabled(host: String, enabled: Boolean) = Unit
            }
            val synchronizer = DefaultTabSessionSynchronizer(
                browserController = controller,
                tabRepository = repository,
                userDataRepository = userDataRepo,
                historyRepository = null,
                appScope = scope,
                ioDispatcher = dispatcher,
                autoSaveDebounceMs = 500L,
                clock = { 1_000L },
            )

            synchronizer.startObserving()
            advanceUntilIdle()
            val baselineTracking = controller.trackingCalls
            val baselineHttps = controller.httpsOnlyCalls

            // Unrelated UI preference must not re-apply tracking protection or HTTPS-only mode
            userDataFlow.value = userDataFlow.value.copy(useDynamicColor = false)
            advanceUntilIdle()
            assertEquals(baselineTracking, controller.trackingCalls)
            assertEquals(baselineHttps, controller.httpsOnlyCalls)

            // Changing HTTPS-only mode only triggers HTTPS-only setter
            userDataFlow.value = userDataFlow.value.copy(httpsOnlyMode = HttpsOnlyMode.PRIVATE_TABS)
            advanceUntilIdle()
            assertEquals(baselineTracking, controller.trackingCalls)
            assertEquals(baselineHttps + 1, controller.httpsOnlyCalls)

            // Changing dark theme config updates preferred color scheme
            userDataFlow.value = userDataFlow.value.copy(darkThemeConfig = DarkThemeConfig.DARK)
            advanceUntilIdle()
            userDataFlow.value = userDataFlow.value.copy(darkThemeConfig = DarkThemeConfig.LIGHT)
            advanceUntilIdle()
            assertEquals(
                listOf(DarkThemeConfig.FOLLOW_SYSTEM, DarkThemeConfig.DARK, DarkThemeConfig.LIGHT),
                controller.preferredColorSchemeHistory,
            )

            // Changing ad-blocker and force-dark preferences only pushes those deltas
            userDataFlow.value = userDataFlow.value.copy(
                adBlockEnabled = false,
                adBlockEnabledHosts = setOf("ads.example"),
            )
            advanceUntilIdle()
            userDataFlow.value = userDataFlow.value.copy(forceDarkThemeEnabled = true)
            advanceUntilIdle()
            assertEquals(
                listOf(
                    AdBlockerPolicy(),
                    AdBlockerPolicy(globalEnabled = false, enabledOverrideHosts = setOf("ads.example")),
                ),
                controller.adBlockerPolicyHistory,
            )
            assertEquals(listOf(false, true), controller.forceDarkThemeHistory)

            // Diff persistence only uploads the changed tab
            val tabA = PersistedTab("a", 0, "https://a.test", title = "A", createdAtEpochMs = 1L, lastAccessedAtEpochMs = 1L, isSelected = true)
            val tabB = PersistedTab("b", 1, "https://b.test", title = "B", createdAtEpochMs = 2L, lastAccessedAtEpochMs = 2L, isSelected = false)
            controller.tryEmitPersistedSnapshot(listOf(tabA, tabB))
            advanceUntilIdle()

            val updatedTabB = tabB.copy(title = "B Updated")
            controller.tryEmitPersistedSnapshot(listOf(tabA, updatedTabB))
            advanceTimeBy(600L)
            advanceUntilIdle()

            assertEquals(listOf("b"), repository.diffCalls.last().changedOrAdded.map { it.id })
            assertTrue(repository.diffCalls.last().removedIds.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `onAppBackgrounded captures currentPersistedSnapshot synchronously before async flush race`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val initialTab = PersistedTab(
                id = "tab-1",
                orderIndex = 0,
                url = "https://example.org",
                serializedSessionState = "state-before",
                createdAtEpochMs = 1L,
                lastAccessedAtEpochMs = 1L,
                isSelected = true,
            )
            val repository = FakeTabRepository(initial = listOf(initialTab))
            val controller = FakeBrowserController()
            val synchronizer = DefaultTabSessionSynchronizer(
                browserController = controller,
                tabRepository = repository,
                userDataRepository = null,
                historyRepository = null,
                appScope = scope,
                ioDispatcher = dispatcher,
                autoSaveDebounceMs = 2_000L,
                clock = { 10_000L },
            )

            synchronizer.ensureRestored()
            controller.persistedTabsSnapshot = listOf(
                initialTab.copy(serializedSessionState = "latest-known-state"),
            )

            synchronizer.onAppBackgrounded()
            // Even if controller.persistedTabsSnapshot is mutated afterward (e.g. async race), the
            // synchronous snapshot captured at onAppBackgrounded() is what gets persisted.
            controller.persistedTabsSnapshot = emptyList()
            advanceUntilIdle()

            assertEquals(1, controller.flushCount)
            assertEquals(
                "latest-known-state",
                repository.savedTabs.single().serializedSessionState,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `onAppBackgrounded flushes active session state before snapshotting`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val controller = FakeBrowserController()
            val baseTab = PersistedTab(
                id = "t1",
                orderIndex = 0,
                url = "https://one.test",
                createdAtEpochMs = 1_000L,
                lastAccessedAtEpochMs = 1_000L,
                serializedSessionState = "before-flush",
                isSelected = true,
            )
            controller.persistedTabsSnapshot = listOf(baseTab)
            val repository = FakeTabRepository(initial = listOf(baseTab))
            val events = mutableListOf<String>()
            val orderedController = object : com.common.oops.core.browser.BrowserController by controller {
                override fun flushActiveSessionState() {
                    events += "flush"
                    controller.flushActiveSessionState()
                    controller.persistedTabsSnapshot = listOf(
                        baseTab.copy(serializedSessionState = "flushed-state"),
                    )
                }

                override fun currentPersistedSnapshot(): List<PersistedTab> {
                    events += "snapshot"
                    return controller.currentPersistedSnapshot()
                }
            }
            val synchronizer = DefaultTabSessionSynchronizer(
                browserController = orderedController,
                tabRepository = repository,
                userDataRepository = null,
                historyRepository = null,
                appScope = scope,
                ioDispatcher = dispatcher,
                autoSaveDebounceMs = 500L,
                clock = { 1_000L },
            )

            synchronizer.ensureRestored()
            synchronizer.onAppBackgrounded()
            advanceUntilIdle()

            assertEquals(listOf("flush", "snapshot"), events)
            assertEquals("flushed-state", repository.savedTabs.single().serializedSessionState)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `follow-up async non-structural update right after onAppBackgrounded persists without waiting debounce`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val baseTab = PersistedTab(
                id = "t1",
                orderIndex = 0,
                url = "https://one.test",
                createdAtEpochMs = 1_000L,
                lastAccessedAtEpochMs = 1_000L,
                serializedSessionState = "before-flush",
                isSelected = true,
            )
            val repository = FakeTabRepository(initial = listOf(baseTab))
            val controller = FakeBrowserController().apply {
                persistedTabsSnapshot = listOf(baseTab)
            }
            val synchronizer = DefaultTabSessionSynchronizer(
                browserController = controller,
                tabRepository = repository,
                userDataRepository = null,
                historyRepository = null,
                appScope = scope,
                ioDispatcher = dispatcher,
                autoSaveDebounceMs = 10_000L,
                clock = { 1_000L },
            )

            synchronizer.startObserving()
            synchronizer.ensureRestored()
            synchronizer.onAppBackgrounded()
            dispatcher.scheduler.runCurrent()

            // Simulate async sessionState.toString() callback arriving immediately after backgrounding.
            controller.tryEmitPersistedSnapshot(listOf(baseTab.copy(serializedSessionState = "async-flushed-state")))
            dispatcher.scheduler.advanceTimeBy(100L)
            dispatcher.scheduler.runCurrent()

            assertEquals("async-flushed-state", repository.savedTabs.single().serializedSessionState)
        } finally {
            scope.cancel()
        }
    }

    private class FakeTabRepository(
        initial: List<PersistedTab> = emptyList(),
    ) : TabRepository {
        var savedTabs: List<PersistedTab> = initial
        val saveCalls = mutableListOf<List<PersistedTab>>()
        val diffCalls = mutableListOf<TabPersistenceDiff>()
        val deletedBatches = mutableListOf<Set<String>>()

        override val tabs: Flow<List<PersistedTab>> = MutableStateFlow(initial)

        override suspend fun loadSnapshot(): List<PersistedTab> = savedTabs

        override suspend fun saveSnapshot(tabs: List<PersistedTab>) {
            savedTabs = tabs
            saveCalls += tabs
        }

        override suspend fun applyDiff(diff: TabPersistenceDiff) {
            diffCalls += diff
            val removed = diff.removedIds.toSet()
            val updatedById = savedTabs
                .filterNot { it.id in removed }
                .associateBy { it.id }
                .toMutableMap()
            for (tab in diff.changedOrAdded) {
                updatedById[tab.id] = tab
            }
            val next = updatedById.values.sortedWith(compareBy({ it.orderIndex }, { it.createdAtEpochMs }))
            savedTabs = next
            saveCalls += next
        }

        override suspend fun deleteTabs(tabIds: Set<String>) {
            deletedBatches += tabIds
            savedTabs = savedTabs.filterNot { it.id in tabIds }
        }
    }
}
