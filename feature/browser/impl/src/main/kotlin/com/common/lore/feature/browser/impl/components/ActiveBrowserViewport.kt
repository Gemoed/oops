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
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.lore.core.ui.LocalBrowserSharedTransitionScope
import com.common.lore.core.ui.collectSliceWithLifecycle
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.core.ui.rememberTabThumbnail
import com.common.lore.core.ui.sharedTabViewportBounds
import com.common.lore.feature.browser.impl.BrowserUiState
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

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
    onEditCurrentUrl: () -> Unit = {},
    onSwitchToAdjacentTab: (Boolean) -> Unit,
    onFindInPageQueryChanged: (String) -> Unit,
    onFindNextInPage: (Boolean) -> Unit,
    onClearFindInPage: () -> Unit,
    onRetryLoad: () -> Unit,
    onContinueToHttpSite: () -> Unit,
    commitCoordinator: SearchCommitTransitionCoordinator? = null,
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin? = { null },
    sheetMorphProgressProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    val session = activeState.session
    val progressFlow = controller.activeProgressState
    val isLoading by progressFlow.collectSliceWithLifecycle { it.isLoading }
    val progress by progressFlow.collectSliceWithLifecycle { it.progress }
    val hasPaintedFirstFrame by progressFlow.collectSliceWithLifecycle { it.hasPaintedFirstFrame }
    val animationsEnabled = rememberAreAnimationsEnabled()
    val density = LocalDensity.current
    val viewportCoverColor = if (session.isPrivate) {
        Color.Black
    } else {
        MaterialTheme.colorScheme.surface
    }
    val outerContainerColor = if (session.isPrivate) {
        Color.Black
    } else {
        MaterialTheme.colorScheme.background
    }
    val isFindInPageActive = !session.isFullscreen && session.findInPage.isActive

    LaunchedEffect(
        activeState.selectedTabId,
        isFindInPageActive,
        session.isFullscreen,
        activeState.scrollToHideToolbarEnabled,
        activeState.hasActivePage,
    ) {
        if (!activeState.scrollToHideToolbarEnabled ||
            isFindInPageActive ||
            session.isFullscreen ||
            !activeState.hasActivePage
        ) {
            bottomBarScrollBehavior?.state?.heightOffset = 0f
        }
    }

    var isUserPullRefreshing by remember(activeState.selectedTabId) { mutableStateOf(false) }
    var sawLoadingSincePullRefresh by remember(activeState.selectedTabId) { mutableStateOf(false) }
    LaunchedEffect(
        isUserPullRefreshing,
        isLoading,
        progress,
        session.error,
        activeState.selectedTabId,
    ) {
        if (!isUserPullRefreshing) {
            sawLoadingSincePullRefresh = false
            return@LaunchedEffect
        }
        if (session.error != null) {
            isUserPullRefreshing = false
            return@LaunchedEffect
        }
        if (isLoading && progress < 100) {
            sawLoadingSincePullRefresh = true
        } else if (sawLoadingSincePullRefresh && (!isLoading || progress >= 100)) {
            isUserPullRefreshing = false
        } else if (!isLoading) {
            delay(3_000L)
            isUserPullRefreshing = false
        }
    }

    var isFirstFrameReady by remember(activeState.selectedTabId) {
        mutableStateOf(hasPaintedFirstFrame || session.error != null)
    }
    LaunchedEffect(activeState.selectedTabId, hasPaintedFirstFrame, session.error) {
        if (session.error != null) {
            isFirstFrameReady = true
        } else if (hasPaintedFirstFrame) {
            if (!isFirstFrameReady) {
                isFirstFrameReady = true
            }
        } else {
            isFirstFrameReady = false
            delay(COLD_START_COVER_SAFETY_TIMEOUT_MS)
            isFirstFrameReady = true
        }
    }

    val isImeVisible = WindowInsets.isImeVisible

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(outerContainerColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (session.isFullscreen) {
                        Modifier
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    },
                ),
        ) {
            val isSharedTransitionActive =
                LocalBrowserSharedTransitionScope.current?.isTransitionActive == true
            val selectedTabId = activeState.selectedTabId
            val selectedThumbnailPath = activeState.tabPreviews
                .firstOrNull { it.id == selectedTabId }
                ?.thumbnailPath
            val thumbnailBitmap = if (session.error == null) {
                val thumbnailFlow = remember(selectedTabId) {
                    selectedTabId?.takeIf { it.isNotBlank() }?.let(TabPreviewBitmapCache::observeThumbnail)
                }
                rememberTabThumbnail(
                    tabId = selectedTabId,
                    thumbnailPath = selectedThumbnailPath,
                    thumbnailFlow = thumbnailFlow,
                    onWarmFromDisk = TabPreviewBitmapCache::prewarmFromDisk,
                )
            } else {
                null
            }
            val transitionBitmap = thumbnailBitmap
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
            val mediumShape = MaterialTheme.shapes.medium
            val viewportShape = if (session.isFullscreen) RectangleShape else mediumShape
            var cornerRadiusPx by remember(session.isFullscreen, mediumShape) {
                mutableFloatStateOf(
                    if (session.isFullscreen) 0f else with(density) { 12.dp.toPx() },
                )
            }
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
                        EnterExitState.Visible -> if (session.isFullscreen) 0.dp else 12.dp
                        EnterExitState.PreEnter, EnterExitState.PostExit -> 24.dp
                    }
                }
                animatedRadius.coerceAtLeast(0.dp)
            } else {
                if (session.isFullscreen) 0.dp else 12.dp
            }
            val isSurfaceVisible = !(isSharedTransitionActive && showSnapshotCover)
            val baseBarHeightPx = with(density) { BrowserBottomBarHeight.roundToPx() }
            val useDynamicToolbarClipping = useExternalBottomChrome &&
                activeState.scrollToHideToolbarEnabled &&
                !isFindInPageActive &&
                !session.isFullscreen &&
                activeState.hasActivePage
            val pullToRefreshState = rememberPullToRefreshState()

            val recessShiftPx = with(density) { 6.dp.toPx() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val morph = sheetMorphProgressProvider().coerceIn(0f, 1f)
                        if (morph > 0.001f) {
                            val recessScale = 1f - 0.024f * morph
                            scaleX = recessScale
                            scaleY = recessScale
                            translationY = -recessShiftPx * morph
                        }
                    }
                    .sharedTabViewportBounds(
                        tabId = activeState.selectedTabId,
                        cornerRadius = transitionCornerRadius,
                    )
                    .clip(viewportShape)
                    .onSizeChanged { size ->
                        cornerRadiusPx = if (
                            !session.isFullscreen &&
                            size.width > 0 &&
                            size.height > 0
                        ) {
                            mediumShape.topStart.toPx(
                                Size(size.width.toFloat(), size.height.toFloat()),
                                density,
                            )
                        } else if (session.isFullscreen) {
                            0f
                        } else {
                            with(density) { 12.dp.toPx() }
                        }
                    }
                    .then(
                        if (bottomBarScrollBehavior != null) {
                            Modifier.nestedScroll(bottomBarScrollBehavior.nestedScrollConnection)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (activeState.pullToRefreshEnabled && session.error == null && !session.isFullscreen) {
                    PullToRefreshBox(
                        isRefreshing = isUserPullRefreshing,
                        onRefresh = {
                            sawLoadingSincePullRefresh = false
                            isUserPullRefreshing = true
                            onRetryLoad()
                        },
                        state = pullToRefreshState,
                        indicator = {
                            LorePullToRefreshIndicator(
                                state = pullToRefreshState,
                                isRefreshing = isUserPullRefreshing,
                                isPrivate = session.isPrivate,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        DynamicClipBrowserSurface(
                            controller = controller,
                            isContentVisible = isSurfaceVisible,
                            coverColor = viewportCoverColor,
                            cornerRadiusPx = cornerRadiusPx,
                            useDynamicToolbarClipping = useDynamicToolbarClipping,
                            baseBottomBarPx = baseBarHeightPx,
                            bottomBarScrollBehavior = bottomBarScrollBehavior,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    DynamicClipBrowserSurface(
                        controller = controller,
                        isContentVisible = isSurfaceVisible,
                        coverColor = viewportCoverColor,
                        cornerRadiusPx = cornerRadiusPx,
                        useDynamicToolbarClipping = useDynamicToolbarClipping,
                        baseBottomBarPx = baseBarHeightPx,
                        bottomBarScrollBehavior = bottomBarScrollBehavior,
                        modifier = Modifier.fillMaxSize(),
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

                if (commitCoordinator != null) {
                    SearchCommitTransitionVeil(coordinator = commitCoordinator)
                }

                if (!session.isFullscreen) {
                    ViewportBrowserLoadingBar(
                        progressStateFlow = progressFlow,
                        isPrivate = session.isPrivate,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .graphicsLayer {
                                if (useDynamicToolbarClipping) {
                                    val visibleBarPx = (
                                        baseBarHeightPx +
                                            (bottomBarScrollBehavior?.state?.heightOffset ?: 0f)
                                        ).coerceIn(0f, baseBarHeightPx.toFloat())
                                    translationY = -visibleBarPx
                                }
                            },
                    )
                }
            }

            if (!session.isFullscreen) {
                if (useExternalBottomChrome) {
                    if (!isImeVisible && !useDynamicToolbarClipping) {
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(BrowserBottomBarHeight),
                        )
                    }
                } else {
                    BrowserBottomBar(
                        activeTabCount = activeState.activeTabCount,
                        tabPreviews = activeState.tabPreviews,
                        currentUrl = session.url,
                        isPrivate = session.isPrivate,
                        onEditCurrentUrl = onEditCurrentUrl,
                        onOpenTabs = onOpenTabs,
                        onOpenNewTabSearch = onOpenNewTabSearch,
                        onOpenPageOptions = onOpenPageOptions,
                        onSwipeToAdjacentTab = if (activeState.swipeAddressBarToSwitchTabsEnabled) {
                            onSwitchToAdjacentTab
                        } else {
                            null
                        },
                        activeSheetOriginProvider = activeSheetOriginProvider,
                        sheetMorphProgressProvider = sheetMorphProgressProvider,
                        scrollBehavior = bottomBarScrollBehavior,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isFindInPageActive,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = if (!isImeVisible) {
                ExitTransition.None
            } else {
                slideOutVertically(targetOffsetY = { it }) + fadeOut()
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding(),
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
}

private const val COLD_START_COVER_SAFETY_TIMEOUT_MS = 10_000L
