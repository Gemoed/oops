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
package com.common.oops.core.data.repository

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.util.Patterns
import androidx.core.content.getSystemService
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class AndroidClipboardRepository internal constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
    private val primaryClipTextReader: () -> String?,
) : ClipboardRepository {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        @Dispatcher(OopsDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(
        context = context,
        ioDispatcher = ioDispatcher,
        primaryClipTextReader = { readPrimaryClipText(context) },
    )

    override suspend fun getCopiedUrl(): String? = withContext(ioDispatcher) {
        val rawText = try {
            primaryClipTextReader() ?: return@withContext null
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SecurityException) {
            return@withContext null
        } catch (_: RuntimeException) {
            return@withContext null
        }

        val matcher = Patterns.WEB_URL.matcher(rawText)
        if (!matcher.find()) return@withContext null
        val matched = matcher.group().trim()
        if (matched.startsWith("http://", ignoreCase = true) ||
            matched.startsWith("https://", ignoreCase = true)
        ) {
            matched
        } else {
            "https://$matched"
        }
    }

    override suspend fun copyText(label: String, text: String) = withContext(ioDispatcher) {
        try {
            val clipboard = context.getSystemService<ClipboardManager>() ?: return@withContext
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SecurityException) {
            // Ignore restricted clipboard writes.
        } catch (_: RuntimeException) {
            // Ignore binder / IPC clipboard errors.
        }
    }

    private companion object {
        fun readPrimaryClipText(context: Context): String? {
            val clipboard = context.getSystemService<ClipboardManager>() ?: return null
            if (!clipboard.hasPrimaryClip()) return null
            val description = clipboard.primaryClipDescription ?: return null
            val hasText = description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
                description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
            if (!hasText) return null

            return clipboard.primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.coerceToText(context)
                ?.toString()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }
    }
}
