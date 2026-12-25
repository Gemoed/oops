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

import android.content.Context
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews

/**
 * Displays a site favicon directly (no surrounding container), clipping opaque square favicons
 * to a circle and falling back to the site's initial letter while loading or when no favicon is
 * available.
 *
 * Checks Coil's memory cache synchronously via [FaviconImageRequests.getCachedBitmap] (matching
 * Firefox's `BrowserIcons.loadIconMemoryOnly`) so tab previews and archive rows display cached
 * favicons instantaneously on frame 0.
 */
@Composable
fun SiteFaviconBadge(
    faviconUrl: String?,
    host: String,
    isPrivate: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    context: Context = LocalContext.current,
    density: Density = LocalDensity.current,
) {
    val cs = MaterialTheme.colorScheme
    val placeholderColor = cs.onSurface.copy(alpha = 0.24f)
    val placeholderShape = MaterialTheme.shapes.extraSmall

    if (!faviconUrl.isNullOrBlank()) {
        val cachedBitmap = remember(context, faviconUrl) {
            FaviconImageRequests.getCachedBitmap(context, faviconUrl)
        }
        if (cachedBitmap != null) {
            Image(
                bitmap = cachedBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = modifier.size(size),
            )
            return
        }
        val cornerRadiusPx = with(density) { 4.dp.toPx() }
        val placeholderArgb = placeholderColor.toArgb()
        val request = remember(context, faviconUrl) {
            FaviconImageRequests.buildRequest(context, faviconUrl)
        }
        val placeholderPainter = remember(cornerRadiusPx, placeholderArgb) {
            FaviconPlaceholderBoxPainter(
                cornerRadiusPx = cornerRadiusPx,
                colorArgb = placeholderArgb,
            )
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            placeholder = placeholderPainter,
            error = placeholderPainter,
            modifier = modifier.size(size),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .background(color = placeholderColor, shape = placeholderShape),
        )
    }
}

private class FaviconPlaceholderBoxPainter(
    private val cornerRadiusPx: Float,
    colorArgb: Int,
) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorArgb
        style = Paint.Style.FILL
    }

    override fun DrawScope.onDraw() {
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRoundRect(
                0f,
                0f,
                size.width,
                size.height,
                cornerRadiusPx,
                cornerRadiusPx,
                paint,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SiteFaviconBadgePreview() {
    OopsTheme {
        SiteFaviconBadge(
            faviconUrl = null,
            host = "kotlinlang.org",
            isPrivate = false,
            size = 22.dp,
        )
    }
}
