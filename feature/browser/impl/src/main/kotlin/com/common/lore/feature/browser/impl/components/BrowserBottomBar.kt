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
package com.common.lore.feature.browser.impl.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.feature.browser.impl.R
import java.io.File
import java.net.URI
import kotlin.math.abs

/** Maximum height of the compact browser bottom bar (`<= 64.dp`). */
val BrowserBottomBarHeight = 64.dp

private val BrowserBottomBarHorizontalPadding = 20.dp
private val BottomBarPillWidth = 84.dp
private val BottomBarPillHeight = 48.dp

/**
 * Shared state driving [PersistentBrowserBottomChrome] across `BrowserNavKey` and `TabsNavKey`.
 */
@Immutable
data class BrowserChromeVisibilityState(
    val isVisible: Boolean = false,
    val hasOpenTabs: Boolean = false,
    val isTabSwitcherOpen: Boolean = false,
    val isPrivate: Boolean = false,
    val activeTabCount: Int = 0,
    val tabPreviews: List<TabSummary> = emptyList(),
    val isCommitRevealPending: Boolean = false,
)

/**
 * Persistent bottom chrome layer shared between the Browser screen and Tab Switcher:
 * - Base layer: Bottom-right Settings wide small [IconButton] sitting beneath the right bar slot,
 *   uncovered whenever the bar container is hidden (Tab Switcher or No Open Tabs).
 * - Sliding layer: Compact (`<= 64.dp`) [BottomAppBar] container carrying the left
 *   [StackedTabPreviewsButton] and right Page Options wide small [IconButton], sliding vertically
 *   downward out of view on Tab Switcher entry or No Open Tabs and upward once a tab is open.
 * - Stationary center slot: Wide pill `+` [NewTabSearchPillButton] that stays anchored (`0.dp`
 *   jump) across Browser <-> Tab Switcher <-> No Open Tabs transitions and follows scroll-to-hide
 *   only on active pages.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersistentBrowserBottomChrome(
    state: BrowserChromeVisibilityState,
    onOpenTabs: () -> Unit,
    onOpenNewTabSearch: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)? = null,
    scrollBehavior: BottomAppBarScrollBehavior? = null,
    modifier: Modifier = Modifier,
) {
    val isBarContainerHidden = state.isTabSwitcherOpen || !state.hasOpenTabs
    val isSettingsVisibleAndInteractive = isBarContainerHidden && !state.isCommitRevealPending
    val isAtmosphericBackdropChrome = isBarContainerHidden
    val animationsEnabled = rememberAreAnimationsEnabled()
    val commitRevealAlpha = remember {
        Animatable(if (state.isCommitRevealPending) 0f else 1f)
    }

    LaunchedEffect(state.isCommitRevealPending, animationsEnabled) {
        if (state.isCommitRevealPending) {
            commitRevealAlpha.snapTo(0f)
        } else if (!animationsEnabled) {
            commitRevealAlpha.snapTo(1f)
        } else if (commitRevealAlpha.value < 1f) {
            commitRevealAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = REVEAL_FADE_DURATION_MS,
                    easing = BrowserStandardEasing,
                ),
            )
        }
    }

    LaunchedEffect(isBarContainerHidden, scrollBehavior) {
        if (isBarContainerHidden) {
            scrollBehavior?.state?.heightOffset = 0f
        }
    }

    AnimatedVisibility(
        visible = state.isVisible,
        enter = slideInVertically(
            animationSpec = tween(durationMillis = 150, easing = BrowserStandardEasing),
        ) { it } + fadeIn(animationSpec = tween(durationMillis = 110, easing = BrowserStandardEasing)),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 130, easing = BrowserExitEasing),
        ) { it } + fadeOut(animationSpec = tween(durationMillis = 90)),
        modifier = modifier.fillMaxWidth(),
    ) {
        val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val barContainerHeight = BrowserBottomBarHeight + navBottomPadding
        val activeScrollBehavior = if (isBarContainerHidden) null else scrollBehavior
        val scrollTranslationY = activeScrollBehavior?.state?.heightOffset ?: 0f
        val barSlideFraction by animateFloatAsState(
            targetValue = if (isBarContainerHidden) 1f else 0f,
            animationSpec = tween(durationMillis = 155, easing = FastOutSlowInEasing),
            label = "bottomBarSlideFraction",
        )
        val isScrolledCollapsed = (activeScrollBehavior?.state?.collapsedFraction ?: 0f) > 0.05f

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barContainerHeight)
                .clipToBounds()
                .graphicsLayer { alpha = commitRevealAlpha.value }
                .then(
                    if (state.isCommitRevealPending) {
                        Modifier.clearAndSetSemantics {}
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Base layer: stationary bottom-right Settings button always present beneath the bar,
            // uncovered whenever the bar container is hidden (Tab Switcher or No Open Tabs).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = navBottomPadding)
                    .height(BrowserBottomBarHeight)
                    .padding(horizontal = BrowserBottomBarHorizontalPadding)
                    .graphicsLayer {
                        alpha = if (isScrolledCollapsed) 0f else 1f
                    }
                    .then(
                        if (isSettingsVisibleAndInteractive) {
                            Modifier
                        } else {
                            Modifier.clearAndSetSemantics {}
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(BottomBarPillWidth))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    BottomBarWideIconButton(
                        onClick = {
                            if (isSettingsVisibleAndInteractive) {
                                onOpenSettings()
                            }
                        },
                        enabled = isSettingsVisibleAndInteractive,
                        iconRes = LoreIcons.SettingsGearFilled,
                        contentDescription = stringResource(R.string.feature_browser_impl_menu_settings),
                        tint = if (isAtmosphericBackdropChrome) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }

            // Sliding layer: always-composed opaque BottomAppBar container + outline + previews + arrow,
            // gliding symmetrically downward when hidden and upward over Settings when tabs open.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = barSlideFraction * size.height
                    }
                    .then(
                        if (isBarContainerHidden) {
                            Modifier.clearAndSetSemantics {}
                        } else {
                            Modifier
                        },
                    ),
            ) {
                BrowserSlidingBarContainer(
                    activeTabCount = state.activeTabCount,
                    tabPreviews = state.tabPreviews,
                    isPrivate = state.isPrivate,
                    navBottomPadding = navBottomPadding,
                    onOpenTabs = {
                        if (!isBarContainerHidden) {
                            onOpenTabs()
                        }
                    },
                    onOpenPageOptions = {
                        if (!isBarContainerHidden) {
                            onOpenPageOptions()
                        }
                    },
                    onSwipeToAdjacentTab = if (isBarContainerHidden) null else onSwipeToAdjacentTab,
                    scrollBehavior = activeScrollBehavior,
                )
            }

            // Stationary center `+` pill button: anchored in place across Browser <-> Tab Switcher <-> No Open Tabs.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = navBottomPadding)
                    .height(BrowserBottomBarHeight)
                    .graphicsLayer { translationY = scrollTranslationY },
                contentAlignment = Alignment.Center,
            ) {
                NewTabSearchPillButton(
                    isPrivate = state.isPrivate,
                    isNoOpenTabsBackdrop = isAtmosphericBackdropChrome,
                    onClick = onOpenNewTabSearch,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowserBottomBar(
    activeTabCount: Int,
    tabPreviews: List<TabSummary>,
    isPrivate: Boolean = false,
    onOpenTabs: () -> Unit,
    onOpenNewTabSearch: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)? = null,
    isCommitRevealPending: Boolean = false,
    modifier: Modifier = Modifier,
    scrollBehavior: BottomAppBarScrollBehavior? = null,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val commitRevealAlpha = remember {
        Animatable(if (isCommitRevealPending) 0f else 1f)
    }
    LaunchedEffect(isCommitRevealPending, animationsEnabled) {
        if (isCommitRevealPending) {
            commitRevealAlpha.snapTo(0f)
        } else if (!animationsEnabled) {
            commitRevealAlpha.snapTo(1f)
        } else if (commitRevealAlpha.value < 1f) {
            commitRevealAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = REVEAL_FADE_DURATION_MS,
                    easing = BrowserStandardEasing,
                ),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(BrowserBottomBarHeight)
            .graphicsLayer { alpha = commitRevealAlpha.value },
        contentAlignment = Alignment.Center,
    ) {
        BrowserSlidingBarContainer(
            activeTabCount = activeTabCount,
            tabPreviews = tabPreviews,
            isPrivate = isPrivate,
            navBottomPadding = 0.dp,
            onOpenTabs = onOpenTabs,
            onOpenPageOptions = onOpenPageOptions,
            onSwipeToAdjacentTab = onSwipeToAdjacentTab,
            scrollBehavior = scrollBehavior,
        )
        NewTabSearchPillButton(
            isPrivate = isPrivate,
            onClick = onOpenNewTabSearch,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserSlidingBarContainer(
    activeTabCount: Int,
    tabPreviews: List<TabSummary>,
    isPrivate: Boolean,
    navBottomPadding: Dp,
    onOpenTabs: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)?,
    scrollBehavior: BottomAppBarScrollBehavior?,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isPrivate) {
        MaterialTheme.colorScheme.surfaceDim
    } else {
        BottomAppBarDefaults.containerColor
    }
    val contentColor = MaterialTheme.colorScheme.onSurface
    val outlineColor = lerp(containerColor, contentColor, 0.1f)

    BottomAppBar(
        modifier = modifier
            .height(BrowserBottomBarHeight + navBottomPadding)
            .pointerInput(onOpenPageOptions, onSwipeToAdjacentTab) {
                var totalDx = 0f
                var totalDy = 0f
                var triggered = false
                detectDragGestures(
                    onDragStart = {
                        totalDx = 0f
                        totalDy = 0f
                        triggered = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDx += dragAmount.x
                        totalDy += dragAmount.y
                        if (!triggered && totalDy < -60f && abs(totalDy) > abs(totalDx)) {
                            triggered = true
                            onOpenPageOptions()
                        } else if (!triggered &&
                            onSwipeToAdjacentTab != null &&
                            abs(totalDx) > 96f &&
                            abs(totalDx) > abs(totalDy)
                        ) {
                            triggered = true
                            onSwipeToAdjacentTab(totalDx < 0f)
                        }
                    },
                )
            },
        containerColor = Color.Transparent,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0),
        scrollBehavior = scrollBehavior,
        contentPadding = PaddingValues(0.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            color = containerColor,
            contentColor = contentColor,
            tonalElevation = 3.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalDivider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    thickness = 1.dp,
                    color = outlineColor,
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = navBottomPadding)
                        .padding(horizontal = BrowserBottomBarHorizontalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        StackedTabPreviewsButton(
                            tabPreviews = tabPreviews,
                            totalCount = activeTabCount.coerceAtLeast(tabPreviews.size),
                            isPrivate = isPrivate,
                            barContainerColor = containerColor,
                            contentColor = contentColor,
                            onClick = onOpenTabs,
                        )
                    }

                    Spacer(modifier = Modifier.width(BottomBarPillWidth))

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        BottomBarWideIconButton(
                            onClick = onOpenPageOptions,
                            iconRes = LoreIcons.ChevronUp,
                            contentDescription = stringResource(R.string.feature_browser_impl_page_options_button),
                            tint = contentColor,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomBarPillButton(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .width(BottomBarPillWidth)
            .height(BottomBarPillHeight)
            .semantics { this.contentDescription = contentDescription },
        shapes = ButtonDefaults.shapes(),
        contentPadding = contentPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        elevation = null,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomBarWideIconButton(
    onClick: () -> Unit,
    @DrawableRes iconRes: Int,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier.size(
            IconButtonDefaults.smallContainerSize(
                widthOption = IconButtonDefaults.IconButtonWidthOption.Wide,
            ),
        ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(IconButtonDefaults.smallIconSize),
        )
    }
}

@Composable
private fun StackedTabPreviewsButton(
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
            val cachedBitmap = TabPreviewBitmapCache.rememberBitmap(
                tabId = tab.id,
                thumbnailPath = tab.thumbnailPath,
            )
            var lastRenderedBitmap by remember(tab.id) { mutableStateOf<ImageBitmap?>(null) }
            if (cachedBitmap != null) {
                lastRenderedBitmap = cachedBitmap
            }
            val retainedBitmap = cachedBitmap ?: lastRenderedBitmap
            if (retainedBitmap != null) {
                Image(
                    bitmap = retainedBitmap,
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
                    SubcomposeAsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = { success ->
                            lastRenderedBitmap = success.result.drawable.toBitmap().asImageBitmap()
                        },
                        loading = {
                            MiniTabFallbackContent(
                                url = tab.url,
                                containerColor = fallbackContainer,
                                contentColor = fallbackContent,
                            )
                        },
                        error = {
                            MiniTabFallbackContent(
                                url = tab.url,
                                containerColor = fallbackContainer,
                                contentColor = fallbackContent,
                            )
                        },
                    )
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
        runCatching { URI(url).host }.getOrNull()
            ?.removePrefix("www.")
            ?.firstOrNull()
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NewTabSearchPillButton(
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isNoOpenTabsBackdrop: Boolean = false,
) {
    val description = stringResource(R.string.feature_browser_impl_new_tab_search_button)
    val pillContainerColor = when {
        isNoOpenTabsBackdrop -> Color.White.copy(alpha = 0.16f)
        isPrivate -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val pillContentColor = when {
        isNoOpenTabsBackdrop -> Color.White
        isPrivate -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    BottomBarPillButton(
        onClick = onClick,
        containerColor = pillContainerColor,
        contentColor = pillContentColor,
        contentDescription = description,
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(LoreIcons.Plus),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarEmptyPreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 0,
            tabPreviews = emptyList(),
            isPrivate = false,
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarSingleTabPreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 1,
            tabPreviews = listOf(
                TabSummary(
                    id = "t1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
            ),
            isPrivate = false,
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarMultipleTabsPreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 2,
            tabPreviews = listOf(
                TabSummary(
                    id = "t1",
                    url = "https://example.org",
                    title = "Example",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
                TabSummary(
                    id = "t2",
                    url = "https://developer.android.com/compose",
                    title = "Compose",
                    createdAtEpochMs = 1_700_000_001_000L,
                    lastAccessedAtEpochMs = 1_700_000_001_000L,
                ),
            ),
            isPrivate = false,
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarPrivatePreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 2,
            tabPreviews = listOf(
                TabSummary(
                    id = "p1",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                    isPrivate = true,
                ),
                TabSummary(
                    id = "p2",
                    url = "https://wikipedia.org",
                    title = "Wikipedia",
                    createdAtEpochMs = 1_700_000_001_000L,
                    lastAccessedAtEpochMs = 1_700_000_001_000L,
                    isPrivate = true,
                ),
            ),
            isPrivate = true,
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun PersistentBrowserBottomChromeTabSwitcherPreview() {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            LoreAtmosphericBackdrop(modifier = Modifier.fillMaxSize())
            PersistentBrowserBottomChrome(
                state = BrowserChromeVisibilityState(
                    isVisible = true,
                    hasOpenTabs = true,
                    isTabSwitcherOpen = true,
                    isPrivate = false,
                    activeTabCount = 2,
                ),
                onOpenTabs = {},
                onOpenNewTabSearch = {},
                onOpenPageOptions = {},
                onOpenSettings = {},
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarNoOpenTabsPreview() {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            LoreAtmosphericBackdrop(modifier = Modifier.fillMaxSize())
            PersistentBrowserBottomChrome(
                state = BrowserChromeVisibilityState(
                    isVisible = true,
                    hasOpenTabs = false,
                    isTabSwitcherOpen = false,
                    isPrivate = false,
                    activeTabCount = 0,
                ),
                onOpenTabs = {},
                onOpenNewTabSearch = {},
                onOpenPageOptions = {},
                onOpenSettings = {},
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun PersistentBrowserBottomChromeCommitRevealPendingPreview() {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            PersistentBrowserBottomChrome(
                state = BrowserChromeVisibilityState(
                    isVisible = true,
                    hasOpenTabs = true,
                    isTabSwitcherOpen = false,
                    isPrivate = false,
                    activeTabCount = 1,
                    isCommitRevealPending = true,
                ),
                onOpenTabs = {},
                onOpenNewTabSearch = {},
                onOpenPageOptions = {},
                onOpenSettings = {},
            )
        }
    }
}
