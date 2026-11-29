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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Process-wide bounded in-memory cache of tab preview bitmaps so browser <-> tab switcher
 * shared-element transitions render the live webpage snapshot synchronously on Frame 1
 * without placeholder flashes or blank SurfaceView flicker.
 */
object TabPreviewBitmapCache {

    private const val MAX_ENTRIES = 16

    private val lock = Any()
    private val cache = LruCache<String, ImageBitmap>(MAX_ENTRIES)
    private var versionTick by mutableIntStateOf(0)

    fun get(tabId: String?): ImageBitmap? {
        if (tabId.isNullOrBlank()) return null
        return synchronized(lock) { cache.get(tabId) }
    }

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
        val imageBitmap = bitmap.asImageBitmap()
        synchronized(lock) {
            cache.put(tabId, imageBitmap)
        }
        versionTick++
    }

    fun removeAll(tabIds: Collection<String>) {
        if (tabIds.isEmpty()) return
        var removed = false
        synchronized(lock) {
            for (tabId in tabIds) {
                if (cache.remove(tabId) != null) {
                    removed = true
                }
            }
        }
        if (removed) {
            versionTick++
        }
    }

    @Composable
    fun rememberBitmap(tabId: String?, thumbnailPath: String?): ImageBitmap? {
        val current by remember(tabId) {
            derivedStateOf {
                @Suppress("UNUSED_EXPRESSION")
                versionTick
                get(tabId)
            }
        }
        LaunchedEffect(tabId, thumbnailPath, current == null) {
            if (current == null && !tabId.isNullOrBlank() && !thumbnailPath.isNullOrBlank()) {
                warmFromDisk(tabId, thumbnailPath)
            }
        }
        return current
    }

    suspend fun prewarmFromDisk(tabId: String, thumbnailPath: String?) {
        if (tabId.isBlank() || thumbnailPath.isNullOrBlank()) return
        warmFromDisk(tabId, thumbnailPath)
    }

    private suspend fun warmFromDisk(tabId: String, path: String) {
        if (get(tabId) != null) return
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            }.getOrNull()
        } ?: return
        val imageBitmap = decoded.asImageBitmap()
        synchronized(lock) {
            if (cache.get(tabId) == null) {
                cache.put(tabId, imageBitmap)
            }
        }
        versionTick++
    }
}
