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
package com.common.oops.feature.downloads.impl

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.common.oops.core.model.browser.DownloadRecord
import java.io.File

internal fun resolveShareableUri(context: Context, uriString: String): Uri? {
    val parsed = Uri.parse(uriString)
    return if ("file".equals(parsed.scheme, ignoreCase = true)) {
        val path = parsed.path?.takeIf { it.isNotBlank() } ?: return null
        runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
        }.getOrNull()
    } else {
        parsed
    }
}

internal fun openDownloadUri(context: Context, record: DownloadRecord): Boolean {
    val uriStr = record.destinationUri ?: return false
    val uri = resolveShareableUri(context, uriStr) ?: return false
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, record.mimeType ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

internal fun shareDownloadUris(context: Context, records: List<DownloadRecord>) {
    val shareable = records.mapNotNull { record ->
        val uriStr = record.destinationUri ?: return@mapNotNull null
        val uri = resolveShareableUri(context, uriStr) ?: return@mapNotNull null
        record to uri
    }
    if (shareable.isEmpty()) return

    runCatching {
        if (shareable.size == 1) {
            val (record, uri) = shareable.first()
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = record.mimeType ?: "*/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, record.fileName))
        } else {
            val uris = ArrayList(shareable.map { it.second })
            val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, null))
        }
    }
}

internal fun resolveDownloadLocationDescription(
    context: Context,
    record: DownloadRecord,
): String? {
    val uriStr = record.destinationUri
    if (!uriStr.isNullOrBlank()) {
        val parsed = Uri.parse(uriStr)
        if ("file".equals(parsed.scheme, ignoreCase = true)) {
            return parsed.path ?: uriStr
        }
        if ("content".equals(parsed.scheme, ignoreCase = true)) {
            val queried = queryMediaStoreLocation(context, parsed, record.fileName)
            if (!queried.isNullOrBlank()) return queried
            return "${Environment.DIRECTORY_DOWNLOADS}/${record.fileName}"
        }
        return uriStr
    }
    return record.partialFilePath
}

private fun queryMediaStoreLocation(
    context: Context,
    uri: Uri,
    fallbackFileName: String,
): String? = runCatching {
    val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        arrayOf(
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.DISPLAY_NAME,
        )
    } else {
        arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
    }
    context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
        val displayName = if (nameIdx >= 0) cursor.getString(nameIdx) else fallbackFileName
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pathIdx = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val relativePath = if (pathIdx >= 0) cursor.getString(pathIdx) else null
            if (!relativePath.isNullOrBlank()) {
                val normalized = relativePath.trimEnd('/')
                return@use "$normalized/$displayName"
            }
        }
        "${Environment.DIRECTORY_DOWNLOADS}/$displayName"
    }
}.getOrNull()

internal fun openDownloadsFolder(context: Context) {
    runCatching {
        val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
