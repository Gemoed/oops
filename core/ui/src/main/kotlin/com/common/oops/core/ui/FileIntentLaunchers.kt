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
package com.common.oops.core.ui

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File

/**
 * Resolves a safe MIME type for opening/sharing a downloaded file, falling back to
 * [MimeTypeMap] extension lookup when [mimeType] is null, blank, or generic
 * (`application/octet-stream` or wildcard), matching Firefox `android-components`.
 */
fun getSafeContentType(
    mimeType: String?,
    fileName: String,
    extensionToMimeType: (String) -> String? = { ext ->
        runCatching { MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) }.getOrNull()
    },
): String {
    val normalized = mimeType?.trim()?.takeIf {
        it.isNotEmpty() &&
            !it.equals("application/octet-stream", ignoreCase = true) &&
            it != "*/*"
    }
    if (normalized != null) return normalized

    val ext = fileName.substringAfterLast('.', "").lowercase()
    if (ext.isNotEmpty()) {
        val fromExt = extensionToMimeType(ext)
        if (!fromExt.isNullOrBlank()) return fromExt
    }
    return "*/*"
}

fun resolveShareableUri(context: Context, uriString: String): Uri? {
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

fun openDownloadUri(
    context: Context,
    uriString: String?,
    mimeType: String?,
    fileName: String,
): Result<Unit> {
    if (uriString.isNullOrBlank()) {
        return Result.failure(IllegalArgumentException("Missing destination URI"))
    }
    val uri = resolveShareableUri(context, uriString)
        ?: return Result.failure(IllegalArgumentException("Unresolvable URI: $uriString"))
    val safeContentType = getSafeContentType(mimeType = mimeType, fileName = fileName)
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, safeContentType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

fun shareDownloadUris(
    context: Context,
    items: List<Pair<String, String?>>,
    chooserTitle: String? = null,
): Boolean {
    val shareable = items.mapNotNull { (uriStr, mimeType) ->
        val uri = resolveShareableUri(context, uriStr) ?: return@mapNotNull null
        uri to mimeType
    }
    if (shareable.isEmpty()) return false

    return runCatching {
        if (shareable.size == 1) {
            val (uri, mimeType) = shareable.first()
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType?.takeIf { it.isNotBlank() } ?: "*/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } else {
            val uris = ArrayList(shareable.map { it.first })
            val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
        true
    }.getOrDefault(false)
}

fun openDownloadsFolder(context: Context): Boolean = runCatching {
    val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
    true
}.getOrDefault(false)
