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
package com.common.lore.feature.tabs.impl.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.feature.tabs.impl.R
import kotlinx.coroutines.launch
import java.io.File
import java.net.URI
import kotlin.math.roundToInt

/**
 * Ark-style preview card for an active or private tab, displaying a header (favicon, title, close)
 * above a tall rounded preview card showing the captured webpage screenshot or a branded fallback.
 * In stacked carousel mode (`compact == false`), supports vertical swipe-up to close.
 */
@Composable
internal fun TabPreviewCard(
    tab: TabSummary,
    isSelected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val dragOffset = remember(tab.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val host = remember(tab.url) { extractDisplayHost(tab.url) }

    val cardModifier = modifier
        .then(if (compact) Modifier.fillMaxWidth() else Modifier.widthIn(max = 300.dp).fillMaxWidth())
        .offset { IntOffset(0, dragOffset.value.roundToInt()) }
        .graphicsLayer {
            alpha = 1f - (-dragOffset.value / 900f).coerceIn(0f, 0.8f)
        }
        .then(
            if (compact) {
                Modifier
            } else {
                Modifier.pointerInput(tab.id) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (dragOffset.value < -240f) {
                                    dragOffset.animateTo(
                                        targetValue = -1800f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    )
                                    onClose()
                                } else {
                                    dragOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                dragOffset.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        },
                    ) { change, dy ->
                        change.consume()
                        scope.launch {
                            dragOffset.snapTo((dragOffset.value + dy).coerceAtMost(40f))
                        }
                    }
                }
            },
        )

    Column(
        modifier = cardModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, bottom = if (compact) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabFaviconBadge(
                faviconUrl = tab.faviconUrl,
                host = host,
                isPrivate = tab.isPrivate,
                size = if (compact) 22.dp else 28.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = tab.displayTitleOrNull()
                    ?: stringResource(R.string.feature_tabs_impl_untitled_tab),
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(if (compact) 28.dp else 32.dp),
            ) {
                Icon(
                    painter = painterResource(LoreIcons.Close),
                    contentDescription = stringResource(R.string.feature_tabs_impl_close_tab),
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                    tint = cs.onSurfaceVariant,
                )
            }
        }

        val shape = RoundedCornerShape(if (compact) 22.dp else 34.dp)
        val borderStroke = if (isSelected) {
            BorderStroke(
                width = 3.dp,
                color = if (tab.isPrivate) cs.tertiary else cs.primary,
            )
        } else {
            BorderStroke(
                width = 1.dp,
                color = cs.outlineVariant.copy(alpha = 0.4f),
            )
        }

        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (compact) 0.72f else 0.62f)
                .semantics { selected = isSelected },
            shape = shape,
            color = cs.surfaceContainerHigh,
            border = borderStroke,
            shadowElevation = if (isSelected) 8.dp else 2.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val thumbPath = tab.thumbnailPath
                if (!thumbPath.isNullOrBlank()) {
                    val context = LocalContext.current
                    val request = remember(thumbPath) {
                        ImageRequest.Builder(context)
                            .data(File(thumbPath))
                            .crossfade(true)
                            .build()
                    }
                    SubcomposeAsyncImage(
                        model = request,
                        contentDescription = tab.displayTitleOrNull(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                        loading = {
                            TabPreviewFallback(
                                tab = tab,
                                host = host,
                                compact = compact,
                            )
                        },
                        error = {
                            TabPreviewFallback(
                                tab = tab,
                                host = host,
                                compact = compact,
                            )
                        },
                    )
                } else {
                    TabPreviewFallback(
                        tab = tab,
                        host = host,
                        compact = compact,
                    )
                }

                if (tab.isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.TopCenter),
                        color = if (tab.isPrivate) cs.tertiary else cs.primary,
                        trackColor = Color.Transparent,
                    )
                }
            }
        }
    }
}

@Composable
private fun TabPreviewFallback(
    tab: TabSummary,
    host: String,
    compact: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val badgeContainer = if (tab.isPrivate) cs.tertiaryContainer else cs.primaryContainer
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TabFaviconBadge(
                faviconUrl = tab.faviconUrl,
                host = host,
                isPrivate = tab.isPrivate,
                size = if (compact) 56.dp else 84.dp,
                shape = RoundedCornerShape(if (compact) 18.dp else 26.dp),
                containerColor = badgeContainer,
            )
            if (host.isNotBlank()) {
                Text(
                    text = host,
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
internal fun TabFaviconBadge(
    faviconUrl: String?,
    host: String,
    isPrivate: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(size / 3.2f),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val cs = MaterialTheme.colorScheme
    val letter = host.firstOrNull()?.uppercase() ?: if (isPrivate) "P" else "•"
    val letterColor = if (isPrivate) cs.tertiary else cs.primary

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        if (!faviconUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = faviconUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(size * 0.62f)
                    .clip(RoundedCornerShape(size / 8)),
                loading = {
                    FaviconInitialText(letter = letter, size = size, color = letterColor)
                },
                error = {
                    FaviconInitialText(letter = letter, size = size, color = letterColor)
                },
            )
        } else {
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

@Composable
internal fun TabPreviewAvatar(
    thumbnailPath: String?,
    faviconUrl: String?,
    modifier: Modifier = Modifier,
) {
    val model: Any? = when {
        !thumbnailPath.isNullOrBlank() -> File(thumbnailPath)
        !faviconUrl.isNullOrBlank() -> faviconUrl
        else -> null
    }
    val contentScale = if (!thumbnailPath.isNullOrBlank()) {
        ContentScale.Crop
    } else {
        ContentScale.Fit
    }

    Surface(
        modifier = modifier.size(44.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        if (model != null) {
            SubcomposeAsyncImage(
                model = model,
                contentDescription = null,
                contentScale = contentScale,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
                error = { TabAvatarFallbackIcon() },
                loading = { TabAvatarFallbackIcon() },
            )
        } else {
            TabAvatarFallbackIcon()
        }
    }
}

@Composable
private fun TabAvatarFallbackIcon() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(LoreIcons.Language),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun extractDisplayHost(rawUrl: String): String = runCatching { URI(rawUrl).host }.getOrNull()?.removePrefix("www.").orEmpty()

@ThemePreviews
@Composable
private fun TabPreviewCardCarouselPreview() {
    LoreTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Box(modifier = Modifier.padding(24.dp)) {
                TabPreviewCard(
                    tab = TabSummary(
                        id = "1",
                        url = "https://developer.android.com/jetpack/compose",
                        title = "Jetpack Compose",
                        createdAtEpochMs = 1_700_000_000_000L,
                        lastAccessedAtEpochMs = 1_700_000_000_000L,
                    ),
                    isSelected = true,
                    compact = false,
                    onClick = {},
                    onClose = {},
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun TabPreviewCardCompactPrivatePreview() {
    LoreTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Box(modifier = Modifier.width(180.dp).padding(12.dp)) {
                TabPreviewCard(
                    tab = TabSummary(
                        id = "p1",
                        url = "https://duckduckgo.com",
                        title = "DuckDuckGo Private",
                        createdAtEpochMs = 1_700_000_000_000L,
                        lastAccessedAtEpochMs = 1_700_000_000_000L,
                        isPrivate = true,
                        isLoading = true,
                    ),
                    isSelected = true,
                    compact = true,
                    onClick = {},
                    onClose = {},
                )
            }
        }
    }
}
