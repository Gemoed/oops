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
package com.common.oops.core.data.downloads

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadTransferRunnerTest {

    @Test
    fun `stripSensitiveHeadersOnRedirect strips Cookie, Referer, Authorization on cross-host or scheme downgrade`() {
        val headers = mapOf(
            "Cookie" to "session=secret",
            "Referer" to "https://a.example/form",
            "Authorization" to "Bearer token",
            "User-Agent" to "Oops/1.0",
        )

        val sameHostHttps = DownloadTransferRunner.stripSensitiveHeadersOnRedirect(
            headers = headers,
            fromUrl = "https://a.example/file1",
            toUrl = "https://a.example/cdn/file1",
        )
        assertEquals(headers, sameHostHttps)

        val crossHost = DownloadTransferRunner.stripSensitiveHeadersOnRedirect(
            headers = headers,
            fromUrl = "https://a.example/file1",
            toUrl = "https://b.cdn.example/file1",
        )
        assertFalse(crossHost.containsKey("Cookie"))
        assertFalse(crossHost.containsKey("Referer"))
        assertFalse(crossHost.containsKey("Authorization"))
        assertTrue(crossHost.containsKey("User-Agent"))

        val protocolDowngrade = DownloadTransferRunner.stripSensitiveHeadersOnRedirect(
            headers = headers,
            fromUrl = "https://a.example/file1",
            toUrl = "http://a.example/file1",
        )
        assertFalse(protocolDowngrade.containsKey("Cookie"))
        assertFalse(protocolDowngrade.containsKey("Referer"))
        assertFalse(protocolDowngrade.containsKey("Authorization"))
        assertTrue(protocolDowngrade.containsKey("User-Agent"))
    }

    @Test
    fun `parseContentRangeStart handles lowercase and uppercase units`() {
        assertEquals(512L, DownloadTransferRunner.parseContentRangeStart("bytes 512-1023/1024"))
        assertEquals(512L, DownloadTransferRunner.parseContentRangeStart("BYTES 512-1023/*"))
        assertEquals(null, DownloadTransferRunner.parseContentRangeStart(null))
        assertEquals(null, DownloadTransferRunner.parseContentRangeStart("bytes */1024"))
    }
}
