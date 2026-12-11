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
package com.common.lore.core.browser.internal

import android.content.Context
import com.common.lore.core.browser.internal.downloads.DownloadHandoffHandler
import com.common.lore.core.browser.internal.downloads.DownloadUtils
import com.common.lore.core.model.browser.BrowserDownloadEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.WebResponse
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class DownloadHandoffHandlerTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun `sanitizeFileName strips BiDi overrides, traversal, control chars, and caps at 255`() {
        val malicious = "../../evil\u202Egpj.exe\u0000"
        val sanitized = DownloadUtils.sanitizeFileName(malicious, "image/jpeg")
        assertFalse(sanitized.contains(".."))
        assertFalse(sanitized.contains('/'))
        assertFalse(sanitized.contains('\\'))
        assertFalse(sanitized.contains('\u202E'))
        assertFalse(sanitized.contains('\u0000'))

        val longName = "a".repeat(300) + ".pdf"
        val capped = DownloadUtils.sanitizeFileName(longName, "application/pdf")
        assertEquals(255, capped.length)
        assertTrue(capped.endsWith(".pdf"))

        assertEquals("text/plain", DownloadUtils.sanitizeMimeType("text/plain; charset=utf-8"))
        assertNull(DownloadUtils.sanitizeMimeType("text/plain\r\nX-Injected: bad"))
    }

    @Test
    fun `startDownload closes WebResponse body and rejects disallowed URI schemes`() = runTest {
        val handler = DownloadHandoffHandler(context, Dispatchers.Unconfined)
        val closed = AtomicBoolean(false)
        val bodyStream = object : ByteArrayInputStream("secret".toByteArray()) {
            override fun close() {
                closed.set(true)
                super.close()
            }
        }
        val response = WebResponse.Builder("file:///etc/passwd")
            .statusCode(200)
            .body(bodyStream)
            .build()

        val events = mutableListOf<BrowserDownloadEvent>()
        val result = handler.startDownload(
            request = BrowserInteractionRequest.DownloadConfirmation(
                requestId = "req-1",
                fileName = "passwd",
                url = "file:///etc/passwd",
                mimeType = "text/plain",
                contentLengthBytes = 6L,
            ),
            response = response,
            isPrivate = false,
            emitEvent = events::add,
        )

        assertTrue(result.isFailure)
        assertTrue(closed.get())
        assertTrue(events.single() is BrowserDownloadEvent.DirectFailed)
    }
}
