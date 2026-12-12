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
import com.common.oops.core.designsystem.icon.OopsIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
/**
 * Loads an [AdaptiveIconDrawable] off the main thread and wraps it in a [BitmapPainter],
 * falling back to synchronous loading in Compose inspection mode so previews render immediately.
 */
@Composable
fun adaptiveIconPainterResource(
    context: Context,
    @DrawableRes id: Int,
): Painter? {
    if (LocalInspectionMode.current) {
        return remember(id, context) {
            loadAdaptiveIconPainter(context = context, id = id)
        }
    }
    val asyncPainter by produceState<Painter?>(initialValue = null, id, context) {
        value = withContext(Dispatchers.IO) {
            loadAdaptiveIconPainter(context = context, id = id)
        }
    }
    return asyncPainter
}

private fun loadAdaptiveIconPainter(
    context: Context,
    @DrawableRes id: Int,
): Painter? {
    val drawable = ResourcesCompat.getDrawable(context.resources, id, context.theme)
    return if (drawable is AdaptiveIconDrawable) {
        BitmapPainter(drawable.toBitmap().asImageBitmap())
    } else {
        null
    }
}
