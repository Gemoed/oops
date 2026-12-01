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

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.common.url.LoreUrlUtils
import com.common.lore.core.designsystem.component.fluid.FluidBackdropController
import com.common.lore.core.designsystem.component.fluid.LocalFluidBackdropController
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.ui.BrowserAccelerateEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.lore.core.ui.OverviewTabCardMetrics
import com.common.lore.core.ui.calculateOverviewTabCardMetrics
import com.common.lore.core.ui.collectSliceWithLifecycle
import com.common.lore.core.ui.rememberTabThumbnail
import com.common.lore.core.ui.sharedTabViewportBounds
import com.common.lore.feature.tabs.impl.R
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Minimal overview preview card for an open tab:
 * - Header: site favicon and single-line truncated title (no close `X` button) with brisk
 *   ease-out slide-in on entry and fade-out when held in gather mode.
 * - Surface: display-proportional rounded preview card participating in `sharedBounds` viewport
 *   transitions. Private tabs render a solid black surface with centered [LoreIcons.AnonymousFilled].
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
    isLoading: Boolean = false,
    activeLoadingTabId: StateFlow<String?>? = null,
    headerAlpha: () -> Float = { 1f },
    isPagerScrolling: () -> Boolean = { false },
    onGatherStart: () -> Unit = {},
    onGatherDrag: (Float) -> Unit = {},
    onGatherRelease: (shouldClearAll: Boolean) -> Unit = {},
    fluidController: FluidBackdropController? = LocalFluidBackdropController.current,
    tabsFluidCoupling: TabsFluidCouplingState? = null,
) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current
    val navVisibilityScope = LocalBrowserNavAnimatedVisibilityScope.current
    val singleDragOffsetY = remember(tab.id) { Animatable(0f) }
    var rawSingleDragY by remember(tab.id) { mutableFloatStateOf(0f) }
    var lastEmittedSingleY by remember(tab.id) { mutableFloatStateOf(0f) }
    var cardCenterX by remember { mutableFloatStateOf(0f) }
    var cardBaseCenterY by remember { mutableFloatStateOf(0f) }
    var isActivelySingleDragging by remember(tab.id) { mutableStateOf(false) }
    var isSingleSwipingUp by remember(tab.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val host = remember(tab.url) { LoreUrlUtils.extractDisplayHost(tab.url) }
    val closeTabLabel = stringResource(R.string.feature_tabs_impl_close_tab)
    val a11yCustomActions = remember(closeTabLabel, onClose) {
        listOf(
            CustomAccessibilityAction(label = closeTabLabel) {
                onClose()
                true
            },
        )
    }

    val singleCloseThresholdPx = with(density) { 140.dp.toPx() }
    val clearAllThresholdPx = with(density) { 155.dp.toPx() }
    val flingMinDragPx = with(density) { 44.dp.toPx() }
    val flingTargetPx = with(density) { (metrics.viewportHeight * 1.08f).toPx() }
    val flingVelocityThresholdPx = -1250f

    val dragHeaderAlphaState = animateFloatAsState(
        targetValue = if (isSingleSwipingUp) 0f else 1f,
        animationSpec = tween(durationMillis = 85, easing = BrowserStandardEasing),
        label = "tabCardHeaderAlpha",
    )

    // Keep pointerInput on a stationary wrapper so vertical card translation never oscillates coordinates.
    Box(
        modifier = modifier
            .width(metrics.cardWidth)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                cardCenterX = pos.x + coords.size.width * 0.5f
                cardBaseCenterY = pos.y + coords.size.height * 0.5f
            }
            .tabCardPointerGestures(
                tabId = tab.id,
                viewportHeightKey = metrics.viewportHeight,
                viewConfiguration = viewConfiguration,
                haptic = haptic,
                singleCloseThresholdPx = singleCloseThresholdPx,
                clearAllThresholdPx = clearAllThresholdPx,
                flingMinDragPx = flingMinDragPx,
                flingVelocityThresholdPx = flingVelocityThresholdPx,
                isPagerScrolling = isPagerScrolling,
                onClick = onClick,
                onSingleSwipeStart = {
                    isSingleSwipingUp = true
                    isActivelySingleDragging = true
                    lastEmittedSingleY = 0f
                },
                onSingleSwipeDrag = { dragY ->
                    rawSingleDragY = dragY
                    val dy = dragY - lastEmittedSingleY
                    lastEmittedSingleY = dragY
                    tabsFluidCoupling?.emitSingleCardDelta(
                        fluidController = fluidController,
                        cardCenterX = cardCenterX,
                        cardCenterY = cardBaseCenterY + dragY,
                        deltaY = dy,
                        isDismissing = false,
                    )
                },
                onSingleSwipeRelease = { releaseOffsetY, shouldDismiss ->
                    scope.launch {
                        singleDragOffsetY.snapTo(releaseOffsetY)
                        lastEmittedSingleY = releaseOffsetY
                        isActivelySingleDragging = false
                        if (shouldDismiss) {
                            singleDragOffsetY.animateTo(
                                targetValue = -flingTargetPx,
                                animationSpec = tween(
                                    durationMillis = 115,
                                    easing = BrowserAccelerateEasing,
                                ),
                            ) {
                                val dy = value - lastEmittedSingleY
                                lastEmittedSingleY = value
                                tabsFluidCoupling?.emitSingleCardDelta(
                                    fluidController = fluidController,
                                    cardCenterX = cardCenterX,
                                    cardCenterY = cardBaseCenterY + value,
                                    deltaY = dy,
                                    isDismissing = true,
                                )
                            }
                            onClose()
                        } else {
                            isSingleSwipingUp = false
                            singleDragOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.60f,
                                    stiffness = 560f,
                                ),
                            ) {
                                val dy = value - lastEmittedSingleY
                                lastEmittedSingleY = value
                                tabsFluidCoupling?.emitSingleCardDelta(
                                    fluidController = fluidController,
                                    cardCenterX = cardCenterX,
                                    cardCenterY = cardBaseCenterY + value,
                                    deltaY = dy,
                                    isDismissing = false,
                                )
                            }
                        }
                    }
                },
                onGatherStart = onGatherStart,
                onGatherDrag = onGatherDrag,
                onGatherRelease = onGatherRelease,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = if (isActivelySingleDragging) {
                        rawSingleDragY
                    } else {
                        singleDragOffsetY.value
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TabPreviewCardHeader(
                tab = tab,
                host = host,
                navVisibilityScope = navVisibilityScope,
                alphaProvider = { dragHeaderAlphaState.value * headerAlpha() },
            )

            val animatedCornerRadius = if (navVisibilityScope != null && isSelected) {
                val radius by navVisibilityScope.transition.animateDp(
                    transitionSpec = {
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 1100f,
                        )
                    },
                    label = "tabCardCornerRadius",
                ) { transitionState ->
                    when (transitionState) {
                        EnterExitState.Visible -> metrics.cornerRadius
                        EnterExitState.PreEnter, EnterExitState.PostExit -> 0.dp
                    }
                }
                radius.coerceAtLeast(0.dp)
            } else {
                metrics.cornerRadius
            }
            val shape = RoundedCornerShape(animatedCornerRadius)
            val borderStroke = if (tab.isPrivate) {
                BorderStroke(width = 0.75.dp, color = Color.White.copy(alpha = 0.14f))
            } else {
                null
            }

            Surface(
                modifier = Modifier
                    .width(metrics.cardWidth)
                    .height(metrics.cardHeight)
                    .sharedTabViewportBounds(
                        tabId = tab.id,
                        cornerRadius = animatedCornerRadius,
                    )
                    .semantics {
                        role = Role.Button
                        selected = isSelected
                        onClick {
                            onClick()
                            true
                        }
                        customActions = a11yCustomActions
                    },
                shape = shape,
                color = if (tab.isPrivate) Color.Black else cs.surfaceContainerHigh,
                border = borderStroke,
                shadowElevation = 0.dp,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (tab.isPrivate) {
                        PrivateTabCardContent(cardWidth = metrics.cardWidth)
                    } else {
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
                                contentDescription = tab.displayTitleOrNull(),
                                contentScale = ContentScale.FillWidth,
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
                                var loadFailed by remember(thumbPath) { mutableStateOf(false) }
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (loadFailed) {
                                        TabPreviewFallback(
                                            tab = tab,
                                            host = host,
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(cs.surfaceContainerHigh),
                                        )
                                    }
                                    AsyncImage(
                                        model = request,
                                        contentDescription = tab.displayTitleOrNull(),
                                        contentScale = ContentScale.FillWidth,
                                        alignment = Alignment.TopCenter,
                                        onError = { loadFailed = true },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            } else {
                                TabPreviewFallback(
                                    tab = tab,
                                    host = host,
                                )
                            }
                        }
                    }

                    TabCardLoadingIndicator(
                        tabId = tab.id,
                        isPrivate = tab.isPrivate,
                        isLoading = isLoading,
                        activeLoadingTabId = activeLoadingTabId,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.TopCenter),
                    )
                }
            }
        }
    }
}

@Composable
private fun TabCardLoadingIndicator(
    tabId: String,
    isPrivate: Boolean,
    isLoading: Boolean,
    activeLoadingTabId: StateFlow<String?>?,
    modifier: Modifier = Modifier,
) {
    val observedLoading by if (activeLoadingTabId != null) {
        activeLoadingTabId.collectSliceWithLifecycle(key = tabId) { it == tabId }
    } else {
        remember { mutableStateOf(false) }
    }
    if (isLoading || observedLoading) {
        val cs = MaterialTheme.colorScheme
        LinearProgressIndicator(
            modifier = modifier,
            color = if (isPrivate) cs.tertiary else cs.primary,
            trackColor = Color.Transparent,
        )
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
            painter = painterResource(LoreIcons.AnonymousFilled),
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
