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

import com.common.oops.core.browser.internal.downloads.DownloadHandoffHandler
import com.common.oops.core.browser.internal.engine.EngineSessionAdapter
import com.common.oops.core.browser.internal.engine.EngineStorageGateway
import com.common.oops.core.browser.internal.engine.GeckoSessionBridge
import com.common.oops.core.browser.internal.engine.MainThreadDispatcher
import com.common.oops.core.browser.internal.engine.NetworkMeteredChecker
import com.common.oops.core.browser.internal.extensions.AdBlockerExtensionTransport
import com.common.oops.core.browser.internal.extensions.AdBlockerNativePort
import com.common.oops.core.browser.internal.extensions.ForceDarkExtensionHandle
import com.common.oops.core.browser.internal.extensions.ForceDarkExtensionTransport
import com.common.oops.core.browser.internal.extensions.GeckoAdBlockerExtensionBridge
import com.common.oops.core.browser.internal.extensions.GeckoForceDarkExtensionBridge
import com.common.oops.core.browser.internal.security.GeckoSiteSecurityController
import com.common.oops.core.browser.internal.security.SessionPermissionStore
import com.common.oops.core.browser.internal.state.TabScopedInteractionQueue
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.TrackingProtectionLevel
import dagger.Lazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.ContentBlockingController
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GeckoPrivacyDedupeTest {

    @Test
    fun `unchanged https only mode posts are skipped on tab switch and location updates`() {
        val applied = mutableListOf<HttpsOnlyMode>()
        val coordinator = createCoordinator(applied)
        coordinator.setHttpsOnlyMode(HttpsOnlyMode.PRIVATE_TABS)
        assertEquals(listOf(HttpsOnlyMode.PRIVATE_TABS), applied)
        coordinator.onTabSelected("tab-a", "https://example.com")
        coordinator.onTabSelected("tab-b", "https://other.example")
        coordinator.onLocationUpdated("tab-a", "https://example.com/next")
        assertEquals(listOf(HttpsOnlyMode.PRIVATE_TABS), applied)

        // Actual changes still apply immediately.
        coordinator.setHttpsOnlyMode(HttpsOnlyMode.OFF)
        assertEquals(listOf(HttpsOnlyMode.PRIVATE_TABS, HttpsOnlyMode.OFF), applied)
    }

    @Test
    fun `unchanged tracking protection level does not mutate a live runtime generation`() {
        val applied = mutableListOf<HttpsOnlyMode>()
        val coordinator = createCoordinator(applied)
        // Default fail-closed level is STRICT, so setting STRICT again is a no-op.
        coordinator.setTrackingProtectionLevel(TrackingProtectionLevel.STRICT)
        assertEquals(emptyList<HttpsOnlyMode>(), applied)
    }

    @Test
    fun `tracking protection mapper is applied once per created session`() {
        val context = RuntimeEnvironment.getApplication()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val bridge = GeckoSessionBridge(
                appContext = context,
                runtime = Lazy { error("runtime unused") },
                appScope = scope,
                ioDispatcher = Dispatchers.Unconfined,
                interactionQueue = TabScopedInteractionQueue(),
                downloadHandoffHandler = DownloadHandoffHandler(context, Dispatchers.Unconfined),
                sessionPermissionStore = SessionPermissionStore(),
                networkMeteredChecker = NetworkMeteredChecker { false },
                externalUriEvents = MutableSharedFlow(),
                userMessages = MutableSharedFlow(),
                runOnMainThread = { it() },
            )
            bridge.createSession(
                isPrivate = false,
                isDesktopMode = false,
                trackingProtectionLevel = TrackingProtectionLevel.STRICT,
            )
            assertEquals(1, bridge.trackingProtectionApplyCountForTests)
            bridge.createSession(
                isPrivate = true,
                isDesktopMode = true,
                trackingProtectionLevel = TrackingProtectionLevel.STRICT,
            )
            assertEquals(2, bridge.trackingProtectionApplyCountForTests)
        } finally {
            scope.cancel()
        }
    }

    private fun createCoordinator(applied: MutableList<HttpsOnlyMode>): GeckoPrivacyPolicyCoordinator {
        val scope = TestScope()
        val dispatcher = object : MainThreadDispatcher {
            override fun run(block: () -> Unit) = block()
            override fun post(block: () -> Unit) = block()
        }
        val permissionStore = SessionPermissionStore()
        val storageGateway = object : EngineStorageGateway {
            override suspend fun getPermissions(origin: String, isPrivate: Boolean): List<GeckoSession.PermissionDelegate.ContentPermission> = emptyList()
            override suspend fun getAllPermissions(): List<GeckoSession.PermissionDelegate.ContentPermission> = emptyList()
            override suspend fun setPermission(permission: GeckoSession.PermissionDelegate.ContentPermission, value: Int, isPrivate: Boolean) = Unit
            override suspend fun setPermissionByType(origin: String, permissionType: Int, value: Int, isPrivate: Boolean) = Unit
            override suspend fun clearData(flags: Long): Result<Unit> = Result.success(Unit)
            override suspend fun clearDataFromHostOrBaseDomain(domain: String, flags: Long): Result<Unit> = Result.success(Unit)
            override suspend fun getCookieBannerModeForDomain(domain: String, isPrivate: Boolean): Int? = null
            override suspend fun setCookieBannerModeForDomain(domain: String, mode: Int, isPrivate: Boolean) = Unit
            override suspend fun removeCookieBannerModeForDomain(domain: String, isPrivate: Boolean) = Unit
            override suspend fun getContentBlockingLog(session: EngineSessionAdapter): List<ContentBlockingController.LogEntry> = emptyList()
        }
        val adBlockerBridge = GeckoAdBlockerExtensionBridge(
            runOnMainThread = dispatcher::run,
            transport = object : AdBlockerExtensionTransport {
                override fun ensureInstalled(
                    onPortConnected: (AdBlockerNativePort) -> Unit,
                    onPortDisconnected: (AdBlockerNativePort) -> Unit,
                    onBlockedCount: (url: String, count: Int) -> Unit,
                    onInstallFailed: () -> Unit,
                    onExtensionReady: (org.mozilla.geckoview.WebExtension) -> Unit,
                ) = Unit
            },
        )
        val forceDarkBridge = GeckoForceDarkExtensionBridge(
            runOnMainThread = dispatcher::run,
            transport = object : ForceDarkExtensionTransport {
                override fun ensureBuiltIn(onResult: (ForceDarkExtensionHandle?) -> Unit) = Unit
                override fun findInstalled(onResult: (ForceDarkExtensionHandle?) -> Unit) = Unit
                override fun enable(handle: ForceDarkExtensionHandle) = Unit
                override fun disable(handle: ForceDarkExtensionHandle) = Unit
                override fun allowInPrivateBrowsing(handle: ForceDarkExtensionHandle) = Unit
            },
        )
        return GeckoPrivacyPolicyCoordinator(
            runtime = Lazy<GeckoRuntime> { error("Runtime should not be accessed directly") },
            mainThreadDispatcher = dispatcher,
            sessionPermissionStore = permissionStore,
            siteSecurityController = GeckoSiteSecurityController(storageGateway, permissionStore, scope) { null },
            adBlockerBridge = adBlockerBridge,
            forceDarkBridge = forceDarkBridge,
            applyRuntimeHttpsOnlyMode = { mode -> applied += mode },
            dispatchBypassLoad = { _, _ -> },
        )
    }
}
