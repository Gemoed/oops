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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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

private val MiniCardShape = RoundedCornerShape(6.dp)
private val MiniCardInnerShape = RoundedCornerShape(4.5.dp)

/**
 * Medium round tonal button rendering a centered miniature tab card for 1 tab, or up to two
 * angled miniature tab preview cards inside its circular tonal container without clipping.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StackedTabPreviewsButton(
    tabPreviews: List<TabSummary>,
    totalCount: Int,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val description = stringResource(R.string.feature_browser_impl_tabs_button, totalCount)
    val cs = MaterialTheme.colorScheme
    val containerColor = if (isPrivate) {
        cs.surfaceContainerHigh
    } else {
        cs.secondaryContainer
    }
    val contentColor = if (isPrivate) {
        cs.onSurface
    } else {
        cs.onSecondaryContainer
    }
    val buttonBorderColor = if (isPrivate) {
        cs.tertiary.copy(alpha = 0.24f)
    } else {
        cs.outlineVariant.copy(alpha = 0.28f)
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(
                IconButtonDefaults.mediumContainerSize(
                    widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
                ),
            )
            .semantics {
                this.role = Role.Button
                this.contentDescription = description
            },
        shape = IconButtonDefaults.mediumRoundShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(0.75.dp, buttonBorderColor),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            val isStacked = totalCount >= 2 || tabPreviews.size >= 2
            val frontTab = tabPreviews.lastOrNull()

            if (isStacked) {
                val cardWidth = 20.dp
                val cardHeight = 25.dp
                val backTab = if (tabPreviews.size >= 2) {
                    tabPreviews[tabPreviews.size - 2]
                } else {
                    null
                }

                MiniTabPreviewCard(
                    tab = backTab,
                    isFront = false,
                    isPrivate = isPrivate,
                    containerColor = containerColor,
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    modifier = Modifier
                        .offset(x = (-4.5).dp, y = 1.dp)
                        .graphicsLayer {
                            rotationZ = -10f
                            scaleX = 0.90f
                            scaleY = 0.90f
                        },
                )
                MiniTabPreviewCard(
                    tab = frontTab,
                    isFront = true,
                    isPrivate = isPrivate,
                    containerColor = containerColor,
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    modifier = Modifier
                        .offset(x = 4.dp, y = (-1).dp)
                        .graphicsLayer { rotationZ = 7f },
                )
            } else {
                MiniTabPreviewCard(
                    tab = frontTab,
                    isFront = true,
                    isPrivate = isPrivate,
                    containerColor = containerColor,
                    cardWidth = 21.dp,
                    cardHeight = 26.dp,
                )
            }
        }
    }
}

@Composable
private fun MiniTabPreviewCard(
    tab: TabSummary?,
    isFront: Boolean,
    isPrivate: Boolean,
    containerColor: Color,
    cardWidth: Dp,
    cardHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val fallbackContainer = when {
        isFront && isPrivate -> cs.surfaceContainer
        isFront -> cs.surfaceContainerLowest
        isPrivate -> cs.surfaceContainerLow
        else -> cs.surfaceContainerHigh
    }
    val headerAccentColor = when {
        isFront && isPrivate -> cs.tertiary
        isFront -> cs.primary
        isPrivate -> cs.tertiary.copy(alpha = 0.45f)
        else -> cs.outlineVariant
    }
    val fallbackContent = when {
        isFront -> cs.onSurface
        else -> cs.onSurfaceVariant
    }
    val innerBorderColor = if (isPrivate) {
        cs.tertiary.copy(alpha = if (isFront) 0.35f else 0.2f)
    } else {
        cs.outlineVariant.copy(alpha = if (isFront) 0.55f else 0.35f)
    }

    Surface(
        modifier = modifier.size(width = cardWidth, height = cardHeight),
        shape = MiniCardShape,
        color = fallbackContainer,
        border = BorderStroke(1.5.dp, containerColor),
        shadowElevation = if (isFront) 3.dp else 1.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(MiniCardInnerShape)
                .border(0.75.dp, innerBorderColor, MiniCardInnerShape),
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
                                headerAccentColor = headerAccentColor,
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
                            headerAccentColor = headerAccentColor,
                            contentColor = fallbackContent,
                        )
                    }
                }
            } else {
                MiniTabFallbackContent(
                    url = "",
                    containerColor = fallbackContainer,
                    headerAccentColor = headerAccentColor,
                    contentColor = fallbackContent,
                )
            }
        }
    }
}

@Composable
private fun MiniTabFallbackContent(
    url: String,
    containerColor: Color,
    headerAccentColor: Color,
    contentColor: Color,
) {
    val initial = remember(url) {
        if (url.isBlank()) {
            null
        } else {
            LoreUrlUtils.extractDisplayHost(url)
                .firstOrNull()
                ?.uppercase()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(containerColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(headerAccentColor),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (!initial.isNullOrBlank()) {
                Text(
                    text = initial,
                    color = contentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun StackedTabPreviewsButtonSingleTabPreview() {
    LoreTheme {
        StackedTabPreviewsButton(
            tabPreviews = listOf(
                TabSummary(
                    id = "1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
            ),
            totalCount = 1,
            isPrivate = false,
            onClick = {},
        )
    }
}

@ThemePreviews
@Composable
private fun StackedTabPreviewsButtonPreview() {
    LoreTheme {
        StackedTabPreviewsButton(
            tabPreviews = listOf(
                TabSummary(
                    id = "1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
                TabSummary(
                    id = "2",
                    url = "https://developer.android.com",
                    title = "Android",
                    createdAtEpochMs = 1_700_000_001_000L,
                    lastAccessedAtEpochMs = 1_700_000_001_000L,
                ),
            ),
            totalCount = 2,
            isPrivate = false,
            onClick = {},
        )
    }
}

@ThemePreviews
@Composable
private fun StackedTabPreviewsButtonPrivatePreview() {
    LoreTheme {
        StackedTabPreviewsButton(
            tabPreviews = listOf(
                TabSummary(
                    id = "p1",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                    isPrivate = true,
                ),
            ),
            totalCount = 1,
            isPrivate = true,
            onClick = {},
        )
    }
}
