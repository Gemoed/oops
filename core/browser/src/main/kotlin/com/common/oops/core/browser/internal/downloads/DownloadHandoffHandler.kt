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
package com.common.oops.core.browser.internal.downloads

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.model.browser.BrowserDownloadEvent
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.model.browser.DownloadFailureReason
import com.common.oops.core.model.browser.EnqueueDownloadRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.WebResponse
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Routes confirmed web downloads into Oops's in-app Download Manager via [BrowserDownloadEvent]:
 * HTTP/HTTPS transfers enqueue into OkHttp-backed [DownloadTransferRunner], while `blob:`/`data:`
 * streams write directly from [WebResponse.body] to `MediaStore.Downloads`.
 */
@Singleton
internal class DownloadHandoffHandler @Inject constructor(
    @ApplicationContext private val appContext: Context,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher,
) {

    private val _downloadEvents = MutableSharedFlow<BrowserDownloadEvent>(extraBufferCapacity = 32)
    val downloadEvents: Flow<BrowserDownloadEvent> = _downloadEvents.asSharedFlow()

    fun emit(event: BrowserDownloadEvent) {
        _downloadEvents.tryEmit(event)
    }

    suspend fun startDownload(
        request: BrowserInteractionRequest.DownloadConfirmation,
        response: WebResponse,
        isPrivate: Boolean = false,
        emitEvent: (BrowserDownloadEvent) -> Unit = ::emit,
    ): Result<String> = withContext(ioDispatcher) {
        runCatching {
            val scheme = Uri.parse(request.url).scheme?.lowercase(Locale.ROOT)
            val safeFileName = DownloadUtils.sanitizeFileName(request.fileName, request.mimeType)
            val safeMimeType = DownloadUtils.sanitizeMimeType(request.mimeType)
            val downloadId = UUID.randomUUID().toString()
            when (scheme) {
                "http", "https" -> {
                    val headers = buildMap {
                        response.headerIgnoreCase("User-Agent")?.let { put("User-Agent", it) }
                        response.headerIgnoreCase("Cookie")?.let { put("Cookie", it) }
                        response.headerIgnoreCase("Referer")?.let { put("Referer", it) }
                    }
                    closeBodyQuietly(response)
                    emitEvent(
                        BrowserDownloadEvent.Enqueue(
                            EnqueueDownloadRequest(
                                id = downloadId,
                                fileName = safeFileName,
                                url = request.url,
                                mimeType = safeMimeType,
                                totalBytes = request.contentLengthBytes,
                                isPrivate = isPrivate,
                                headers = headers,
                            ),
                        ),
                    )
                }

                "data", "blob" -> {
                    val sanitizedRequest = request.copy(
                        fileName = safeFileName,
                        mimeType = safeMimeType,
                    )
                    val (uriString, bytesCopied) = writeResponseStreamToDownloads(sanitizedRequest, response)
                    emitEvent(
                        BrowserDownloadEvent.DirectCompleted(
                            id = downloadId,
                            fileName = safeFileName,
                            url = request.url,
                            mimeType = safeMimeType,
                            destinationUri = uriString,
                            bytesDownloaded = bytesCopied,
                            isPrivate = isPrivate,
                        ),
                    )
                }

                else -> {
                    closeBodyQuietly(response)
                    throw SecurityException("Unsupported download URI scheme: $scheme")
                }
            }
            "Downloading ${request.fileName}"
        }.onFailure {
            closeBodyQuietly(response)
            emitEvent(
                BrowserDownloadEvent.DirectFailed(
                    id = UUID.randomUUID().toString(),
                    fileName = request.fileName,
                    url = request.url,
                    mimeType = request.mimeType,
                    reason = DownloadFailureReason.UNKNOWN,
                    isPrivate = isPrivate,
                ),
            )
        }
    }

    fun enqueueDirectUrl(
        url: String,
        fileName: String?,
        isPrivate: Boolean,
        emitEvent: (BrowserDownloadEvent) -> Unit,
    ) {
        val scheme = Uri.parse(url).scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") {
            return
        }
        val resolvedName = DownloadUtils.sanitizeFileName(
            fileName = fileName?.takeIf { it.isNotBlank() }
                ?: DownloadUtils.extractFileNameFromUrl(contentDisposition = null, url = url, mimeType = null),
            fallbackMimeType = null,
        )
        emitEvent(
            BrowserDownloadEvent.Enqueue(
                EnqueueDownloadRequest(
                    id = UUID.randomUUID().toString(),
                    fileName = resolvedName,
                    url = url,
                    mimeType = null,
                    totalBytes = null,
                    isPrivate = isPrivate,
                ),
            ),
        )
    }

    suspend fun discardDownload(response: WebResponse) = withContext(ioDispatcher) {
        closeBodyQuietly(response)
    }

    private fun writeResponseStreamToDownloads(
        request: BrowserInteractionRequest.DownloadConfirmation,
        response: WebResponse,
    ): Pair<String, Long> {
        val body = response.body ?: error("Download body unavailable")
        val mime = request.mimeType ?: "application/octet-stream"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, request.fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: error("Unable to access Downloads directory")

            val copied = try {
                resolver.openOutputStream(uri)?.use { out ->
                    body.use { input -> input.copyTo(out) }
                } ?: error("Failed to open download output stream")
            } finally {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            return uri.toString() to copied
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
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }
            val safeName = DownloadUtils.sanitizeFileName(request.fileName, request.mimeType)
            val canonicalDownloadsDir = downloadsDir.canonicalFile
            val target = File(canonicalDownloadsDir, safeName).canonicalFile
            require(target.parentFile == canonicalDownloadsDir) {
                "Download target escapes Downloads directory"
            }
            val copied = FileOutputStream(target).use { out ->
                body.use { input -> input.copyTo(out) }
            }
            return target.toURI().toString() to copied
        }
    }

    private fun closeBodyQuietly(response: WebResponse) {
        runCatching { response.body?.close() }
    }

    private fun WebResponse.headerIgnoreCase(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
}
