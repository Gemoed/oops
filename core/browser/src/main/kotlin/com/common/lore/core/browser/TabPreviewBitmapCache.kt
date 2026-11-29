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
package com.common.lore.core.browser

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-wide memory-bounded in-memory cache of tab preview bitmaps using per-tab [ThumbnailSlot]
 * observable streams so updating one tab's thumbnail never invalidates unrelated tabs.
 */
object TabPreviewBitmapCache {

    private const val MAX_THUMBNAIL_DECODE_WIDTH_PX = 540
    private const val MIN_CACHE_KB = 8 * 1024
    private const val MAX_CACHE_KB = 32 * 1024

    private data class CacheEntry(
        val bitmap: Bitmap,
        val sizeKb: Int,
    )

    private class ThumbnailSlot(
        val tabId: String,
        @Volatile var path: String? = null,
        val bitmapFlow: MutableStateFlow<Bitmap?> = MutableStateFlow(null),
    )

    private val lock = Any()
    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L / 16L)
        .toInt()
        .coerceIn(MIN_CACHE_KB, MAX_CACHE_KB)

    private val cache = object : LruCache<String, CacheEntry>(maxMemoryKb) {
        override fun sizeOf(key: String, value: CacheEntry): Int = value.sizeKb
    }
    private val slots = ConcurrentHashMap<String, ThumbnailSlot>()

    private fun slotFor(tabId: String): ThumbnailSlot = slots.getOrPut(tabId) {
        ThumbnailSlot(tabId = tabId)
    }

    fun get(tabId: String?): Bitmap? {
        if (tabId.isNullOrBlank()) return null
        return synchronized(lock) { cache.get(tabId)?.bitmap }
    }

    fun observeThumbnail(tabId: String): StateFlow<Bitmap?> = slotFor(tabId).bitmapFlow.asStateFlow()

    fun put(tabId: String, bitmap: Bitmap) {
        if (tabId.isBlank() || bitmap.isRecycled) return
        val copy = runCatching {
            val config = bitmap.config ?: Bitmap.Config.ARGB_8888
            bitmap.copy(config, false)
        }.getOrNull() ?: return
        putPreallocated(tabId, copy)
    }

    /**
     * Stores an immutable/unrecycled [bitmap] directly without making an extra copy on the UI thread.
     */
    fun putPreallocated(tabId: String, bitmap: Bitmap) {
        if (tabId.isBlank() || bitmap.isRecycled) return
        bitmap.prepareToDraw()
        val sizeKb = (bitmap.allocationByteCount / 1024).coerceAtLeast(1)
        synchronized(lock) {
            cache.put(tabId, CacheEntry(bitmap = bitmap, sizeKb = sizeKb))
        }
        slotFor(tabId).bitmapFlow.value = bitmap
    }

    fun removeAll(tabIds: Collection<String>) {
        if (tabIds.isEmpty()) return
        synchronized(lock) {
            for (tabId in tabIds) {
                cache.remove(tabId)
                slots.remove(tabId)?.bitmapFlow?.value = null
            }
        }
    }

    suspend fun prewarmFromDisk(tabId: String, thumbnailPath: String?) {
        if (tabId.isBlank() || thumbnailPath.isNullOrBlank()) return
        warmFromDisk(tabId, thumbnailPath)
    }

    private suspend fun warmFromDisk(tabId: String, path: String) {
        if (get(tabId) != null) return
        val decoded = withContext(Dispatchers.IO) {
            decodeSampledBitmap(path)
        } ?: return
        val sizeKb = (decoded.allocationByteCount / 1024).coerceAtLeast(1)
        val slot = slotFor(tabId)
        slot.path = path
        val stored = synchronized(lock) {
            val existing = cache.get(tabId)?.bitmap
            if (existing == null) {
                cache.put(tabId, CacheEntry(bitmap = decoded, sizeKb = sizeKb))
                decoded
            } else {
                existing
            }
        }
        slot.bitmapFlow.value = stored
    }

    private fun decodeSampledBitmap(path: String): Bitmap? = runCatching {
        val file = File(path)
        if (!file.exists()) return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val sampleSize = calculateInSampleSize(
            rawWidth = bounds.outWidth,
            rawHeight = bounds.outHeight,
            targetWidth = MAX_THUMBNAIL_DECODE_WIDTH_PX,
        )
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(file.absolutePath, decodeOptions)?.also { decoded ->
            decoded.prepareToDraw()
        }
    }.getOrNull()

    private fun calculateInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        targetWidth: Int,
    ): Int {
        var inSampleSize = 1
        if (rawWidth > targetWidth && rawHeight > 0) {
            var halfWidth = rawWidth / 2
            while (halfWidth / inSampleSize >= targetWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
