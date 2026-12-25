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

import com.common.oops.core.model.update.UpdateError
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Test
import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GithubReleaseNetworkDataSourceTest {

    private class SingleResponseServer(
        private val status: Int,
        private val body: String,
        private val closeWithoutResponse: Boolean = false,
    ) : Closeable {
        private val serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        private val executor = Executors.newSingleThreadExecutor()
        val port: Int get() = serverSocket.localPort

        @Volatile
        var capturedRequestLines: List<String> = emptyList()

        init {
            executor.execute {
                try {
                    serverSocket.accept().use { client ->
                        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                        val lines = mutableListOf<String>()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            lines += line
                        }
                        capturedRequestLines = lines
                        if (!closeWithoutResponse) {
                            val bytes = body.toByteArray(Charsets.UTF_8)
                            val writer = PrintWriter(client.getOutputStream(), false)
                            writer.print("HTTP/1.1 $status Status\r\n")
                            writer.print("Content-Type: application/json\r\n")
                            writer.print("Content-Length: ${bytes.size}\r\n")
                            writer.print("Connection: close\r\n\r\n")
                            writer.flush()
                            client.getOutputStream().write(bytes)
                            client.getOutputStream().flush()
                        }
                    }
                } catch (_: Throwable) {
                    // Test server tolerates client disconnect.
                }
            }
        }

        override fun close() {
            runCatching { serverSocket.close() }
            executor.shutdownNow()
        }
    }

    private fun newDataSource(port: Int): GithubReleaseNetworkDataSource {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
        val dataSource = GithubReleaseNetworkDataSource(
            callFactory = OkHttpClient(),
            json = json,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
        dataSource.apiBaseUrl = "http://127.0.0.1:$port"
        return dataSource
    }

    private val fixtureReleases = """
        [
          {
            "tag_name": "android-v1.2.0",
            "draft": false,
            "prerelease": false,
            "published_at": "2026-12-20T10:00:00Z",
            "html_url": "https://github.com/Gemoed/oops/releases/tag/android-v1.2.0",
            "assets": [
              {
                "name": "Oops-1.2.0-arm64-v8a.apk",
                "browser_download_url": "https://github.com/Gemoed/oops/releases/download/android-v1.2.0/Oops-1.2.0-arm64-v8a.apk",
                "size": 123456,
                "digest": "sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
              },
              {
                "name": "Oops-1.2.0-arm64-v8a.apk.sha256",
                "browser_download_url": "https://github.com/Gemoed/oops/releases/download/android-v1.2.0/Oops-1.2.0-arm64-v8a.apk.sha256",
                "size": 64
              }
            ]
          }
        ]
    """.trimIndent()

    @Test
    fun `sends anonymous GitHub API request with required headers and parses releases`() = runTest {
        SingleResponseServer(200, fixtureReleases).use { server ->
            val dataSource = newDataSource(server.port)
            val result = dataSource.fetchReleases("Gemoed/oops", "Oops-Android/1.0.0")
            assertTrue(result is GithubReleasesResult.Success)
            val release = result.releases.single()
            assertEquals("android-v1.2.0", release.tagName)
            assertEquals("1.2.0", release.versionName)
            assertFalse(release.isDraft)
            assertFalse(release.isPrerelease)
            assertEquals("https://github.com/Gemoed/oops/releases/tag/android-v1.2.0", release.htmlUrl)
            assertEquals(
                java.time.Instant.parse("2026-12-20T10:00:00Z").toEpochMilli(),
                release.publishedAtEpochMs,
            )
            assertEquals(2, release.assets.size)
            val apk = release.assets.first()
            assertEquals("Oops-1.2.0-arm64-v8a.apk", apk.name)
            assertEquals(123456L, apk.sizeBytes)
            assertEquals(
                "sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                apk.digestSha256,
            )

            val requestLines = server.capturedRequestLines
            assertTrue(requestLines.isNotEmpty())
            assertEquals("GET /repos/Gemoed/oops/releases?per_page=100 HTTP/1.1", requestLines.first())
            val headers = requestLines.drop(1).associate { line ->
                val index = line.indexOf(':')
                line.substring(0, index).trim().lowercase() to line.substring(index + 1).trim()
            }
            assertEquals("application/vnd.github+json", headers["accept"])
            assertEquals("2022-11-28", headers["x-github-api-version"])
            assertEquals("Oops-Android/1.0.0", headers["user-agent"])
            assertFalse("authorization" in headers)
        }
    }

    @Test
    fun `classifies rate limit and server errors`() = runTest {
        SingleResponseServer(403, "{}").use { server ->
            assertEquals(
                GithubReleasesResult.Failure(UpdateError.RATE_LIMITED),
                newDataSource(server.port).fetchReleases("Gemoed/oops", "Oops-Android/1.0.0"),
            )
        }
        SingleResponseServer(429, "{}").use { server ->
            assertEquals(
                GithubReleasesResult.Failure(UpdateError.RATE_LIMITED),
                newDataSource(server.port).fetchReleases("Gemoed/oops", "Oops-Android/1.0.0"),
            )
        }
        SingleResponseServer(503, "{}").use { server ->
            assertEquals(
                GithubReleasesResult.Failure(UpdateError.SERVER_ERROR),
                newDataSource(server.port).fetchReleases("Gemoed/oops", "Oops-Android/1.0.0"),
            )
        }
        SingleResponseServer(404, "{}").use { server ->
            assertEquals(
                GithubReleasesResult.Failure(UpdateError.SERVER_ERROR),
                newDataSource(server.port).fetchReleases("Gemoed/oops", "Oops-Android/1.0.0"),
            )
        }
    }

    @Test
    fun `classifies malformed json and network failures`() = runTest {
        SingleResponseServer(200, "not-json").use { server ->
            assertEquals(
                GithubReleasesResult.Failure(UpdateError.MALFORMED_METADATA),
                newDataSource(server.port).fetchReleases("Gemoed/oops", "Oops-Android/1.0.0"),
            )
        }
        SingleResponseServer(200, """[{"draft":false}]""").use { server ->
            assertEquals(
                GithubReleasesResult.Failure(UpdateError.MALFORMED_METADATA),
                newDataSource(server.port).fetchReleases("Gemoed/oops", "Oops-Android/1.0.0"),
            )
        }
        SingleResponseServer(200, "[]", closeWithoutResponse = true).use { server ->
            assertEquals(
                GithubReleasesResult.Failure(UpdateError.OFFLINE),
                newDataSource(server.port).fetchReleases("Gemoed/oops", "Oops-Android/1.0.0"),
            )
        }
        val closedPort = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        assertEquals(
            GithubReleasesResult.Failure(UpdateError.OFFLINE),
            newDataSource(closedPort).fetchReleases("Gemoed/oops", "Oops-Android/1.0.0"),
        )
    }

    @Test
    fun `empty release list parses successfully`() = runTest {
        SingleResponseServer(200, "[]").use { server ->
            val result = newDataSource(server.port).fetchReleases("Gemoed/oops", "Oops-Android/1.0.0")
            assertNotNull(result as? GithubReleasesResult.Success)
            assertTrue(result.releases.isEmpty())
        }
    }
}
