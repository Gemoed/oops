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
package com.common.oops.core.data.update

import com.common.oops.core.model.update.UpdateError
import com.common.oops.core.model.update.UpdateInfo
import com.common.oops.core.testing.LocalHttpServer
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppUpdateVerifierTest {

    private fun tempApk(content: String = "apk-bytes"): File = Files.createTempFile("oops-update-", ".apk").toFile().apply {
        writeText(content)
    }

    private fun sha256Hex(content: String): String = MessageDigest.getInstance("SHA-256")
        .digest(content.toByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun info(
        apkUrl: String = "http://127.0.0.1:1/Oops-1.2.0-arm64-v8a.apk",
        sha256Hex: String? = null,
    ) = UpdateInfo(
        versionName = "1.2.0",
        tagName = "android-v1.2.0",
        abi = "arm64-v8a",
        apkAssetName = "Oops-1.2.0-arm64-v8a.apk",
        apkUrl = apkUrl,
        apkSizeBytes = 100L,
        sha256Hex = sha256Hex,
        releaseUrl = "https://github.com/Gemoed/oops/releases/tag/android-v1.2.0",
        publishedAtEpochMs = 1L,
    )

    private fun verifier(dispatcher: kotlinx.coroutines.CoroutineDispatcher): AppUpdateVerifier = AppUpdateVerifier(OkHttpClient(), dispatcher)

    @Test
    fun `raw lowercase hex checksum verifies streaming hash and keeps file`() = runTest {
        val apk = tempApk("hello-apk")
        val expected = sha256Hex("hello-apk")
        LocalHttpServer {
            LocalHttpServer.HttpResponse(200, expected)
        }.use { server ->
            val result = verifier(UnconfinedTestDispatcher(testScheduler)).verify(
                apkFile = apk,
                info = info(apkUrl = "${server.baseUrl}/Oops-1.2.0-arm64-v8a.apk"),
            )
            assertEquals(UpdateVerificationResult.Verified, result)
        }
        assertTrue(apk.isFile)
        apk.delete()
    }

    @Test
    fun `checksum file with filename and uppercase hex verifies`() = runTest {
        val apk = tempApk("content-2")
        val expected = sha256Hex("content-2").uppercase()
        LocalHttpServer {
            LocalHttpServer.HttpResponse(200, "$expected  Oops-1.2.0-arm64-v8a.apk\n")
        }.use { server ->
            val result = verifier(UnconfinedTestDispatcher(testScheduler)).verify(
                apkFile = apk,
                info = info(apkUrl = "${server.baseUrl}/Oops-1.2.0-arm64-v8a.apk"),
            )
            assertEquals(UpdateVerificationResult.Verified, result)
            assertEquals(1, server.requestCount)
            assertEquals("/Oops-1.2.0-arm64-v8a.apk.sha256", server.requests.single().path)
        }
        apk.delete()
    }

    @Test
    fun `checksum mismatch deletes artifact and never returns verified`() = runTest {
        val apk = tempApk("actual")
        LocalHttpServer {
            LocalHttpServer.HttpResponse(200, "0".repeat(64))
        }.use { server ->
            val result = verifier(UnconfinedTestDispatcher(testScheduler)).verify(
                apkFile = apk,
                info = info(apkUrl = "${server.baseUrl}/Oops-1.2.0-arm64-v8a.apk"),
            )
            assertTrue(result is UpdateVerificationResult.Failed)
            assertEquals(UpdateError.CHECKSUM_MISMATCH, result.error)
            assertTrue(result.retryable)
        }
        assertFalse(apk.isFile)
    }

    @Test
    fun `github digest is used when checksum asset fetch fails`() = runTest {
        val apk = tempApk("digest-content")
        val digest = sha256Hex("digest-content")
        LocalHttpServer {
            LocalHttpServer.HttpResponse(404, "missing")
        }.use { server ->
            val result = verifier(UnconfinedTestDispatcher(testScheduler)).verify(
                apkFile = apk,
                info = info(
                    apkUrl = "${server.baseUrl}/Oops-1.2.0-arm64-v8a.apk",
                    sha256Hex = digest,
                ),
            )
            assertEquals(UpdateVerificationResult.Verified, result)
        }
        assertTrue(apk.isFile)
        apk.delete()
    }

    @Test
    fun `sha256 prefixed digest is accepted`() = runTest {
        val apk = tempApk("prefixed-content")
        val digest = "sha256:${sha256Hex("prefixed-content")}"
        val result = verifier(UnconfinedTestDispatcher(testScheduler)).verify(
            apkFile = apk,
            info = info(apkUrl = "http://127.0.0.1:1/never.apk", sha256Hex = digest),
        )
        assertEquals(UpdateVerificationResult.Verified, result)
        apk.delete()
    }

    @Test
    fun `checksum asset conflicting with github digest fails as malformed metadata and deletes file`() = runTest {
        val apk = tempApk("conflict-content")
        val digest = "sha256:${sha256Hex("conflict-content")}"
        LocalHttpServer {
            LocalHttpServer.HttpResponse(200, "f".repeat(64))
        }.use { server ->
            val result = verifier(UnconfinedTestDispatcher(testScheduler)).verify(
                apkFile = apk,
                info = info(
                    apkUrl = "${server.baseUrl}/Oops-1.2.0-arm64-v8a.apk",
                    sha256Hex = digest,
                ),
            )
            assertTrue(result is UpdateVerificationResult.Failed)
            assertEquals(UpdateError.MALFORMED_METADATA, result.error)
        }
        assertFalse(apk.isFile)
    }

    @Test
    fun `missing checksum source fails with checksum missing and deletes file`() = runTest {
        val apk = tempApk("missing-checksum")
        LocalHttpServer {
            LocalHttpServer.HttpResponse(404, "missing")
        }.use { server ->
            val result = verifier(UnconfinedTestDispatcher(testScheduler)).verify(
                apkFile = apk,
                info = info(apkUrl = "${server.baseUrl}/Oops-1.2.0-arm64-v8a.apk", sha256Hex = null),
            )
            assertTrue(result is UpdateVerificationResult.Failed)
            assertEquals(UpdateError.CHECKSUM_MISSING, result.error)
        }
        assertFalse(apk.isFile)
    }

    @Test
    fun `missing apk file fails as download failure without network`() = runTest {
        val missing = File(System.getProperty("java.io.tmpdir"), "does-not-exist-${System.nanoTime()}.apk")
        val result = verifier(UnconfinedTestDispatcher(testScheduler)).verify(
            apkFile = missing,
            info = info(sha256Hex = "a".repeat(64)),
        )
        assertTrue(result is UpdateVerificationResult.Failed)
        assertEquals(UpdateError.DOWNLOAD_FAILED, result.error)
    }

    @Test
    fun `parsers accept raw hex filename line and github digest formats and reject junk`() {
        val verifier = verifier(UnconfinedTestDispatcher())
        val hex = "abcdef0123456789".repeat(4)
        assertEquals(hex, verifier.parseChecksumHex(hex))
        assertEquals(hex, verifier.parseChecksumHex("  ${hex.uppercase()}  Oops.apk\n"))
        assertEquals(hex, verifier.parseChecksumHex("$hex *Oops.apk"))
        assertNull(verifier.parseChecksumHex("not-a-checksum"))
        assertNull(verifier.parseChecksumHex("abc"))
        assertEquals(hex, verifier.parseOptionalDigestHex("sha256:${hex.uppercase()}"))
        assertEquals(hex, verifier.parseOptionalDigestHex(hex))
        assertNull(verifier.parseOptionalDigestHex("md5:$hex"))
        assertNull(verifier.parseOptionalDigestHex(null))
    }
}
