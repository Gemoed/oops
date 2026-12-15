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
package com.common.oops.core.browser.internal.engine

import com.common.oops.core.browser.internal.downloads.DownloadHandoffHandler
import com.common.oops.core.browser.internal.security.SessionPermissionStore
import com.common.oops.core.browser.internal.state.TabScopedInteractionQueue
import dagger.Lazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@RunWith(RobolectricTestRunner::class)
class GeckoSessionBridgeTest {

    @Test
    fun `null or failed zoom extension lookup resets request flag and clears pending attachments`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val context = RuntimeEnvironment.getApplication()
            val bridge = GeckoSessionBridge(
                appContext = context,
                runtime = Lazy { error("runtime unused") },
                appScope = scope,
                ioDispatcher = Dispatchers.Unconfined,
                interactionQueue = TabScopedInteractionQueue(),
                downloadHandoffHandler = DownloadHandoffHandler(
                    appContext = context,
                    ioDispatcher = Dispatchers.Unconfined,
                ),
                sessionPermissionStore = SessionPermissionStore(),
                networkMeteredChecker = NetworkMeteredChecker { false },
                externalUriEvents = MutableSharedFlow(),
                userMessages = MutableSharedFlow(),
                runOnMainThread = { it() },
            )
            var invoked = false
            bridge.enqueuePendingZoomAttachmentForTest { invoked = true }
            assertEquals(1, bridge.pendingZoomAttachmentCount())

            bridge.handleZoomExtensionResult(null)

            assertFalse(bridge.isZoomExtensionRequested())
            assertEquals(0, bridge.pendingZoomAttachmentCount())
            assertFalse(invoked)
        } finally {
            scope.cancel()
        }
    }
}
