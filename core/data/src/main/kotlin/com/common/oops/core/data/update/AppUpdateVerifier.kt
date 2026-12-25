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

import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.model.update.UpdateError
import com.common.oops.core.model.update.UpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface UpdateVerificationResult {
    data object Verified : UpdateVerificationResult
    data class Failed(
        val error: UpdateError,
        val retryable: Boolean = true,
    ) : UpdateVerificationResult
}

interface UpdateVerifierPort {
    suspend fun verify(
        apkFile: File,
        info: UpdateInfo,
        checksumUrl: String? = null,
    ): UpdateVerificationResult
}

/**
 * Verifies a downloaded update APK against its published `.sha256` asset and/or GitHub asset
 * digest. Streams the file through SHA-256 off the main thread and deletes the artifact on any
 * checksum failure so it can never be handed to the installer.
 */
@Singleton
class AppUpdateVerifier @Inject constructor(
    callFactory: Call.Factory,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : UpdateVerifierPort {
    private val anonymousCallFactory: Call.Factory by lazy {
        if (callFactory is OkHttpClient) {
            callFactory.newBuilder()
                .cookieJar(CookieJar.NO_COOKIES)
                .connectTimeout(CHECKSUM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(CHECKSUM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .callTimeout(CHECKSUM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
        } else {
            callFactory
        }
    }

    suspend fun verify(
        apkFile: File,
        info: UpdateInfo,
    ): UpdateVerificationResult = verify(apkFile, info, checksumUrl = null)

    override suspend fun verify(
        apkFile: File,
        info: UpdateInfo,
        checksumUrl: String?,
    ): UpdateVerificationResult = withContext(ioDispatcher) {
        if (!apkFile.isFile) {
            return@withContext UpdateVerificationResult.Failed(UpdateError.DOWNLOAD_FAILED)
        }
        val digestHex = parseOptionalDigestHex(info.sha256Hex)
        if (info.sha256Hex != null && digestHex == null) {
            // A malformed published digest is treated as absent unless the .sha256 asset works,
            // but a non-blank malformed field is a metadata problem.
            deleteArtifact(apkFile)
            return@withContext UpdateVerificationResult.Failed(UpdateError.MALFORMED_METADATA)
        }

        val resolvedChecksumUrl = checksumUrl ?: "${info.apkUrl}.sha256"
        val assetFetch = fetchChecksumText(resolvedChecksumUrl)
        val assetHash = when {
            assetFetch.text != null -> parseChecksumHex(assetFetch.text)
            else -> null
        }
        if (assetFetch.text != null && assetHash == null) {
            deleteArtifact(apkFile)
            return@withContext UpdateVerificationResult.Failed(UpdateError.MALFORMED_METADATA)
        }
        if (assetHash != null && digestHex != null && assetHash != digestHex) {
            deleteArtifact(apkFile)
            return@withContext UpdateVerificationResult.Failed(UpdateError.MALFORMED_METADATA)
        }

        val expectedHash = assetHash ?: digestHex
        if (expectedHash == null) {
            deleteArtifact(apkFile)
            return@withContext UpdateVerificationResult.Failed(UpdateError.CHECKSUM_MISSING)
        }

        val actualHash = computeSha256Hex(apkFile)
            ?: run {
                deleteArtifact(apkFile)
                return@withContext UpdateVerificationResult.Failed(UpdateError.CHECKSUM_MISMATCH)
            }
        val matches = MessageDigest.isEqual(
            expectedHash.toByteArray(Charsets.US_ASCII),
            actualHash.toByteArray(Charsets.US_ASCII),
        )
        if (!matches) {
            deleteArtifact(apkFile)
            UpdateVerificationResult.Failed(UpdateError.CHECKSUM_MISMATCH)
        } else {
            UpdateVerificationResult.Verified
        }
    }

    internal suspend fun computeSha256Hex(file: File): String? = withContext(ioDispatcher) {
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(BUFFER_SIZE_BYTES)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString(separator = "") { byte ->
                "%02x".format(Locale.ROOT, byte.toInt() and 0xFF)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            null
        }
    }

    internal fun parseChecksumHex(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val firstToken = trimmed.split(WHITESPACE_REGEX, limit = 2).firstOrNull().orEmpty()
        return if (HEX_64_REGEX.matches(firstToken)) firstToken.lowercase(Locale.ROOT) else null
    }

    internal fun parseOptionalDigestHex(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        val digestMatch = GITHUB_DIGEST_REGEX.matchEntire(trimmed)
        if (digestMatch != null) return digestMatch.groupValues[1].lowercase(Locale.ROOT)
        return if (HEX_64_REGEX.matches(trimmed)) trimmed.lowercase(Locale.ROOT) else null
    }

    private data class ChecksumFetch(
        val text: String?,
        val failed: Boolean,
    )

    private suspend fun fetchChecksumText(url: String): ChecksumFetch {
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return ChecksumFetch(text = null, failed = true)
        }
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "text/plain")
                .get()
                .build()
            anonymousCallFactory.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return ChecksumFetch(text = null, failed = true)
                val body = response.body
                val declaredLength = body.contentLength()
                if (declaredLength > MAX_CHECKSUM_BYTES) {
                    return ChecksumFetch(text = null, failed = true)
                }
                val buffer = ByteArray(MAX_CHECKSUM_BYTES + 1)
                var total = 0
                body.byteStream().use { input ->
                    while (total < buffer.size) {
                        val read = input.read(buffer, total, buffer.size - total)
                        if (read <= 0) break
                        total += read
                    }
                }
                if (total > MAX_CHECKSUM_BYTES) {
                    return ChecksumFetch(text = null, failed = true)
                }
                ChecksumFetch(
                    text = String(buffer, 0, total, Charsets.UTF_8),
                    failed = false,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            ChecksumFetch(text = null, failed = true)
        } catch (_: Throwable) {
            ChecksumFetch(text = null, failed = true)
        }
    }

    private fun deleteArtifact(file: File) {
        runCatching { file.delete() }
    }

    private companion object {
        const val CHECKSUM_TIMEOUT_SECONDS = 15L
        const val MAX_CHECKSUM_BYTES = 4096
        const val BUFFER_SIZE_BYTES = 256 * 1024
        val HEX_64_REGEX = Regex("^[0-9a-fA-F]{64}$")
        val GITHUB_DIGEST_REGEX = Regex("^sha256:([0-9a-fA-F]{64})$")
        val WHITESPACE_REGEX = Regex("\\s+")
    }
}
