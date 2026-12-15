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

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.model.browser.DownloadFailureReason
import com.common.oops.core.model.browser.DownloadRecord
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Executes resumable OkHttp downloads using Fenix's `Range` / `If-Range` / `.part` staging
 * strategy, publishing completed files to `MediaStore.Downloads` (API 29+) or
 * `Environment.DIRECTORY_DOWNLOADS` (API 24–28) with unique filename conflict resolution.
 */
@Singleton
class DownloadTransferRunner @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val callFactory: Call.Factory,
    private val downloadRepository: DownloadRepository,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val transferCallFactory: Call.Factory by lazy {
        (callFactory as? OkHttpClient)
            ?.newBuilder()
            ?.followRedirects(false)
            ?.followSslRedirects(false)
            ?.build()
            ?: callFactory
    }

    suspend fun executeTransfer(
        downloadId: String,
        headers: Map<String, String> = emptyMap(),
    ): Result<String> = withContext(ioDispatcher) {
        val record = downloadRepository.getDownload(downloadId)
            ?: return@withContext Result.failure(IllegalStateException("Download not found: $downloadId"))
        val partFile = partialFileFor(downloadId, record.partialFilePath)
        val existingOffset = if (partFile.exists()) partFile.length() else 0L

        val attemptingResume = existingOffset > 0L && record.supportsRanges

        try {
            var currentUrl = record.url
            var currentHeaders = headers.filterKeys { it.isNotBlank() }
            var redirectCount = 0
            var activeCall: Call? = null
            var activeResponse: Response? = null

            while (true) {
                val requestBuilder = Request.Builder().url(currentUrl)
                currentHeaders.forEach { (name, value) ->
                    if (value.isNotBlank()) {
                        requestBuilder.header(name, value)
                    }
                }
                if (attemptingResume) {
                    requestBuilder.header("Range", "bytes=$existingOffset-")
                    record.eTag?.takeIf { it.isNotBlank() }?.let { requestBuilder.header("If-Range", it) }
                }
                val candidateCall = transferCallFactory.newCall(requestBuilder.build())
                val candidateResponse = candidateCall.awaitResponse()
                if (candidateResponse.isRedirect) {
                    val location = candidateResponse.header("Location")
                    val resolvedNext = location?.let { loc ->
                        currentUrl.toHttpUrlOrNull()?.resolve(loc)?.toString()
                    }
                    candidateResponse.close()
                    if (resolvedNext.isNullOrBlank() || redirectCount >= MAX_REDIRECTS) {
                        downloadRepository.markFailed(downloadId, DownloadFailureReason.SERVER_ERROR)
                        return@withContext Result.failure(IOException("Too many or invalid redirects"))
                    }
                    currentHeaders = stripSensitiveHeadersOnRedirect(currentHeaders, currentUrl, resolvedNext)
                    currentUrl = resolvedNext
                    redirectCount++
                    continue
                }
                activeCall = candidateCall
                activeResponse = candidateResponse
                break
            }

            activeResponse.use { response ->
                if (!response.isSuccessful && response.code != HttpURLConnection.HTTP_PARTIAL) {
                    downloadRepository.markFailed(downloadId, DownloadFailureReason.SERVER_ERROR)
                    return@withContext Result.failure(IOException("HTTP ${response.code}"))
                }

                val isPartial = response.code == HttpURLConnection.HTTP_PARTIAL
                val contentRangeStart = if (isPartial) {
                    parseContentRangeStart(response.header("Content-Range"))
                } else {
                    null
                }
                if (attemptingResume && isPartial && contentRangeStart != existingOffset) {
                    downloadRepository.markFailed(downloadId, DownloadFailureReason.SERVER_ERROR)
                    return@withContext Result.failure(IOException("Unexpected Content-Range start"))
                }

                val resumeAppend = attemptingResume && isPartial
                var bytesCopied = if (resumeAppend) existingOffset else 0L
                if (!resumeAppend && partFile.exists()) {
                    partFile.delete()
                }
                partFile.parentFile?.mkdirs()

                val totalBytes = resolveTotalBytes(
                    isPartial = isPartial,
                    contentRangeHeader = response.header("Content-Range"),
                    contentLengthHeader = response.header("Content-Length"),
                    existingOffset = bytesCopied,
                ) ?: record.totalBytes
                val eTag = response.header("ETag") ?: record.eTag
                val acceptRanges = response.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true || isPartial

                downloadRepository.updateTransferMetadata(
                    downloadId = downloadId,
                    partialFilePath = partFile.absolutePath,
                    totalBytes = totalBytes,
                    eTag = eTag,
                    supportsRanges = acceptRanges,
                )

                val body = response.body ?: run {
                    downloadRepository.markFailed(downloadId, DownloadFailureReason.NETWORK_ERROR)
                    return@withContext Result.failure(IOException("Empty response body"))
                }

                val buffer = ByteArray(BUFFER_SIZE)
                var lastProgressEmitMs = 0L
                val cancelHandle = coroutineContext.job.invokeOnCompletion { activeCall?.cancel() }
                try {
                    body.byteStream().use { input ->
                        FileOutputStream(partFile, resumeAppend).use { output ->
                            while (coroutineContext.isActive) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                bytesCopied += read
                                val now = System.currentTimeMillis()
                                if (now - lastProgressEmitMs >= PROGRESS_EMIT_INTERVAL_MS) {
                                    lastProgressEmitMs = now
                                    downloadRepository.updateProgress(downloadId, bytesCopied, totalBytes)
                                }
                            }
                            output.flush()
                        }
                    }
                } finally {
                    cancelHandle.dispose()
                }

                if (!coroutineContext.isActive) {
                    throw CancellationException("Download paused or cancelled")
                }

                val destinationUri = publishCompletedFile(record, partFile)
                runCatching { partFile.delete() }
                downloadRepository.markCompleted(
                    downloadId = downloadId,
                    destinationUri = destinationUri,
                    bytesDownloaded = bytesCopied,
                    totalBytes = totalBytes ?: bytesCopied,
                )
                Result.success(destinationUri)
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (io: IOException) {
            val reason = if (io.message?.contains("ENOSPC", ignoreCase = true) == true ||
                io.message?.contains("No space", ignoreCase = true) == true
            ) {
                DownloadFailureReason.INSUFFICIENT_STORAGE
            } else {
                DownloadFailureReason.NETWORK_ERROR
            }
            downloadRepository.markFailed(downloadId, reason)
            Result.failure(io)
        } catch (t: Throwable) {
            downloadRepository.markFailed(downloadId, DownloadFailureReason.UNKNOWN)
            Result.failure(t)
        }
    }

    private fun partialFileFor(downloadId: String, existingPath: String?): File {
        if (!existingPath.isNullOrBlank()) {
            return File(existingPath)
        }
        val stagingDir = File(appContext.filesDir, STAGING_DIR_NAME)
        return File(stagingDir, "$downloadId.part")
    }

    private fun publishCompletedFile(record: DownloadRecord, partFile: File): String {
        val mime = record.mimeType ?: "application/octet-stream"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, record.fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IOException("Unable to create MediaStore download entry")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    partFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IOException("Failed to open MediaStore output stream")
            } finally {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            return uri.toString()
        } else {
            val hasLegacyWritePermission = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED

            @Suppress("DEPRECATION")
            val downloadsDir = if (hasLegacyWritePermission) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            } else {
                appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: File(appContext.filesDir, "downloads")
            }
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            val target = resolveUniqueLegacyFile(downloadsDir, record.fileName)
            FileOutputStream(target).use { out ->
                partFile.inputStream().use { input -> input.copyTo(out) }
            }
            return target.toURI().toString()
        }
    }

    private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    if (cont.isActive) {
                        cont.resume(response)
                    } else {
                        response.close()
                    }
                }
            },
        )
    }

    companion object {
        private const val BUFFER_SIZE = 8_192
        private const val PROGRESS_EMIT_INTERVAL_MS = 250L
        private const val STAGING_DIR_NAME = "oops_downloads"
        private const val MAX_REDIRECTS = 10
        private val SENSITIVE_REDIRECT_HEADERS = setOf("cookie", "referer", "authorization")

        internal fun shouldStripSensitiveHeadersOnRedirect(fromUrl: String, toUrl: String): Boolean {
            val from = fromUrl.toHttpUrlOrNull() ?: return true
            val to = toUrl.toHttpUrlOrNull() ?: return true
            val hostChanged = !from.host.equals(to.host, ignoreCase = true) || from.port != to.port
            val protocolDowngrade = from.isHttps && !to.isHttps
            return hostChanged || protocolDowngrade
        }

        internal fun stripSensitiveHeadersOnRedirect(
            headers: Map<String, String>,
            fromUrl: String,
            toUrl: String,
        ): Map<String, String> = if (shouldStripSensitiveHeadersOnRedirect(fromUrl, toUrl)) {
            headers.filterKeys { it.lowercase() !in SENSITIVE_REDIRECT_HEADERS }
        } else {
            headers
        }

        internal fun parseContentRangeStart(header: String?): Long? {
            if (header.isNullOrBlank()) return null
            val bytesIdx = header.indexOf("bytes ", ignoreCase = true)
            if (bytesIdx < 0) return null
            val rangePart = header.substring(bytesIdx + "bytes ".length).substringBefore('-').trim()
            return rangePart.toLongOrNull()
        }

        internal fun resolveTotalBytes(
            isPartial: Boolean,
            contentRangeHeader: String?,
            contentLengthHeader: String?,
            existingOffset: Long,
        ): Long? {
            if (isPartial && !contentRangeHeader.isNullOrBlank()) {
                val totalPart = contentRangeHeader.substringAfter('/', "").trim()
                totalPart.toLongOrNull()?.let { return it }
            }
            val contentLength = contentLengthHeader?.trim()?.toLongOrNull() ?: return null
            return if (isPartial) existingOffset + contentLength else contentLength
        }

        internal fun resolveUniqueLegacyFile(directory: File, desiredName: String): File {
            var candidate = File(directory, desiredName)
            if (!candidate.exists()) return candidate
            val dotIndex = desiredName.lastIndexOf('.')
            val base = if (dotIndex > 0) desiredName.substring(0, dotIndex) else desiredName
            val ext = if (dotIndex > 0) desiredName.substring(dotIndex) else ""
            var suffix = 1
            while (candidate.exists()) {
                candidate = File(directory, "$base ($suffix)$ext")
                suffix++
            }
            return candidate
        }
    }
}
