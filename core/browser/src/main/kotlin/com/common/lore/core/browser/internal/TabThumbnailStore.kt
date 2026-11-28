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

import android.content.Context
import android.graphics.Bitmap
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Captures and persists scaled JPEG tab previews under `cacheDir/tab_thumbnails/<tabId>_<seq>.jpg`,
 * using unique filenames per capture so StateFlow updates and Coil image requests never serve stale previews.
 */
@Singleton
internal class TabThumbnailStore @Inject constructor(
    @ApplicationContext private val appContext: Context,
    @ApplicationScope private val appScope: CoroutineScope,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val sequence = AtomicLong(0L)
    private val thumbnailDir: File by lazy {
        File(appContext.cacheDir, THUMBNAIL_DIR_NAME).apply { mkdirs() }
    }

    fun captureThumbnail(
        view: LoreGeckoView,
        tabId: String,
        onCapturedInMemory: (() -> Unit)? = null,
        onSaved: (String?) -> Unit,
    ) {
        view.capturePixels().accept(
            { bitmap ->
                if (bitmap == null) {
                    onCapturedInMemory?.invoke()
                    onSaved(null)
                    return@accept
                }
                val scaledForCache = scaleBitmapIfNeeded(bitmap).let { candidate ->
                    if (candidate === bitmap) {
                        val config = bitmap.config ?: Bitmap.Config.ARGB_8888
                        bitmap.copy(config, false) ?: candidate
                    } else {
                        candidate
                    }
                }
                TabPreviewBitmapCache.putPreallocated(tabId, scaledForCache)
                onCapturedInMemory?.invoke()
                appScope.launch(ioDispatcher) {
                    val savedPath = writeScaledBitmapJpeg(tabId, scaledForCache, bitmap)
                    onSaved(savedPath)
                }
            },
            {
                onCapturedInMemory?.invoke()
                onSaved(null)
            },
        )
    }

    fun deleteThumbnails(tabIds: Collection<String>) {
        if (tabIds.isEmpty()) return
        TabPreviewBitmapCache.removeAll(tabIds)
        appScope.launch(ioDispatcher) {
            for (tabId in tabIds) {
                deleteThumbnailsForTab(tabId, keepFile = null)
            }
        }
    }

    private fun writeScaledBitmapJpeg(tabId: String, scaled: Bitmap, source: Bitmap): String? = runCatching {
        if (!thumbnailDir.exists()) {
            thumbnailDir.mkdirs()
        }
        val version = "${System.currentTimeMillis()}_${sequence.incrementAndGet()}"
        val targetFile = File(thumbnailDir, "${tabId}_$version.jpg")
        val tempFile = File(thumbnailDir, "${tabId}_$version.jpg.tmp")
        try {
            FileOutputStream(tempFile).use { output ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            deleteThumbnailsForTab(tabId, keepFile = targetFile)
            targetFile.absolutePath
        } finally {
            if (scaled !== source && !source.isRecycled) {
                source.recycle()
            }
        }
    }.getOrNull()

    private fun deleteThumbnailsForTab(tabId: String, keepFile: File?) {
        runCatching {
            val files = thumbnailDir.listFiles() ?: return@runCatching
            val legacyName = "$tabId.jpg"
            val prefix = "${tabId}_"
            for (file in files) {
                if (keepFile != null && file.absolutePath == keepFile.absolutePath) continue
                if (file.name == legacyName || (file.name.startsWith(prefix) && file.name.endsWith(".jpg"))) {
                    file.delete()
                }
            }
        }
    }

    private fun scaleBitmapIfNeeded(source: Bitmap): Bitmap {
        if (source.width <= MAX_THUMBNAIL_WIDTH_PX || source.width <= 0 || source.height <= 0) {
            return source
        }
        val ratio = MAX_THUMBNAIL_WIDTH_PX.toFloat() / source.width.toFloat()
        val targetHeight = (source.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, MAX_THUMBNAIL_WIDTH_PX, targetHeight, true)
    }

    private companion object {
        const val THUMBNAIL_DIR_NAME = "tab_thumbnails"
        const val MAX_THUMBNAIL_WIDTH_PX = 540
        const val JPEG_QUALITY = 82
    }
}
