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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.BrowserSurface
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.lore.core.ui.LocalBrowserSharedTransitionScope
import com.common.lore.core.ui.sharedTabViewportBounds
import com.common.lore.feature.browser.impl.BrowserUiState
import kotlinx.coroutines.delay

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
internal fun ActiveBrowserViewport(
    controller: BrowserController,
    activeState: BrowserUiState.Active,
    bottomBarScrollBehavior: BottomAppBarScrollBehavior?,
    useExternalBottomChrome: Boolean,
    onOpenTabs: () -> Unit,
    onOpenNewTabSearch: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onSwitchToAdjacentTab: (Boolean) -> Unit,
    onFindInPageQueryChanged: (String) -> Unit,
    onFindNextInPage: (Boolean) -> Unit,
    onClearFindInPage: () -> Unit,
    onRetryLoad: () -> Unit,
    onContinueToHttpSite: () -> Unit,
    isCommitRevealPending: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val session = activeState.session
    val animationsEnabled = rememberAreAnimationsEnabled()
    val viewportCoverColor = if (session.isPrivate) {
        Color.Black
    } else {
        MaterialTheme.colorScheme.surface
    }

    var isUserPullRefreshing by remember(activeState.selectedTabId) { mutableStateOf(false) }
    LaunchedEffect(session.isLoading, session.error, activeState.selectedTabId) {
        if (!session.isLoading || session.error != null) {
            isUserPullRefreshing = false
        }
    }

    var isFirstFrameReady by remember(activeState.selectedTabId) {
        mutableStateOf(session.hasPaintedFirstFrame || session.error != null)
    }
    LaunchedEffect(activeState.selectedTabId, session.hasPaintedFirstFrame, session.error) {
        if (session.error != null) {
            isFirstFrameReady = true
        } else if (session.hasPaintedFirstFrame) {
            if (!isFirstFrameReady) {
                delay(FIRST_FRAME_SWAP_SETTLE_MS)
                isFirstFrameReady = true
            }
        } else {
            isFirstFrameReady = false
            delay(COLD_START_COVER_SAFETY_TIMEOUT_MS)
            isFirstFrameReady = true
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (session.isPrivate && !session.isFullscreen) {
            PrivateModeBanner(modifier = Modifier.statusBarsPadding())
        }
        val isSharedTransitionActive =
            LocalBrowserSharedTransitionScope.current?.isTransitionActive == true
        val selectedThumbnailPath = activeState.tabPreviews
            .firstOrNull { it.id == activeState.selectedTabId }
            ?.thumbnailPath
        val transitionBitmap = if (session.error == null) {
            TabPreviewBitmapCache.rememberBitmap(
                tabId = activeState.selectedTabId,
                thumbnailPath = selectedThumbnailPath,
            )
        } else {
            null
        }
        var keepPostTransitionCover by remember(activeState.selectedTabId) {
            mutableStateOf(false)
        }
        LaunchedEffect(isSharedTransitionActive, activeState.selectedTabId) {
            if (isSharedTransitionActive) {
                keepPostTransitionCover = true
            } else if (keepPostTransitionCover) {
                delay(70L)
                keepPostTransitionCover = false
            }
        }
        val showColdStartCover = session.error == null && !isFirstFrameReady
        val isSharedCoverActive = (isSharedTransitionActive || keepPostTransitionCover) &&
            (transitionBitmap != null || session.isPrivate)
        val showSnapshotCover = session.error == null && (showColdStartCover || isSharedCoverActive)
        val navVisibilityScope = LocalBrowserNavAnimatedVisibilityScope.current
        val transitionCornerRadius = if (navVisibilityScope != null) {
            val animatedRadius by navVisibilityScope.transition.animateDp(
                transitionSpec = {
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 1100f,
                    )
                },
                label = "browserViewportTransitionCornerRadius",
            ) { transitionState ->
                when (transitionState) {
                    EnterExitState.Visible -> 0.dp
                    EnterExitState.PreEnter, EnterExitState.PostExit -> 24.dp
                }
            }
            animatedRadius.coerceAtLeast(0.dp)
        } else {
            0.dp
        }
        val isSurfaceVisible = !(isSharedTransitionActive && showSnapshotCover)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .sharedTabViewportBounds(
                    tabId = activeState.selectedTabId,
                    cornerRadius = transitionCornerRadius,
                )
                .then(
                    if (bottomBarScrollBehavior != null) {
                        Modifier.nestedScroll(bottomBarScrollBehavior.nestedScrollConnection)
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (session.isFullscreen || session.isPrivate) {
                        Modifier
                    } else {
                        Modifier.statusBarsPadding()
                    },
                ),
        ) {
            if (activeState.pullToRefreshEnabled && session.error == null) {
                PullToRefreshBox(
                    isRefreshing = isUserPullRefreshing,
                    onRefresh = {
                        isUserPullRefreshing = true
                        onRetryLoad()
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    BrowserSurface(
                        controller = controller,
                        modifier = Modifier.fillMaxSize(),
                        isContentVisible = isSurfaceVisible,
                        coverColor = viewportCoverColor,
                    )
                }
            } else {
                BrowserSurface(
                    controller = controller,
                    modifier = Modifier.fillMaxSize(),
                    isContentVisible = isSurfaceVisible,
                    coverColor = viewportCoverColor,
                )
            }

            if (session.error == null) {
                ActiveTabColdStartCover(
                    visible = showSnapshotCover,
                    transitionBitmap = transitionBitmap,
                    isPrivate = session.isPrivate,
                    fallbackSurfaceColor = viewportCoverColor,
                    fadeOutDurationMs = when {
                        !animationsEnabled -> 0
                        isSharedCoverActive -> 75
                        else -> COLD_START_COVER_FADE_MS
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            session.error?.let { error ->
                BrowserErrorOverlay(
                    error = error,
                    onRetry = onRetryLoad,
                    onContinueToHttpSite = onContinueToHttpSite,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (!session.isFullscreen) {
                BrowserLoadingBar(
                    isLoading = session.isLoading,
                    progress = session.progress,
                    isPrivate = session.isPrivate,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = !session.isFullscreen && session.findInPage.isActive,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .imePadding(),
            ) {
                FindInPageBar(
                    state = session.findInPage,
                    onQueryChanged = onFindInPageQueryChanged,
                    onFindPrevious = { onFindNextInPage(false) },
                    onFindNext = { onFindNextInPage(true) },
                    onClose = onClearFindInPage,
                )
            }
        }

        if (!session.isFullscreen) {
            val navBottomInsets = WindowInsets.navigationBars
                .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
            val isImeVisible = WindowInsets.isImeVisible

            if (useExternalBottomChrome) {
                if (!isImeVisible) {
                    val density = LocalDensity.current
                    val scrollOffsetDp = with(density) {
                        (bottomBarScrollBehavior?.state?.heightOffset ?: 0f).toDp()
                    }
                    val reservedBarHeight = (BrowserBottomBarHeight + scrollOffsetDp).coerceAtLeast(0.dp)
                    Spacer(
                        modifier = Modifier
                            .windowInsetsPadding(navBottomInsets)
                            .height(reservedBarHeight),
                    )
                }
            } else {
                BrowserBottomBar(
                    activeTabCount = activeState.activeTabCount,
                    tabPreviews = activeState.tabPreviews,
                    isPrivate = session.isPrivate,
                    onOpenTabs = onOpenTabs,
                    onOpenNewTabSearch = onOpenNewTabSearch,
                    onOpenPageOptions = onOpenPageOptions,
                    onSwipeToAdjacentTab = if (activeState.swipeAddressBarToSwitchTabsEnabled) {
                        onSwitchToAdjacentTab
                    } else {
                        null
                    },
                    isCommitRevealPending = isCommitRevealPending,
                    scrollBehavior = bottomBarScrollBehavior,
                    modifier = Modifier.windowInsetsPadding(navBottomInsets),
                )
            }
        }
    }
}

@Composable
internal fun ActiveTabColdStartCover(
    visible: Boolean,
    transitionBitmap: ImageBitmap?,
    isPrivate: Boolean,
    fallbackSurfaceColor: Color,
    fadeOutDurationMs: Int = COLD_START_COVER_FADE_MS,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = EnterTransition.None,
        exit = if (fadeOutDurationMs > 0) {
            fadeOut(
                animationSpec = tween(
                    durationMillis = fadeOutDurationMs,
                    easing = BrowserStandardEasing,
                ),
            )
        } else {
            ExitTransition.None
        },
        modifier = modifier,
    ) {
        when {
            transitionBitmap != null && !isPrivate -> {
                Image(
                    bitmap = transitionBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            isPrivate -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                )
            }

            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fallbackSurfaceColor),
                )
            }
        }
    }
}

private const val FIRST_FRAME_SWAP_SETTLE_MS = 64L
private const val COLD_START_COVER_SAFETY_TIMEOUT_MS = 10_000L
private const val COLD_START_COVER_FADE_MS = 220

@ThemePreviews
@Composable
private fun ActiveTabColdStartCoverSurfacePreview() {
    LoreTheme {
        ActiveTabColdStartCover(
            visible = true,
            transitionBitmap = null,
            isPrivate = false,
            fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@ThemePreviews
@Composable
private fun ActiveTabColdStartCoverPrivatePreview() {
    LoreTheme {
        ActiveTabColdStartCover(
            visible = true,
            transitionBitmap = null,
            isPrivate = true,
            fallbackSurfaceColor = Color.Black,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
