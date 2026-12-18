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
package com.common.oops.feature.tabs.impl.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.ui.OopsMotion
import com.common.oops.core.ui.search.CircularizeSquareFaviconTransformation
import com.common.oops.feature.tabs.impl.R

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TabPreviewCardHeader(
    tab: TabSummary,
    host: String,
    navVisibilityScope: AnimatedVisibilityScope?,
    alphaProvider: () -> Float,
    modifier: Modifier = Modifier,
    context: Context = LocalContext.current,
    density: Density = LocalDensity.current,
    motionScheme: MotionScheme = OopsMotion.expressive,
) {
    val headerSlideModifier = if (navVisibilityScope != null) {
        with(navVisibilityScope) {
            Modifier.animateEnterExit(
                enter = slideInVertically(
                    animationSpec = motionScheme.fastSpatialSpec(),
                ) { -it / 2 } + fadeIn(
                    animationSpec = motionScheme.fastEffectsSpec(),
                ),
                exit = fadeOut(
                    animationSpec = motionScheme.fastEffectsSpec(),
                ),
            )
        }
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(headerSlideModifier)
            .graphicsLayer { alpha = alphaProvider() }
            .padding(start = 8.dp, end = 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabFaviconBadge(
            faviconUrl = tab.faviconUrl,
            host = host,
            isPrivate = tab.isPrivate,
            size = 22.dp,
            context = context,
            density = density,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = tab.displayTitleOrNull()
                ?: stringResource(R.string.feature_tabs_impl_untitled_tab),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
internal fun TabFaviconBadge(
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
                FaviconInitialText(letter = letter, size = size, color = letterColor)
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onLoading = { isLoaded = false },
                onSuccess = { isLoaded = true },
                onError = { isLoaded = false },
                modifier = Modifier.size(size),
            )
        }
    } else {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            FaviconInitialText(letter = letter, size = size, color = letterColor)
        }
    }
}

@Composable
private fun FaviconInitialText(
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
private fun TabPreviewCardHeaderPreview() {
    OopsTheme {
        Box(modifier = Modifier.background(Color.Black).padding(12.dp)) {
            TabPreviewCardHeader(
                tab = TabSummary(
                    id = "1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin Programming Language",
                    createdAtEpochMs = 1L,
                    lastAccessedAtEpochMs = 1L,
                ),
                host = "kotlinlang.org",
                navVisibilityScope = null,
                alphaProvider = { 1f },
            )
        }
    }
}
