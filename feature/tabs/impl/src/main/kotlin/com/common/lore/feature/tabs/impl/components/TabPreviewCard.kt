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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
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
import com.common.lore.core.ui.BrowserSpatialEaseOut
import com.common.lore.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.lore.core.ui.OverviewTabCardMetrics
import com.common.lore.core.ui.calculateOverviewTabCardMetrics
import com.common.lore.core.ui.sharedTabViewportBounds
import com.common.lore.feature.tabs.impl.R
import kotlinx.coroutines.launch
import java.io.File
import java.net.URI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class CardGestureMode {
    Pending,
    HorizontalPager,
    SingleSwipeUp,
    Gathered,
}

/**
 * Minimal overview preview card for an open tab:
 * - Header: site favicon and single-line truncated title (no close `X` button) with brisk
 *   ease-out slide-in on entry and fade-out when held in gather mode.
 * - Surface: display-proportional rounded preview card participating in `sharedBounds` viewport
 *   transitions. Private tabs render a solid black surface with centered [LoreIcons.IncognitoFilled].
 * - Gestures: tap to select, upward swipe to close single tab, or press-and-hold to gather all
 *   cards with optional continuous upward swipe to clear all tabs.
 */
@Composable
internal fun TabPreviewCard(
    tab: TabSummary,
    isSelected: Boolean,
    metrics: OverviewTabCardMetrics,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    headerAlpha: Float = 1f,
    onGatherStart: () -> Unit = {},
    onGatherDrag: (Float) -> Unit = {},
    onGatherRelease: (shouldClearAll: Boolean) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current
    val navVisibilityScope = LocalBrowserNavAnimatedVisibilityScope.current
    val singleDragOffsetY = remember(tab.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val host = remember(tab.url) { extractDisplayHost(tab.url) }
    val closeTabLabel = stringResource(R.string.feature_tabs_impl_close_tab)

    val singleCloseThresholdPx = with(density) { 100.dp.toPx() }
    val clearAllThresholdPx = with(density) { 120.dp.toPx() }
    val flingTargetPx = with(density) { (metrics.viewportHeight * 1.2f).toPx() }

    val cardModifier = modifier
        .width(metrics.cardWidth)
        .offset { IntOffset(0, singleDragOffsetY.value.roundToInt()) }
        .graphicsLayer {
            alpha = 1f - (-singleDragOffsetY.value / 900f).coerceIn(0f, 0.8f)
        }

    Column(
        modifier = cardModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val headerSlideModifier = if (navVisibilityScope != null) {
            with(navVisibilityScope) {
                Modifier.animateEnterExit(
                    enter = slideInVertically(
                        animationSpec = tween(durationMillis = 220, easing = BrowserSpatialEaseOut),
                    ) { -it } + fadeIn(
                        animationSpec = tween(durationMillis = 180, easing = BrowserSpatialEaseOut),
                    ),
                    exit = slideOutVertically(
                        animationSpec = tween(durationMillis = 160, easing = BrowserSpatialEaseOut),
                    ) { -it } + fadeOut(
                        animationSpec = tween(durationMillis = 120, easing = BrowserSpatialEaseOut),
                    ),
                )
            }
        } else {
            Modifier
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(headerSlideModifier)
                .graphicsLayer { alpha = headerAlpha }
                .padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabFaviconBadge(
                faviconUrl = tab.faviconUrl,
                host = host,
                isPrivate = tab.isPrivate,
                size = 24.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = tab.displayTitleOrNull()
                    ?: stringResource(R.string.feature_tabs_impl_untitled_tab),
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        val shape = RoundedCornerShape(metrics.cornerRadius)
        val borderStroke = if (isSelected) {
            BorderStroke(
                width = 1.5.dp,
                color = if (tab.isPrivate) cs.tertiary.copy(alpha = 0.6f) else cs.primary.copy(alpha = 0.45f),
            )
        } else {
            BorderStroke(
                width = 1.dp,
                color = cs.outlineVariant.copy(alpha = 0.25f),
            )
        }

        Surface(
            modifier = Modifier
                .width(metrics.cardWidth)
                .height(metrics.cardHeight)
                .sharedTabViewportBounds(
                    tabId = tab.id,
                    cornerRadius = metrics.cornerRadius,
                )
                .semantics {
                    role = Role.Button
                    selected = isSelected
                    onClick {
                        onClick()
                        true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction(label = closeTabLabel) {
                            onClose()
                            true
                        },
                    )
                }
                .pointerInput(tab.id, metrics.viewportHeight) {
                    val touchSlop = viewConfiguration.touchSlop
                    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalDx = 0f
                        var totalDy = 0f
                        var mode = CardGestureMode.Pending
                        val startTimeMs = System.currentTimeMillis()

                        while (mode == CardGestureMode.Pending) {
                            val elapsedMs = System.currentTimeMillis() - startTimeMs
                            val remainingMs = (longPressTimeoutMs - elapsedMs).coerceAtLeast(1L)
                            val event = withTimeoutOrNull(remainingMs) {
                                awaitPointerEvent()
                            }
                            if (event == null) {
                                mode = CardGestureMode.Gathered
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onGatherStart()
                                break
                            }
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                onClick()
                                return@awaitEachGesture
                            }
                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y
                            if (hypot(totalDx, totalDy) > touchSlop) {
                                if (abs(totalDx) > abs(totalDy)) {
                                    mode = CardGestureMode.HorizontalPager
                                    return@awaitEachGesture
                                } else if (totalDy < 0f) {
                                    mode = CardGestureMode.SingleSwipeUp
                                    change.consume()
                                    scope.launch {
                                        singleDragOffsetY.snapTo(totalDy.coerceAtMost(24f))
                                    }
                                } else {
                                    return@awaitEachGesture
                                }
                            }
                        }

                        var gatherDragY = 0f
                        while (mode == CardGestureMode.SingleSwipeUp || mode == CardGestureMode.Gathered) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                break
                            }
                            val delta = change.positionChange()
                            change.consume()
                            if (mode == CardGestureMode.SingleSwipeUp) {
                                scope.launch {
                                    singleDragOffsetY.snapTo(
                                        (singleDragOffsetY.value + delta.y).coerceAtMost(36f),
                                    )
                                }
                            } else {
                                gatherDragY = (gatherDragY + delta.y).coerceAtMost(48f)
                                onGatherDrag(gatherDragY)
                            }
                        }

                        if (mode == CardGestureMode.SingleSwipeUp) {
                            scope.launch {
                                if (singleDragOffsetY.value < -singleCloseThresholdPx) {
                                    singleDragOffsetY.animateTo(
                                        targetValue = -flingTargetPx,
                                        animationSpec = tween(
                                            durationMillis = 220,
                                            easing = BrowserSpatialEaseOut,
                                        ),
                                    )
                                    onClose()
                                } else {
                                    singleDragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                        } else if (mode == CardGestureMode.Gathered) {
                            onGatherRelease(gatherDragY < -clearAllThresholdPx)
                        }
                    }
                },
            shape = shape,
            color = if (tab.isPrivate) Color.Black else cs.surfaceContainerHigh,
            border = borderStroke,
            shadowElevation = if (isSelected) 10.dp else 4.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (tab.isPrivate) {
                    PrivateTabCardContent(cardWidth = metrics.cardWidth)
                } else {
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
                                )
                            },
                            error = {
                                TabPreviewFallback(
                                    tab = tab,
                                    host = host,
                                )
                            },
                        )
                    } else {
                        TabPreviewFallback(
                            tab = tab,
                            host = host,
                        )
                    }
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
private fun PrivateTabCardContent(cardWidth: Dp) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(LoreIcons.IncognitoFilled),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size((cardWidth * 0.22f).coerceIn(44.dp, 68.dp)),
        )
    }
}

