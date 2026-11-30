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

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import androidx.core.content.getSystemService
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Captures and persists scaled JPEG tab previews under `cacheDir/tab_thumbnails/<tabId>_<seq>.jpg`,
 * dispatching scaling, copying, and JPEG compression off the main thread onto a bounded IO
 * dispatcher and tracking per-tab file paths to avoid directory scans on save/delete.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
internal class TabThumbnailStore @Inject constructor(
    @ApplicationContext private val appContext: Context,
    @ApplicationScope private val appScope: CoroutineScope,
    @Dispatcher(LoreDispatchers.IO) ioDispatcher: CoroutineDispatcher,
) {
    private val thumbnailDispatcher: CoroutineDispatcher = ioDispatcher.limitedParallelism(MAX_PARALLEL_IO)
    private val sequence = AtomicLong(0L)
    private val indexInitialized = AtomicBoolean(false)
    private val knownPathsByTab = ConcurrentHashMap<String, MutableSet<String>>()
    private val thumbnailDir: File by lazy {
        File(appContext.cacheDir, THUMBNAIL_DIR_NAME).apply { mkdirs() }
    }

    fun isLowMemory(): Boolean = runCatching {
        val am = appContext.getSystemService<ActivityManager>() ?: return@runCatching false
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        info.lowMemory
    }.getOrDefault(false)

    fun captureThumbnail(
        view: LoreGeckoView,
        tabId: String,
        onCapturedInMemory: (() -> Unit)? = null,
        onSaved: (String?) -> Unit,
    ) {
        if (isLowMemory()) {
            onCapturedInMemory?.invoke()
            onSaved(null)
            return
        }
        view.capturePixels().accept(
            { bitmap ->
                if (bitmap == null) {
                    onCapturedInMemory?.invoke()
                    onSaved(null)
                    return@accept
                }
                appScope.launch(thumbnailDispatcher) {
                    if (!isValidNonBlackCapture(bitmap)) {
                        if (!bitmap.isRecycled) {
                            bitmap.recycle()
                        }
                        onCapturedInMemory?.invoke()
                        onSaved(null)
                        return@launch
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
        appScope.launch(thumbnailDispatcher) {
            ensureExistingFilesIndexed()
            for (tabId in tabIds) {
                deleteThumbnailsForTab(tabId, keepFile = null)
            }
        }
    }

    private fun writeScaledBitmapJpeg(tabId: String, scaled: Bitmap, source: Bitmap): String? = runCatching {
        ensureExistingFilesIndexed()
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
            val paths = knownPathsByTab.getOrPut(tabId) { ConcurrentHashMap.newKeySet() }
            paths.add(targetFile.absolutePath)
            deleteThumbnailsForTab(tabId, keepFile = targetFile)
            targetFile.absolutePath
        } finally {
            if (scaled !== source && !source.isRecycled) {
                source.recycle()
            }
        }
    }.getOrNull()

    private fun ensureExistingFilesIndexed() {
        if (!indexInitialized.compareAndSet(false, true)) return
        runCatching {
            val files = thumbnailDir.listFiles() ?: return@runCatching
            for (file in files) {
                if (!file.isFile || !file.name.endsWith(".jpg")) continue
                val stem = file.name.removeSuffix(".jpg")
                val separatorIdx = stem.lastIndexOf('_')
                val tabId = if (separatorIdx > 0) {
                    // Filenames are `<tabId>_<timestamp>_<seq>.jpg`; split before timestamp when present.
                    val prefixBeforeSeq = stem.substring(0, separatorIdx)
                    val timestampIdx = prefixBeforeSeq.lastIndexOf('_')
                    if (timestampIdx > 0) prefixBeforeSeq.substring(0, timestampIdx) else stem
                } else {
                    stem
                }
                knownPathsByTab.getOrPut(tabId) { ConcurrentHashMap.newKeySet() }
                    .add(file.absolutePath)
            }
        }
    }

    private fun deleteThumbnailsForTab(tabId: String, keepFile: File?) {
        runCatching {
            val tracked = knownPathsByTab[tabId]
            val keepPath = keepFile?.absolutePath
            if (tracked != null) {
                val iterator = tracked.iterator()
                while (iterator.hasNext()) {
                    val path = iterator.next()
                    if (keepPath != null && path == keepPath) continue
                    File(path).delete()
                    iterator.remove()
                }
                if (tracked.isEmpty() && keepPath == null) {
                    knownPathsByTab.remove(tabId)
                }
            }
            val legacyFile = File(thumbnailDir, "$tabId.jpg")
            if (keepPath != legacyFile.absolutePath && legacyFile.exists()) {
                legacyFile.delete()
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
        const val MAX_PARALLEL_IO = 3
    }
}

internal fun isValidNonBlackCapture(bitmap: Bitmap): Boolean {
    if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return false
    val steps = 8
    for (xi in 0 until steps) {
        val x = ((xi + 0.5f) / steps * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
        for (yi in 0 until steps) {
            val y = ((yi + 0.5f) / steps * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
            val pixel = bitmap.getPixel(x, y)
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha == 0) continue
            val r = (pixel ushr 16) and 0xFF
            val g = (pixel ushr 8) and 0xFF
            val b = pixel and 0xFF
            if (r > 2 || g > 2 || b > 2) {
                return true
            }
        }
    }
    return false
}
