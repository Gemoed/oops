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
package com.common.oops.core.ui.search

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import coil.size.Size
import coil.transform.Transformation

/**
 * Coil [Transformation] that clips opaque full-square favicons into a clean circle while leaving
 * transparent logos (such as lettermarks on transparent backgrounds), circular icons, and rounded
 * badges completely untouched.
 */
object CircularizeSquareFaviconTransformation : Transformation {

    override val cacheKey: String = "oops_circularize_square_favicon_v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        if (!isOpaqueSquareFavicon(input)) return input

        val outSize = minOf(input.width, input.height)
        val output = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val radius = outSize / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

        val srcLeft = (input.width - outSize) / 2
        val srcTop = (input.height - outSize) / 2
        val srcRect = Rect(srcLeft, srcTop, srcLeft + outSize, srcTop + outSize)
        val dstRect = Rect(0, 0, outSize, outSize)
        canvas.drawBitmap(input, srcRect, dstRect, paint)
        return output
    }

    fun isOpaqueSquareFavicon(bitmap: Bitmap): Boolean {
        val width = bitmap.width
        val height = bitmap.height
        if (width < MIN_DIMENSION_PX || height < MIN_DIMENSION_PX) return false
        if (bitmap.config == Bitmap.Config.HARDWARE) return false

        val minDim = minOf(width, height)
        val maxDim = maxOf(width, height)
        if (minDim.toFloat() / maxDim.toFloat() < MIN_SQUARE_ASPECT_RATIO) return false

        if (!bitmap.hasAlpha()) return true

        val inset = (minDim * CORNER_PROBE_INSET_FRACTION).toInt().coerceIn(0, minDim / 8)
        val cornersOpaque = Color.alpha(bitmap.getPixel(inset, inset)) >= OPAQUE_ALPHA_THRESHOLD &&
            Color.alpha(bitmap.getPixel(width - 1 - inset, inset)) >= OPAQUE_ALPHA_THRESHOLD &&
            Color.alpha(bitmap.getPixel(inset, height - 1 - inset)) >= OPAQUE_ALPHA_THRESHOLD &&
            Color.alpha(bitmap.getPixel(width - 1 - inset, height - 1 - inset)) >= OPAQUE_ALPHA_THRESHOLD
        return cornersOpaque
    }

    private const val MIN_DIMENSION_PX = 4
    private const val MIN_SQUARE_ASPECT_RATIO = 0.85f
    private const val CORNER_PROBE_INSET_FRACTION = 0.04f
    private const val OPAQUE_ALPHA_THRESHOLD = 240
}
