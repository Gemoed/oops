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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.withScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads an [AdaptiveIconDrawable] off the main thread and wraps it in a [BitmapPainter],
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
    if (LocalInspectionMode.current) {
        return remember(id, context, applySystemMask, unmaskedScale) {
            loadAdaptiveIconPainter(
                context = context,
                id = id,
                applySystemMask = applySystemMask,
                unmaskedScale = unmaskedScale,
            )
        }
    }
    val asyncPainter by produceState<Painter?>(
        initialValue = null,
        id,
        context,
        applySystemMask,
        unmaskedScale,
    ) {
        value = withContext(Dispatchers.IO) {
            loadAdaptiveIconPainter(
                context = context,
                id = id,
                applySystemMask = applySystemMask,
                unmaskedScale = unmaskedScale,
            )
        }
    }
    return asyncPainter
}

private fun loadAdaptiveIconPainter(
    context: Context,
    @DrawableRes id: Int,
    applySystemMask: Boolean,
    unmaskedScale: Float,
): Painter? {
    val drawable = ResourcesCompat.getDrawable(context.resources, id, context.theme)
        ?: return null
    if (drawable !is AdaptiveIconDrawable) return null
    if (applySystemMask) {
        return BitmapPainter(drawable.toBitmap().asImageBitmap())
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
    return BitmapPainter(bitmap.asImageBitmap())
}
