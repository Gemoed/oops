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

import com.common.oops.core.browser.internal.engine.EngineSessionAdapter
import com.common.oops.core.browser.internal.engine.EngineStorageGateway
import com.common.oops.core.browser.internal.engine.MainThreadDispatcher
import com.common.oops.core.browser.internal.security.GeckoSiteSecurityController
import com.common.oops.core.browser.internal.security.SessionPermissionStore
import com.common.oops.core.browser.internal.state.ActiveTabProgressPublisher
import com.common.oops.core.browser.internal.state.TabScopedInteractionQueue
import kotlinx.coroutines.test.TestScope
import org.junit.Test
import org.mozilla.geckoview.ContentBlockingController
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeckoTabStateHolderFaviconTest {

    private fun createStateHolder(): GeckoTabStateHolder {
        val scope = TestScope()
        val permissionStore = SessionPermissionStore()
        val dispatcher = object : MainThreadDispatcher {
            override fun run(block: () -> Unit) = block()

            override fun post(block: () -> Unit) = block()
        }
        val storageGateway = object : EngineStorageGateway {
            override suspend fun getPermissions(origin: String, isPrivate: Boolean): List<ContentPermission> = emptyList()

            override suspend fun getAllPermissions(): List<ContentPermission> = emptyList()

            override suspend fun setPermission(permission: ContentPermission, value: Int, isPrivate: Boolean) = Unit

            override suspend fun setPermissionByType(
                origin: String,
                permissionType: Int,
                value: Int,
                isPrivate: Boolean,
            ) = Unit

            override suspend fun clearData(flags: Long): Result<Unit> = Result.success(Unit)

            override suspend fun clearDataFromHostOrBaseDomain(domain: String, flags: Long): Result<Unit> = Result.success(Unit)

            override suspend fun getCookieBannerModeForDomain(domain: String, isPrivate: Boolean): Int? = null

            override suspend fun setCookieBannerModeForDomain(domain: String, mode: Int, isPrivate: Boolean) = Unit

            override suspend fun removeCookieBannerModeForDomain(domain: String, isPrivate: Boolean) = Unit

            override suspend fun getContentBlockingLog(
                session: EngineSessionAdapter,
            ): List<ContentBlockingController.LogEntry> = emptyList()
        }
        return GeckoTabStateHolder(
            sessionPermissionStore = permissionStore,
            interactionQueue = TabScopedInteractionQueue(),
            progressPublisher = ActiveTabProgressPublisher(),
            lifecycleCoordinator = GeckoTabLifecycleCoordinator(dispatcher, scope),
            siteSecurityController = GeckoSiteSecurityController(storageGateway, permissionStore, scope) { null },
            runOnMainThread = dispatcher::run,
        )
    }

    @Test
    fun `explicit link favicon flag marks page icon and resets on cross-host navigation`() {
        val holder = createStateHolder()
        val record = synchronized(holder.stateLock) {
            holder.stateStore.openNewTab(url = "https://www.theverge.com/story", select = true)
        }

        assertFalse(holder.hasExplicitLinkFavicon(record.id))

        holder.setExplicitLinkFavicon(record.id, "https://www.theverge.com/static/favicon.png")

        assertTrue(holder.hasExplicitLinkFavicon(record.id))
        assertEquals(
            "https://www.theverge.com/static/favicon.png",
            holder.tabsState.value.tabs.single().faviconUrl,
        )

        holder.resetExplicitLinkFavicon(record.id)
        assertFalse(holder.hasExplicitLinkFavicon(record.id))
    }
}
