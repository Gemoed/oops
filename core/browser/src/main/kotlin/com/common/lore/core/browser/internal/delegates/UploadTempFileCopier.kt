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
package com.common.lore.core.browser.internal.delegates

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

/**
 * Stages `content://`-backed file selections into `cacheDir/uploads` for GeckoView file upload
 * prompts and cleans up expired or completed temporary copies.
 */
internal object UploadTempFileCopier {

    private const val UPLOADS_DIR_NAME = "uploads"
    private const val DEFAULT_MAX_AGE_MS = 24 * 60 * 60 * 1000L

    fun toFileUri(context: Context, uri: Uri): Uri? {
        if (!"content".equals(uri.scheme?.lowercase(Locale.ROOT), ignoreCase = true)) {
            return null
        }
        val uploadDir = File(context.cacheDir, UPLOADS_DIR_NAME)
        if (!uploadDir.exists() && !uploadDir.mkdirs()) return null

        val resolver = context.contentResolver
        val rawName = queryDisplayName(resolver, uri)
            ?: generateFileName(extensionFromUri(resolver, uri))
        val sanitizedBase = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "_")
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .take(128)
            .ifBlank { "upload" }
        val safeName = "${UUID.randomUUID()}_$sanitizedBase"
        val targetFile = File(uploadDir, safeName)

        return if (copyUriToFile(resolver, uri, targetFile)) {
            Uri.fromFile(targetFile)
        } else {
            runCatching { targetFile.delete() }
            null
        }
    }

    fun deleteStagedFiles(uris: List<Uri>) {
        for (uri in uris) {
            if ("file".equals(uri.scheme, ignoreCase = true)) {
                val path = uri.path ?: continue
                runCatching { File(path).delete() }
            }
        }
    }

    fun cleanupStaleUploads(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        maxAgeMs: Long = DEFAULT_MAX_AGE_MS,
    ) {
        val uploadDir = File(context.cacheDir, UPLOADS_DIR_NAME)
        val files = uploadDir.listFiles() ?: return
        for (file in files) {
            if (file.isFile && nowMs - file.lastModified() >= maxAgeMs) {
                runCatching { file.delete() }
            }
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }.getOrNull()

    private fun extensionFromUri(resolver: ContentResolver, uri: Uri): String? {
        val mimeType = resolver.getType(uri) ?: return null
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
    }

    private fun generateFileName(extension: String?): String {
        val id = UUID.randomUUID().toString().replace("-", "")
        return if (extension.isNullOrBlank()) id else "$id.$extension"
    }

    private fun copyUriToFile(
        resolver: ContentResolver,
        uri: Uri,
        target: File,
    ): Boolean = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output)
            }
            true
        } ?: false
    }.getOrDefault(false)
}
