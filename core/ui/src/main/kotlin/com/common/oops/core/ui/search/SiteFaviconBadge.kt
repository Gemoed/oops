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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews

/**
 * Displays a site favicon directly (no surrounding container), clipping opaque square favicons
 * to a circle and falling back to the site's initial letter while loading or when no favicon is
 * available.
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
    val letter = host.firstOrNull()?.uppercase() ?: if (isPrivate) "P" else "•"
    val letterColor = if (isPrivate) cs.tertiary else cs.primary

    if (!faviconUrl.isNullOrBlank()) {
        val sizePx = with(density) { size.roundToPx().coerceAtLeast(1) }
        val request = remember(context, faviconUrl, sizePx) {
            ImageRequest.Builder(context)
                .data(faviconUrl)
                .size(sizePx)
                .transformations(CircularizeSquareFaviconTransformation)
                .crossfade(true)
                .build()
        }
        var isLoaded by remember(faviconUrl) { mutableStateOf(false) }
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            if (!isLoaded) {
                SiteFaviconInitialText(letter = letter, size = size, color = letterColor)
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onLoading = { if (isLoaded) isLoaded = false },
                onSuccess = { if (!isLoaded) isLoaded = true },
                onError = { if (isLoaded) isLoaded = false },
                modifier = Modifier.size(size),
            )
        }
    } else {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            SiteFaviconInitialText(letter = letter, size = size, color = letterColor)
        }
    }
}

@Composable
private fun SiteFaviconInitialText(
    letter: String,
    size: Dp,
    color: Color,
) {
    Text(
        text = letter,
        color = color,
        fontWeight = FontWeight.Bold,
        fontSize = (size.value * 0.42f).sp,
    )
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
