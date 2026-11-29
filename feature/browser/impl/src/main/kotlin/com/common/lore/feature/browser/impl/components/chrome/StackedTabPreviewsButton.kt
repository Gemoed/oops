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
package com.common.lore.feature.browser.impl.components.chrome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.common.url.LoreUrlUtils
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.ui.rememberTabThumbnail
import com.common.lore.feature.browser.impl.R
import java.io.File

@Composable
internal fun StackedTabPreviewsButton(
    tabPreviews: List<TabSummary>,
    totalCount: Int,
    isPrivate: Boolean,
    barContainerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.feature_browser_impl_tabs_button, totalCount)
    BottomBarPillButton(
        onClick = onClick,
        containerColor = Color.Transparent,
        contentColor = contentColor,
        contentDescription = description,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            val cardHeight = (maxHeight * 0.72f).coerceIn(18.dp, 31.dp)
            val cardWidth = (cardHeight * 0.88f).coerceIn(16.dp, 27.dp)
            val offsetX = cardWidth * 0.22f
            val offsetY = cardHeight * 0.08f
            val backTab = if (tabPreviews.size >= 2) tabPreviews[0] else null
            val frontTab = tabPreviews.lastOrNull()

            MiniTabPreviewCard(
                tab = backTab,
                isFront = false,
                isPrivate = isPrivate,
                barContainerColor = barContainerColor,
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                modifier = Modifier
                    .offset(x = -offsetX, y = offsetY)
                    .graphicsLayer { rotationZ = -14f },
            )
            MiniTabPreviewCard(
                tab = frontTab,
                isFront = true,
                isPrivate = isPrivate,
                barContainerColor = barContainerColor,
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                modifier = Modifier
                    .offset(x = offsetX, y = -offsetY)
                    .graphicsLayer { rotationZ = 10f },
            )
        }
    }
}

@Composable
private fun MiniTabPreviewCard(
    tab: TabSummary?,
    isFront: Boolean,
    isPrivate: Boolean,
    barContainerColor: Color,
    cardWidth: Dp,
    cardHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val fallbackContainer = when {
        isFront && isPrivate -> cs.tertiaryContainer
        isFront -> cs.primary
        isPrivate -> cs.tertiaryContainer.copy(alpha = 0.65f)
        else -> cs.surfaceContainerHighest
    }
    val fallbackContent = when {
        isFront && isPrivate -> cs.onTertiaryContainer
        isFront -> cs.onPrimary
        isPrivate -> cs.onTertiaryContainer
        else -> cs.onSurfaceVariant
    }

    Surface(
        modifier = modifier.size(width = cardWidth, height = cardHeight),
        shape = MaterialTheme.shapes.extraSmall,
        color = fallbackContainer,
        border = BorderStroke(1.5.dp, barContainerColor),
        shadowElevation = if (isFront) 4.dp else 1.dp,
    ) {
        if (tab != null) {
            val thumbnailFlow = remember(tab.id) { TabPreviewBitmapCache.observeThumbnail(tab.id) }
            val cachedBitmap = rememberTabThumbnail(
                tabId = tab.id,
                thumbnailPath = tab.thumbnailPath,
                thumbnailFlow = thumbnailFlow,
                onWarmFromDisk = TabPreviewBitmapCache::prewarmFromDisk,
            )
            if (cachedBitmap != null) {
                Image(
                    bitmap = cachedBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val thumbPath = tab.thumbnailPath
                if (!thumbPath.isNullOrBlank()) {
                    val context = LocalContext.current
                    val request = remember(thumbPath) {
                        ImageRequest.Builder(context)
                            .data(File(thumbPath))
                            .build()
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        MiniTabFallbackContent(
                            url = tab.url,
                            containerColor = fallbackContainer,
                            contentColor = fallbackContent,
                        )
                        AsyncImage(
                            model = request,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    MiniTabFallbackContent(
                        url = tab.url,
                        containerColor = fallbackContainer,
                        contentColor = fallbackContent,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniTabFallbackContent(
    url: String,
    containerColor: Color,
    contentColor: Color,
) {
    val initial = remember(url) {
        LoreUrlUtils.extractDisplayHost(url)
            .firstOrNull()
            ?.uppercase()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        if (!initial.isNullOrBlank()) {
            Text(
                text = initial,
                color = contentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun StackedTabPreviewsButtonPreview() {
    LoreTheme {
        StackedTabPreviewsButton(
            tabPreviews = emptyList(),
            totalCount = 2,
            isPrivate = false,
            barContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = {},
        )
    }
}
