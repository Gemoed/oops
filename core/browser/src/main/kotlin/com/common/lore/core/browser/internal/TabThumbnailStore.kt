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
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Captures and persists scaled JPEG tab previews under `cacheDir/tab_thumbnails/<tabId>.jpg`,
 * adapted from Firefox's `GeckoEngineView.captureThumbnail`.
 */
@Singleton
internal class TabThumbnailStore @Inject constructor(
    @ApplicationContext private val appContext: Context,
    @ApplicationScope private val appScope: CoroutineScope,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val thumbnailDir: File by lazy {
        File(appContext.cacheDir, THUMBNAIL_DIR_NAME).apply { mkdirs() }
    }

    fun captureThumbnail(
        view: LoreGeckoView,
        tabId: String,
        onSaved: (String?) -> Unit,
    ) {
        view.capturePixels().accept(
            { bitmap ->
                if (bitmap == null) {
                    onSaved(null)
                    return@accept
                }
                appScope.launch(ioDispatcher) {
                    val savedPath = writeBitmapJpeg(tabId, bitmap)
                    onSaved(savedPath)
                }
            },
            {
                onSaved(null)
            },
        )
    }

    fun deleteThumbnails(tabIds: Collection<String>) {
        if (tabIds.isEmpty()) return
        appScope.launch(ioDispatcher) {
            for (tabId in tabIds) {
                runCatching {
                    val file = thumbnailFile(tabId)
                    if (file.exists()) {
                        file.delete()
                    }
                }
            }
        }
    }

    private fun writeBitmapJpeg(tabId: String, source: Bitmap): String? = runCatching {
        if (!thumbnailDir.exists()) {
            thumbnailDir.mkdirs()
        }
        val scaled = scaleBitmapIfNeeded(source)
        val targetFile = thumbnailFile(tabId)
        val tempFile = File(thumbnailDir, "$tabId.jpg.tmp")
        try {
            FileOutputStream(tempFile).use { output ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile.absolutePath
        } finally {
            if (scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
            }
            if (!source.isRecycled) {
                source.recycle()
            }
        }
    }.getOrNull()

    private fun scaleBitmapIfNeeded(source: Bitmap): Bitmap {
        if (source.width <= MAX_THUMBNAIL_WIDTH_PX || source.width <= 0 || source.height <= 0) {
            return source
        }
        val ratio = MAX_THUMBNAIL_WIDTH_PX.toFloat() / source.width.toFloat()
        val targetHeight = (source.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, MAX_THUMBNAIL_WIDTH_PX, targetHeight, true)
    }

    private fun thumbnailFile(tabId: String): File = File(thumbnailDir, "$tabId.jpg")

    private companion object {
        const val THUMBNAIL_DIR_NAME = "tab_thumbnails"
        const val MAX_THUMBNAIL_WIDTH_PX = 360
        const val JPEG_QUALITY = 80
    }
}
