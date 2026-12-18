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
package com.common.oops.core.browser.internal.controller

import android.content.Context
import com.common.oops.core.browser.internal.downloads.DownloadHandoffHandler
import com.common.oops.core.browser.internal.engine.EngineSessionAdapter
import com.common.oops.core.browser.internal.engine.EngineStorageGateway
import com.common.oops.core.browser.internal.engine.GeckoSessionBridge
import com.common.oops.core.browser.internal.engine.GeckoSessionFactory
import com.common.oops.core.browser.internal.engine.GeckoTabSessionCoordinator
import com.common.oops.core.browser.internal.engine.LowMemoryStateProvider
import com.common.oops.core.browser.internal.engine.MainThreadDispatcher
import com.common.oops.core.browser.internal.engine.SpeculativeSessionHolder
import com.common.oops.core.browser.internal.extensions.AdBlockerExtensionTransport
import com.common.oops.core.browser.internal.extensions.AdBlockerNativePort
import com.common.oops.core.browser.internal.extensions.ForceDarkExtensionHandle
import com.common.oops.core.browser.internal.extensions.ForceDarkExtensionTransport
import com.common.oops.core.browser.internal.extensions.GeckoAdBlockerExtensionBridge
import com.common.oops.core.browser.internal.extensions.GeckoForceDarkExtensionBridge
import com.common.oops.core.browser.internal.extensions.GeckoZoomExtensionBridge
import com.common.oops.core.browser.internal.security.GeckoSiteSecurityController
import com.common.oops.core.browser.internal.security.SessionPermissionStore
import com.common.oops.core.browser.internal.state.ActiveTabProgressPublisher
import com.common.oops.core.browser.internal.state.TabScopedInteractionQueue
import com.common.oops.core.browser.internal.thumbnails.GeckoTabThumbnailHelper
import com.common.oops.core.browser.internal.thumbnails.LruTabThumbnailCache
import com.common.oops.core.browser.internal.thumbnails.TabThumbnailStore
import com.common.oops.core.model.browser.PersistedTab
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.ContentBlockingController
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class GeckoTabOperationsCoordinatorTest {

    @Test
    fun `restorePersistedSnapshot acquires session before syncing attached view`() {
        val events = mutableListOf<String>()
        val harness = createHarness(
            acquireSessionForTab = { tabId -> events += "acquire:$tabId" },
            syncAttachedViewForTab = { tabId -> events += "sync:$tabId" },
        )

        harness.coordinator.restorePersistedSnapshot(
            listOf(
                PersistedTab(
                    id = "tab-a",
                    orderIndex = 0,
                    url = "https://a.test",
                    title = "A",
                    createdAtEpochMs = 1_000L,
                    lastAccessedAtEpochMs = 1_000L,
                    serializedSessionState = "{\"state\":1}",
                    isSelected = true,
                ),
            ),
        )

        assertEquals(listOf("acquire:tab-a", "sync:tab-a"), events)
        assertTrue(harness.stateHolder.sessionHolders["tab-a"]?.isInitialLoad == true)
    }

    @Test
    fun `openNewTab with url keeps holder in initial load until real navigation arrives`() {
        val harness = createHarness(
            acquireSessionForTab = {},
            syncAttachedViewForTab = {},
        )

        val tabId = harness.coordinator.openNewTab(
            url = "https://example.test",
            parentTabId = null,
            select = true,
            isPrivate = false,
        )

        assertTrue(harness.stateHolder.sessionHolders[tabId]?.isInitialLoad == true)
    }

    @Test
    fun `closeTab defers non-private thumbnail deletion until clearUndoSnapshot and re-seeds on undo`() {
        val deletedThumbnails = mutableListOf<List<String>>()
        val events = mutableListOf<String>()
        val harness = createHarness(
            acquireSessionForTab = { tabId -> events += "acquire:$tabId" },
            syncAttachedViewForTab = { tabId -> events += "sync:$tabId" },
            deleteThumbnailFiles = { ids -> deletedThumbnails += ids },
        )
        harness.coordinator.restorePersistedSnapshot(
            listOf(
                PersistedTab(
                    id = "norm-1",
                    orderIndex = 0,
                    url = "https://norm.test",
                    title = "Normal",
                    createdAtEpochMs = 1_000L,
                    lastAccessedAtEpochMs = 1_000L,
                    serializedSessionState = "{\"norm\":true}",
                    isSelected = true,
                ),
            ),
        )
        events.clear()

        // Closing a normal tab defers thumbnail deletion while undo snapshot is active.
        assertTrue(harness.coordinator.closeTab("norm-1", selectParentIfExists = true))
        assertTrue(deletedThumbnails.isEmpty())

        // Undoing restores stateHolder holders + progress snapshot + acquires session.
        assertTrue(harness.coordinator.undoCloseTabs())
        assertTrue(deletedThumbnails.isEmpty())
        assertNotNull(harness.stateHolder.sessionHolders["norm-1"])
        assertEquals("{\"norm\":true}", harness.stateHolder.sessionHolders["norm-1"]?.lastKnownSessionState)
        assertTrue(harness.stateHolder.sessionHolders["norm-1"]?.isInitialLoad == true)
        assertTrue(events.contains("acquire:norm-1"))

        // Closing again and dismissing undo snapshot deletes deferred thumbnail.
        assertTrue(harness.coordinator.closeTab("norm-1", selectParentIfExists = true))
        harness.coordinator.clearUndoSnapshot()
        assertEquals(listOf(listOf("norm-1")), deletedThumbnails)

        // Closing a private tab deletes its thumbnail immediately.
        val privateId = harness.coordinator.openNewTab(url = null, parentTabId = null, select = false, isPrivate = true)
        assertTrue(harness.coordinator.closeTab(privateId, selectParentIfExists = true))
        assertEquals(listOf(privateId), deletedThumbnails.last())
    }

    @Test
    fun `undoCloseTabs calls clear and re-seeds progress without false deletes when replaced`() {
        val deletedThumbnails = mutableListOf<List<String>>()
        val harness = createHarness(
            acquireSessionForTab = {},
            syncAttachedViewForTab = {},
            deleteThumbnailFiles = { ids -> deletedThumbnails += ids },
        )
        harness.coordinator.restorePersistedSnapshot(
            listOf(
                PersistedTab(
                    id = "t1",
                    orderIndex = 0,
                    url = "https://1.test",
                    createdAtEpochMs = 1_000L,
                    lastAccessedAtEpochMs = 1_000L,
                    isSelected = true,
                ),
                PersistedTab(
                    id = "t2",
                    orderIndex = 1,
                    url = "https://2.test",
                    createdAtEpochMs = 2_000L,
                    lastAccessedAtEpochMs = 2_000L,
                    isSelected = false,
                ),
            ),
        )

        harness.coordinator.closeTab("t1", selectParentIfExists = true)
        assertTrue(deletedThumbnails.isEmpty())

        // Closing t2 overwrites undo snapshot, evicting t1's deferred thumbnail immediately.
        harness.coordinator.closeTab("t2", selectParentIfExists = true)
        assertEquals(listOf(listOf("t1")), deletedThumbnails)

        assertFalse(harness.stateHolder.progressPublisher.activeProgressState.value.tabId == "t1")
        harness.coordinator.clearUndoSnapshot()
        assertEquals(listOf(listOf("t1"), listOf("t2")), deletedThumbnails)
    }

    private data class Harness(
        val stateHolder: GeckoTabStateHolder,
        val coordinator: GeckoTabOperationsCoordinator,
    )

    private fun createHarness(
        acquireSessionForTab: (String) -> Unit,
        syncAttachedViewForTab: (String?) -> Unit,
        deleteThumbnailFiles: (List<String>) -> Unit = {},
    ): Harness {
        val context: Context = RuntimeEnvironment.getApplication()
        val scope = TestScope()
        val ioDispatcher = Dispatchers.IO
        val dispatcher = object : MainThreadDispatcher {
            override fun run(block: () -> Unit) = block()
            override fun post(block: () -> Unit) = block()
        }
        val permissionStore = SessionPermissionStore()
        val storageGateway = object : EngineStorageGateway {
            override suspend fun getPermissions(origin: String, isPrivate: Boolean): List<ContentPermission> = emptyList()
            override suspend fun getAllPermissions(): List<ContentPermission> = emptyList()
            override suspend fun setPermission(permission: ContentPermission, value: Int, isPrivate: Boolean) = Unit
            override suspend fun setPermissionByType(origin: String, permissionType: Int, value: Int, isPrivate: Boolean) = Unit
            override suspend fun clearData(flags: Long): Result<Unit> = Result.success(Unit)
            override suspend fun clearDataFromHostOrBaseDomain(domain: String, flags: Long): Result<Unit> = Result.success(Unit)
            override suspend fun getCookieBannerModeForDomain(domain: String, isPrivate: Boolean): Int? = null
            override suspend fun setCookieBannerModeForDomain(domain: String, mode: Int, isPrivate: Boolean) = Unit
            override suspend fun removeCookieBannerModeForDomain(domain: String, isPrivate: Boolean) = Unit
            override suspend fun getContentBlockingLog(session: EngineSessionAdapter): List<ContentBlockingController.LogEntry> = emptyList()
        }
        val stateHolder = GeckoTabStateHolder(
            sessionPermissionStore = permissionStore,
            interactionQueue = TabScopedInteractionQueue(),
            progressPublisher = ActiveTabProgressPublisher(),
            lifecycleCoordinator = GeckoTabLifecycleCoordinator(dispatcher, scope),
            siteSecurityController = GeckoSiteSecurityController(storageGateway, permissionStore, scope) { null },
            runOnMainThread = dispatcher::run,
        )
        val runtimeLazy = Lazy<GeckoRuntime> { error("Runtime should not be initialized in unit test") }
        val thumbnailCache = LruTabThumbnailCache(ioDispatcher = ioDispatcher)
        val thumbnailStore = TabThumbnailStore(
            appContext = context,
            appScope = scope,
            ioDispatcher = ioDispatcher,
            lowMemoryStateProvider = object : LowMemoryStateProvider {
                override fun isLowMemory(): Boolean = false
                override fun onTrimMemory(level: Int) = Unit
            },
            thumbnailCache = thumbnailCache,
        )
        val thumbnailHelper = GeckoTabThumbnailHelper(
            thumbnailStore = thumbnailStore,
            getAttachedView = { null },
            isTabEligible = { _, _, _ -> false },
            onThumbnailSaved = { _, _ -> },
        )
        val sessionBridge = GeckoSessionBridge(
            appContext = context,
            runtime = runtimeLazy,
            appScope = scope,
            ioDispatcher = ioDispatcher,
            interactionQueue = stateHolder.interactionQueue,
            downloadHandoffHandler = DownloadHandoffHandler(context, ioDispatcher),
            sessionPermissionStore = permissionStore,
            networkMeteredChecker = { false },
            externalUriEvents = MutableSharedFlow(),
            userMessages = MutableSharedFlow(),
            runOnMainThread = dispatcher::run,
        )
        val sessionCoordinator = GeckoTabSessionCoordinator(
            runtime = runtimeLazy,
            speculativeSessionHolder = SpeculativeSessionHolder(
                createSession = { _, _ -> error("unused") },
                openSession = {},
                closeSession = {},
            ),
            runOnMainThread = dispatcher::run,
            getSession = { null },
        )
        val zoomBridge = GeckoZoomExtensionBridge(sessionBridge)
        val privacyCoordinator = GeckoPrivacyPolicyCoordinator(
            runtime = runtimeLazy,
            mainThreadDispatcher = dispatcher,
            sessionPermissionStore = permissionStore,
            siteSecurityController = stateHolder.siteSecurityController,
            adBlockerBridge = GeckoAdBlockerExtensionBridge(
                runOnMainThread = dispatcher::run,
                transport = object : AdBlockerExtensionTransport {
                    override fun ensureInstalled(
                        onPortConnected: (AdBlockerNativePort) -> Unit,
                        onPortDisconnected: (AdBlockerNativePort) -> Unit,
                        onInstallFailed: () -> Unit,
                    ) = Unit
                },
            ),
            forceDarkBridge = GeckoForceDarkExtensionBridge(
                runOnMainThread = dispatcher::run,
                transport = object : ForceDarkExtensionTransport {
                    override fun ensureBuiltIn(onResult: (ForceDarkExtensionHandle?) -> Unit) = Unit
                    override fun findInstalled(onResult: (ForceDarkExtensionHandle?) -> Unit) = Unit
                    override fun enable(handle: ForceDarkExtensionHandle) = Unit
                    override fun disable(handle: ForceDarkExtensionHandle) = Unit
                    override fun allowInPrivateBrowsing(handle: ForceDarkExtensionHandle) = Unit
                },
            ),
            applyRuntimeHttpsOnlyMode = {},
            dispatchBypassLoad = { _, _ -> },
        )
        val sessionFactory = GeckoSessionFactory(
            runtime = runtimeLazy,
            mainThreadDispatcher = dispatcher,
            stateHolder = stateHolder,
            sessionBridge = sessionBridge,
            sessionCoordinator = sessionCoordinator,
            zoomExtensionBridge = zoomBridge,
            privacyCoordinator = privacyCoordinator,
            thumbnailHelper = thumbnailHelper,
            controllerProvider = { error("controllerProvider unused") },
        )
        val navigationCoordinator = GeckoNavigationCoordinator(
            stateHolder = stateHolder,
            sessionFactory = sessionFactory,
            sessionBridge = sessionBridge,
            sessionCoordinator = sessionCoordinator,
            zoomExtensionBridge = zoomBridge,
            privacyCoordinator = privacyCoordinator,
            mainThreadDispatcher = dispatcher,
        )
        val coordinator = GeckoTabOperationsCoordinator(
            stateHolder = stateHolder,
            sessionFactory = sessionFactory,
            navigationCoordinator = navigationCoordinator,
            sessionCoordinator = sessionCoordinator,
            privacyCoordinator = privacyCoordinator,
            thumbnailHelper = thumbnailHelper,
            thumbnailStore = thumbnailStore,
            mainThreadDispatcher = dispatcher,
            acquireSessionForTab = acquireSessionForTab,
            acquireNewTabSession = { tabId, _ ->
                acquireSessionForTab(tabId)
                null
            },
            syncAttachedViewForTab = syncAttachedViewForTab,
            deleteThumbnailFiles = deleteThumbnailFiles,
        )
        return Harness(stateHolder = stateHolder, coordinator = coordinator)
    }
}
