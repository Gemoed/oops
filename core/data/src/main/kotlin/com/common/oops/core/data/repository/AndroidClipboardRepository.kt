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
import android.os.Build
import android.util.Patterns
import androidx.core.content.getSystemService
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class AndroidClipboardRepository internal constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
    private val primaryClipTextReader: () -> String?,
    private val clipChangeListenerRegistrar: (() -> Unit)? = null,
) : ClipboardRepository {

    private val clipVersion = AtomicLong(1L)
    private val listenerRegistered = AtomicBoolean(false)

    @Volatile
    private var cachedVersion: Long = 0L

    @Volatile
    private var cachedUrl: String? = null

    @Inject
    constructor(
        @ApplicationContext context: Context,
        @Dispatcher(OopsDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(
        context = context,
        ioDispatcher = ioDispatcher,
        primaryClipTextReader = { readPrimaryClipText(context) },
        clipChangeListenerRegistrar = null,
    )

    private fun ensureClipListenerRegistered() {
        if (!listenerRegistered.compareAndSet(false, true)) return
        if (clipChangeListenerRegistrar != null) {
            clipChangeListenerRegistrar.invoke()
            return
        }
        runCatching {
            val clipboard = context.getSystemService<ClipboardManager>() ?: return
            clipboard.addPrimaryClipChangedListener {
                clipVersion.incrementAndGet()
            }
        }.onFailure {
            listenerRegistered.set(false)
        }
    }

    override suspend fun getCopiedUrl(): String? = withContext(ioDispatcher) {
        ensureClipListenerRegistered()
        val versionSnapshot = clipVersion.get()
        if (listenerRegistered.get() && cachedVersion == versionSnapshot) {
            return@withContext cachedUrl
        }
        val rawText = try {
            primaryClipTextReader()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SecurityException) {
            return@withContext null
        } catch (_: RuntimeException) {
            return@withContext null
        }

        val parsedUrl = rawText?.let(::extractWebUrl)
        cachedUrl = parsedUrl
        cachedVersion = versionSnapshot
        parsedUrl
    }

    override suspend fun copyText(label: String, text: String) = withContext(ioDispatcher) {
        try {
            val clipboard = context.getSystemService<ClipboardManager>() ?: return@withContext
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            clipVersion.incrementAndGet()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SecurityException) {
            // Ignore restricted clipboard writes.
        } catch (_: RuntimeException) {
            // Ignore binder / IPC clipboard errors.
        }
    }

    private companion object {
        fun extractWebUrl(rawText: String): String? {
            val matcher = Patterns.WEB_URL.matcher(rawText)
            if (!matcher.find()) return null
            val matched = matcher.group().trim()
            return if (matched.startsWith("http://", ignoreCase = true) ||
                matched.startsWith("https://", ignoreCase = true)
            ) {
                matched
            } else {
                "https://$matched"
            }
        }

        fun readPrimaryClipText(context: Context): String? {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Android 12+ displays a system "pasted from your clipboard" toast whenever
                // primaryClip is read; skip automatic background reads on S+ to avoid it.
                return null
            }
            val clipboard = context.getSystemService<ClipboardManager>() ?: return null
            if (!clipboard.hasPrimaryClip()) return null
            val description = clipboard.primaryClipDescription ?: return null
            val hasText = description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
                description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
            if (!hasText) return null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                description.classificationStatus == ClipDescription.CLASSIFICATION_COMPLETE &&
                description.getConfidenceScore(android.view.textclassifier.TextClassifier.TYPE_URL) == 0f
            ) {
                return null
            }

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
