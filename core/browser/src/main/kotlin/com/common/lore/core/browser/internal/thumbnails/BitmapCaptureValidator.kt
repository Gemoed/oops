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
package com.common.lore.core.browser.internal.thumbnails

import android.graphics.Bitmap

internal object BitmapCaptureValidator {
    fun isValidNonBlackCapture(bitmap: Bitmap): Boolean {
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
}
