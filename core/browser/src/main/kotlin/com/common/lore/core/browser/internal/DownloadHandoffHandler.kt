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

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.getSystemService
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.model.browser.BrowserInteractionRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.WebResponse
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import javax.inject.Inject

/**
 * Hands off confirmed web downloads to Android's [DownloadManager] (for HTTP/HTTPS) or
 * [MediaStore.Downloads] stream copy (for `blob:`/`data:` payloads).
 */
internal class DownloadHandoffHandler @Inject constructor(
    @ApplicationContext private val appContext: Context,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher,
) {

    suspend fun startDownload(
        request: BrowserInteractionRequest.DownloadConfirmation,
        response: WebResponse,
    ): Result<String> = withContext(ioDispatcher) {
        runCatching {
            val scheme = Uri.parse(request.url).scheme?.lowercase(Locale.ROOT)
            if (scheme == "http" || scheme == "https") {
                enqueueSystemDownload(request, response)
                closeBodyQuietly(response)
            } else {
                writeResponseStreamToDownloads(request, response)
            }
            "Downloading ${request.fileName}"
        }.onFailure {
            closeBodyQuietly(response)
        }
    }

    suspend fun discardDownload(response: WebResponse) = withContext(ioDispatcher) {
        closeBodyQuietly(response)
    }

    private fun enqueueSystemDownload(
        request: BrowserInteractionRequest.DownloadConfirmation,
        response: WebResponse,
    ) {
        val downloadManager = appContext.getSystemService<DownloadManager>()
            ?: error("DownloadManager unavailable")

        val androidRequest = DownloadManager.Request(Uri.parse(request.url))
            .setTitle(request.fileName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, request.fileName)

        request.mimeType?.takeIf { it.isNotBlank() }?.let { androidRequest.setMimeType(it) }

        response.headerIgnoreCase("User-Agent")?.let {
            androidRequest.addRequestHeader("User-Agent", it)
        }
        response.headerIgnoreCase("Cookie")?.let {
            androidRequest.addRequestHeader("Cookie", it)
        }
        response.headerIgnoreCase("Referer")?.let {
            androidRequest.addRequestHeader("Referer", it)
        }

        downloadManager.enqueue(androidRequest)
    }

    private fun writeResponseStreamToDownloads(
        request: BrowserInteractionRequest.DownloadConfirmation,
        response: WebResponse,
    ) {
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

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    body.use { input -> input.copyTo(out) }
                } ?: error("Failed to open download output stream")
            } finally {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir =
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }
            val target = File(downloadsDir, request.fileName)
            FileOutputStream(target).use { out ->
                body.use { input -> input.copyTo(out) }
            }
        }
    }

    private fun closeBodyQuietly(response: WebResponse) {
        runCatching { response.body?.close() }
    }

    private fun WebResponse.headerIgnoreCase(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
}
