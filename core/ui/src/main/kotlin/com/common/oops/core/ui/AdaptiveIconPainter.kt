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
package com.common.oops.core.ui

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.withScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AdaptiveIconCacheKey(
    @param:DrawableRes val id: Int,
    val applySystemMask: Boolean,
    val unmaskedScale: Float,
)

private object AdaptiveIconBitmapCache {
    private const val MAX_CACHED_ICONS = 16
    private val cache = LruCache<AdaptiveIconCacheKey, ImageBitmap>(MAX_CACHED_ICONS)

    fun get(key: AdaptiveIconCacheKey): ImageBitmap? = synchronized(cache) {
        cache.get(key)
    }

    fun put(key: AdaptiveIconCacheKey, bitmap: ImageBitmap) {
        synchronized(cache) {
            cache.put(key, bitmap)
        }
    }

    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                synchronized(cache) { cache.evictAll() }
            }

            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> {
                synchronized(cache) { cache.trimToSize(MAX_CACHED_ICONS / 2) }
            }
        }
    }
}

fun trimAdaptiveIconBitmapCache(level: Int) {
    AdaptiveIconBitmapCache.trimMemory(level)
}

/**
 * Loads an [AdaptiveIconDrawable] off the main thread and wraps it in a [BitmapPainter] backed
 * by a bounded in-memory [ImageBitmap] cache keyed on `(id, applySystemMask, unmaskedScale)`,
 * falling back to synchronous loading in Compose inspection mode so previews render immediately.
 *
 * Set [applySystemMask] to `false` when clipping the icon manually to a Compose shape
 * (such as `MaterialTheme.shapes.largeIncreased`) without the OS launcher mask.
 */
@Composable
fun adaptiveIconPainterResource(
    context: Context,
    @DrawableRes id: Int,
    applySystemMask: Boolean = true,
    unmaskedScale: Float = 1.25f,
): Painter? {
    val appContext = remember(context) { context.applicationContext ?: context }
    val cacheKey = remember(id, applySystemMask, unmaskedScale) {
        AdaptiveIconCacheKey(
            id = id,
            applySystemMask = applySystemMask,
            unmaskedScale = unmaskedScale,
        )
    }
    if (LocalInspectionMode.current) {
        return remember(cacheKey, context) {
            loadAdaptiveIconBitmap(
                context = context,
                id = id,
                applySystemMask = applySystemMask,
                unmaskedScale = unmaskedScale,
            )?.let(::BitmapPainter)
        }
    }
    val cachedBitmap = AdaptiveIconBitmapCache.get(cacheKey)
    if (cachedBitmap != null) {
        return remember(cachedBitmap) { BitmapPainter(cachedBitmap) }
    }
    val asyncPainter by produceState<Painter?>(
        initialValue = null,
        cacheKey,
        appContext,
    ) {
        val loaded = AdaptiveIconBitmapCache.get(cacheKey) ?: withContext(Dispatchers.IO) {
            loadAdaptiveIconBitmap(
                context = appContext,
                id = id,
                applySystemMask = applySystemMask,
                unmaskedScale = unmaskedScale,
            )?.also { bitmap ->
                AdaptiveIconBitmapCache.put(cacheKey, bitmap)
            }
        }
        value = loaded?.let(::BitmapPainter)
    }
    return asyncPainter
}

private fun loadAdaptiveIconBitmap(
    context: Context,
    @DrawableRes id: Int,
    applySystemMask: Boolean,
    unmaskedScale: Float,
): ImageBitmap? {
    val drawable = ResourcesCompat.getDrawable(context.resources, id, context.theme)
        ?: return null
    if (drawable !is AdaptiveIconDrawable) return null
    if (applySystemMask) {
        return drawable.toBitmap().asImageBitmap()
    }
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 108
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 108
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.withScale(
        x = unmaskedScale,
        y = unmaskedScale,
        pivotX = width * 0.5f,
        pivotY = height * 0.5f,
    ) {
        drawable.background?.apply {
            setBounds(0, 0, width, height)
            draw(this@withScale)
        }
        drawable.foreground?.apply {
            setBounds(0, 0, width, height)
            draw(this@withScale)
        }
    }
    return bitmap.asImageBitmap()
}
