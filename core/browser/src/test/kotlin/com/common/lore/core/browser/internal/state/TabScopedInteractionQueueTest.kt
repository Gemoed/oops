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
package com.common.lore.core.browser.internal.state

import com.common.lore.core.model.browser.BrowserInteractionRequest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TabScopedInteractionQueueTest {

    @Test
    fun `cancelForTab cancels matching prompts and runs resource cleanup without disturbing other tabs`() {
        val queue = TabScopedInteractionQueue()
        var tab1Cancelled = false
        var tab1Cleaned = false
        var tab2Cancelled = false

        queue.enqueue(
            interaction = PendingInteraction.DownloadConfirmation(
                request = BrowserInteractionRequest.DownloadConfirmation(
                    requestId = "dl-1",
                    fileName = "archive.zip",
                    url = "https://example.com/archive.zip",
                    mimeType = "application/zip",
                    contentLengthBytes = 1024L,
                ),
                onResolve = { confirmed -> if (!confirmed) tab1Cancelled = true },
            ),
            tabId = "tab-1",
            origin = "https://example.com",
            cleanup = { tab1Cleaned = true },
        )
        queue.enqueue(
            interaction = PendingInteraction.ScriptAlert(
                request = BrowserInteractionRequest.ScriptAlert("al-2", "Hi", "Still here"),
                onDismiss = { tab2Cancelled = true },
            ),
            tabId = "tab-2",
            origin = "https://other.org",
        )

        queue.cancelForTab("tab-1")
        assertTrue(tab1Cancelled)
        assertTrue(tab1Cleaned)
        assertTrue(!tab2Cancelled)
        assertEquals("al-2", queue.current.value?.requestId)
    }

    @Test
    fun `cancelForNavigation keeps same-origin prompts and cancels cross-origin prompts`() {
        val queue = TabScopedInteractionQueue()
        var cancelledSame = false
        var cancelledCross = false

        queue.enqueue(
            interaction = PendingInteraction.ScriptAlert(
                request = BrowserInteractionRequest.ScriptAlert("same", "Title", "Body"),
                onDismiss = { cancelledSame = true },
            ),
            tabId = "tab-1",
            origin = "https://example.com",
        )
        queue.cancelForNavigation("tab-1", "https://example.com")
        assertTrue(!cancelledSame)
        assertEquals("same", queue.current.value?.requestId)

        queue.cancelForNavigation("tab-1", "https://evil.org")
        assertTrue(cancelledSame)
        assertNull(queue.current.value)

        queue.enqueue(
            interaction = PendingInteraction.ScriptConfirm(
                request = BrowserInteractionRequest.ScriptConfirm("cross", "Leave?", ""),
                onResolve = {},
                onCancel = { cancelledCross = true },
            ),
            tabId = "tab-1",
            origin = "https://evil.org",
        )
        queue.cancelForNavigation("tab-1", "https://another.net")
        assertTrue(cancelledCross)
        assertNull(queue.current.value)
    }
}
