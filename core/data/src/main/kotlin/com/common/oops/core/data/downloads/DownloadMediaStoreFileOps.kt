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

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.File

internal object DownloadMediaStoreFileOps {

    fun deleteLocalDownloadUri(context: Context, uriString: String?) {
        if (uriString.isNullOrBlank()) return
        runCatching {
            val parsed = Uri.parse(uriString)
            if (parsed.scheme == "content") {
                context.contentResolver.delete(parsed, null, null)
            } else {
                val path = parsed.path ?: uriString
                File(path).delete()
            }
        }
    }

    fun renameLocalDownloadUri(context: Context, uriString: String?, newFileName: String): String? {
        if (uriString.isNullOrBlank()) return uriString
        return runCatching {
            val parsed = Uri.parse(uriString)
            if (parsed.scheme == "content") {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, newFileName)
                }
                context.contentResolver.update(parsed, values, null, null)
                uriString
            } else {
                val path = parsed.path ?: uriString
                val currentFile = File(path)
                val targetFile = File(currentFile.parentFile, newFileName)
                if (currentFile.exists() && currentFile.renameTo(targetFile)) {
                    targetFile.toURI().toString()
                } else {
                    uriString
                }
            }
        }.getOrDefault(uriString)
    }
}
