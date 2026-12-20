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
package com.common.oops.core.network

import com.common.oops.core.model.data.BangCatalogSource
import com.common.oops.core.model.data.BangCategory
import com.common.oops.core.network.model.BangCatalogParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BangCatalogParserTest {

    private val parser = BangCatalogParser(Json { ignoreUnknownKeys = true })

    @Test
    fun `parseToSnapshot validates entries, normalizes triggers, and classifies AI category`() {
        val raw = """
            [
              {"s":"Wikipedia","ts":["W","wiki"],"u":"https://en.wikipedia.org/w/index.php?search={searchTerms}"},
              {"s":"ChatGPT","ts":["chatgpt","gpt"],"u":"https://chatgpt.com/?q={searchTerms}","sc":"ai"},
              {"s":"","ts":["bad1"],"u":"https://example.com/?q={searchTerms}"},
              {"s":"BadScheme","ts":["bad2"],"u":"javascript:alert(1)"},
              {"s":"EmptyTriggers","ts":[],"u":"https://example.com/?q={searchTerms}"},
              {"s":"Duplicate","ts":["w"],"u":"https://duplicate.example.com/?q={searchTerms}"}
            ]
        """.trimIndent()

        val snapshot = parser.parseToSnapshot(raw, BangCatalogSource.REMOTE)
        assertNotNull(snapshot)
        assertEquals(BangCatalogSource.REMOTE, snapshot.source)
        assertEquals("Wikipedia", snapshot.byTrigger["w"]?.siteName)
        assertEquals("Wikipedia", snapshot.byTrigger["wiki"]?.siteName)
        assertEquals(BangCategory.SEARCH, snapshot.byTrigger["w"]?.category)
        assertEquals(BangCategory.AI, snapshot.byTrigger["chatgpt"]?.category)
        assertNull(snapshot.byTrigger["bad1"])
        assertNull(snapshot.byTrigger["bad2"])
    }

    @Test
    fun `parseToSnapshot rejects malformed or empty json`() {
        assertNull(parser.parseToSnapshot("not json", BangCatalogSource.REMOTE))
        assertNull(parser.parseToSnapshot("{}", BangCatalogSource.REMOTE))
        assertNull(parser.parseToSnapshot("[]", BangCatalogSource.REMOTE))
    }

    @Test
    fun `parseStreamToSnapshot streams entries without DOM tree and matches parseToSnapshot`() {
        val raw = """
            [
              {"s":"Wikipedia","ts":["W","wiki"],"u":"https://en.wikipedia.org/w/index.php?search={searchTerms}"},
              {"s":"ChatGPT","ts":["chatgpt","gpt"],"u":"https://chatgpt.com/?q={searchTerms}","sc":"ai"},
              {"s":"","ts":["bad1"],"u":"https://example.com/?q={searchTerms}"},
              {"s":"BadScheme","ts":["bad2"],"u":"javascript:alert(1)"}
            ]
        """.trimIndent()

        val streamed = parser.parseStreamToSnapshot(raw.byteInputStream(Charsets.UTF_8), BangCatalogSource.REMOTE)
        assertNotNull(streamed)
        assertEquals("Wikipedia", streamed.byTrigger["w"]?.siteName)
        assertEquals("Wikipedia", streamed.byTrigger["wiki"]?.siteName)
        assertEquals(BangCategory.AI, streamed.byTrigger["chatgpt"]?.category)
        assertNull(streamed.byTrigger["bad1"])
        assertNull(streamed.byTrigger["bad2"])
    }

    @Test
    fun `fetchCatalogToFile streams to disk and cleans up partial file on cap exceeded`() = runTest {
        val oversized = ByteArray(BangCatalogNetworkDataSource.MAX_PAYLOAD_BYTES.toInt() + 1024) { 'a'.code.toByte() }
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(oversized.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val dataSource = BangCatalogNetworkDataSource(
            callFactory = client,
            ioDispatcher = Dispatchers.Unconfined,
        )
        val tempFile = java.io.File.createTempFile("bangs_test_", ".tmp")
        try {
            val result = dataSource.fetchCatalogToFile(tempFile, "https://services.helium.imput.net/bangs.json")
            assertTrue(result.isFailure)
            assertTrue(!tempFile.exists())
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `network data source enforces 5 MB payload cap`() = runTest {
        val oversized = ByteArray(BangCatalogNetworkDataSource.MAX_PAYLOAD_BYTES.toInt() + 1024) { 'a'.code.toByte() }
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(oversized.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val dataSource = BangCatalogNetworkDataSource(
            callFactory = client,
            ioDispatcher = Dispatchers.Unconfined,
        )
        val result = dataSource.fetchCatalogJson("https://services.helium.imput.net/bangs.json")
        assertTrue(result.isFailure)
    }
}
