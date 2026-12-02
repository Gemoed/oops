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
package com.common.lore.core.data.extensions

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class ExtensionFileStagingDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun stageContentUri(uriString: String): Result<File> = withContext(ioDispatcher) {
        runCatching {
            val uri = Uri.parse(uriString)
            val stagingDir = File(context.cacheDir, XPI_CACHE_DIR).apply { mkdirs() }
            val fileName = resolveSanitizedFileName(uri)
            val destFile = File(stagingDir, "${UUID.randomUUID()}_$fileName")
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Unable to open extension package URI")
            input.use { inStream ->
                destFile.outputStream().use { outStream ->
                    inStream.copyTo(outStream)
                }
            }
            destFile
        }
    }

    suspend fun deleteStagedFile(file: File?) = withContext(ioDispatcher) {
        if (file != null && file.exists()) {
            file.delete()
        }
    }

    private fun resolveSanitizedFileName(uri: Uri): String {
        val queriedName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
        val raw = queriedName ?: uri.lastPathSegment ?: "extension.xpi"
        val sanitized = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return if (sanitized.endsWith(".xpi", ignoreCase = true) || sanitized.endsWith(".zip", ignoreCase = true)) {
            sanitized
        } else {
            "$sanitized.xpi"
        }
    }

    private companion object {
        const val XPI_CACHE_DIR = "XPIs"
    }
}