@Composable
private fun TabPreviewFallback(
    tab: TabSummary,
    host: String,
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
                size = 80.dp,
                shape = RoundedCornerShape(24.dp),
                containerColor = badgeContainer,
            )
            if (host.isNotBlank()) {
                Text(
                    text = host,
                    style = MaterialTheme.typography.bodyMedium,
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

private fun extractDisplayHost(rawUrl: String): String = runCatching { URI(rawUrl).host }.getOrNull()?.removePrefix("www.").orEmpty()

@ThemePreviews
@Composable
private fun TabPreviewCardNormalPreview() {
    LoreTheme {
        val metrics = calculateOverviewTabCardMetrics(
            availableWidth = 412.dp,
            availableHeight = 760.dp,
            viewportWidth = 412.dp,
            viewportHeight = 915.dp,
        )
        Surface(color = MaterialTheme.colorScheme.surface) {
            Box(modifier = Modifier.padding(24.dp)) {
                TabPreviewCard(
                    tab = TabSummary(
                        id = "1",
                        url = "https://developer.android.com/jetpack/compose",
                        title = "Jetpack Compose — Android Developers",
                        createdAtEpochMs = 1_700_000_000_000L,
                        lastAccessedAtEpochMs = 1_700_000_000_000L,
                    ),
                    isSelected = true,
                    metrics = metrics,
                    onClick = {},
                    onClose = {},
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun TabPreviewCardPrivatePreview() {
    LoreTheme {
        val metrics = calculateOverviewTabCardMetrics(
            availableWidth = 412.dp,
            availableHeight = 760.dp,
            viewportWidth = 412.dp,
            viewportHeight = 915.dp,
        )
        Surface(color = MaterialTheme.colorScheme.surface) {
            Box(modifier = Modifier.padding(24.dp)) {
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
                    metrics = metrics,
                    onClick = {},
                    onClose = {},
                )
            }
        }
    }
}
