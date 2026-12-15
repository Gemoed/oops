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
package com.common.oops.feature.browser.impl.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animateDp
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.common.oops.core.browser.BrowserSurfaceHost
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.ui.BrowserSurfaceStateHolder
import com.common.oops.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.oops.core.ui.LocalBrowserSharedTransitionScope
import com.common.oops.core.ui.LocalTabThumbnailCache
import com.common.oops.core.ui.OopsMotion
import com.common.oops.core.ui.collectSliceWithLifecycle
import com.common.oops.core.ui.rememberAreAnimationsEnabled
import com.common.oops.core.ui.rememberTabThumbnail
import com.common.oops.core.ui.sharedTabViewportBounds
import com.common.oops.feature.browser.impl.BrowserUiState
import com.common.oops.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
internal fun ActiveBrowserViewport(
    tabsStateFlow: StateFlow<BrowserTabsSnapshot>,
    progressFlow: StateFlow<ActiveTabProgressState>,
    surfaceHost: BrowserSurfaceHost,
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
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin? = { null },
    sheetMorphProgressProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    val session = activeState.session
    val isLoading by progressFlow.collectSliceWithLifecycle { it.isLoading }
    val hasPaintedFirstFrame by progressFlow.collectSliceWithLifecycle { it.hasPaintedFirstFrame }
    val animationsEnabled = rememberAreAnimationsEnabled()
    val expressiveMotionScheme = OopsMotion.expressive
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
    LaunchedEffect(
        isUserPullRefreshing,
        session.error,
        activeState.selectedTabId,
        progressFlow,
    ) {
        if (!isUserPullRefreshing) return@LaunchedEffect
        if (session.error != null) {
            isUserPullRefreshing = false
            return@LaunchedEffect
        }
        var sawLoadingSincePullRefresh = false
        val timeoutJob = launch {
            delay(3_000L)
            if (!sawLoadingSincePullRefresh) {
                isUserPullRefreshing = false
            }
        }
        try {
            progressFlow.collect { progressState ->
                if (progressState.isLoading && progressState.progress < 100) {
                    sawLoadingSincePullRefresh = true
                    timeoutJob.cancel()
                } else if (sawLoadingSincePullRefresh && (!progressState.isLoading || progressState.progress >= 100)) {
                    isUserPullRefreshing = false
                }
            }
        } finally {
            timeoutJob.cancel()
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
    val statusBars = WindowInsets.statusBars
    val collapseFractionProvider: () -> Float = {
        if (session.isFullscreen || bottomBarScrollBehavior == null) {
            0f
        } else {
            val limit = bottomBarScrollBehavior.state.heightOffsetLimit
            val offset = bottomBarScrollBehavior.state.heightOffset
            if (limit < -0.5f) (offset / limit).coerceIn(0f, 1f) else 0f
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(outerContainerColor),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            val isSharedTransitionActive =
                LocalBrowserSharedTransitionScope.current?.isTransitionActive == true
            val selectedTabId = activeState.selectedTabId
            val selectedThumbnailPath = activeState.tabPreviews
                .firstOrNull { it.id == selectedTabId }
                ?.thumbnailPath
            val showColdStartCover = session.error == null && !isFirstFrameReady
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
            val needTransitionBitmap = session.error == null &&
                !session.isPrivate &&
                (showColdStartCover || isSharedTransitionActive || keepPostTransitionCover)
            val thumbnailBitmap = if (needTransitionBitmap) {
                val thumbnailCache = LocalTabThumbnailCache.current
                val thumbnailFlow = remember(selectedTabId, thumbnailCache) {
                    selectedTabId?.takeIf { it.isNotBlank() }?.let(thumbnailCache::observeThumbnail)
                }
                rememberTabThumbnail(
                    tabId = selectedTabId,
                    thumbnailPath = selectedThumbnailPath,
                    thumbnailFlow = thumbnailFlow,
                    onWarmFromDisk = thumbnailCache::prewarmFromDisk,
                )
            } else {
                null
            }
            val transitionBitmap = thumbnailBitmap
            val isSharedCoverActive = (isSharedTransitionActive || keepPostTransitionCover) &&
                (transitionBitmap != null || session.isPrivate)
            val showSnapshotCover = session.error == null && (showColdStartCover || isSharedCoverActive)
            val mediumShape = MaterialTheme.shapes.medium
            val viewportShape = if (session.isFullscreen || !isSharedTransitionActive) {
                RectangleShape
            } else {
                mediumShape
            }
            val surfaceStateHolder = remember { BrowserSurfaceStateHolder() }
            LaunchedEffect(session.isFullscreen, surfaceStateHolder) {
                if (session.isFullscreen) {
                    surfaceStateHolder.setCornerRadiusPx(0f)
                }
            }
            val navVisibilityScope = LocalBrowserNavAnimatedVisibilityScope.current
            val cornerRadiusSpatialSpec = expressiveMotionScheme.fastSpatialSpec<androidx.compose.ui.unit.Dp>()
            val transitionCornerRadius = if (navVisibilityScope != null) {
                val animatedRadius by navVisibilityScope.transition.animateDp(
                    transitionSpec = { cornerRadiusSpatialSpec },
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
            val baseBarHeightPx = with(density) { BrowserBottomBarHeight.roundToPx() }
            val useDynamicToolbarClipping = useExternalBottomChrome &&
                activeState.scrollToHideToolbarEnabled &&
                !isFindInPageActive &&
                !session.isFullscreen &&
                activeState.hasActivePage
            val pullToRefreshState = rememberPullToRefreshState()

            val recessShiftPx = with(density) { 6.dp.toPx() }
            val isPullToRefreshEnabled = activeState.pullToRefreshEnabled &&
                session.error == null &&
                !session.isFullscreen
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(viewportCoverColor)
                    .pullToRefresh(
                        isRefreshing = isUserPullRefreshing,
                        state = pullToRefreshState,
                        enabled = isPullToRefreshEnabled,
                        onRefresh = {
                            isUserPullRefreshing = true
                            onRetryLoad()
                        },
                    )
                    .then(
                        if (bottomBarScrollBehavior != null) {
                            Modifier.nestedScroll(bottomBarScrollBehavior.nestedScrollConnection)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (session.isFullscreen) {
                                Modifier
                            } else {
                                Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            },
                        )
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
                        .then(
                            if (!session.isFullscreen && isSharedTransitionActive) {
                                Modifier.clip(viewportShape)
                            } else {
                                Modifier
                            },
                        )
                        .onSizeChanged { size ->
                            val nextCornerRadiusPx = if (
                                !session.isFullscreen &&
                                (isSharedTransitionActive || keepPostTransitionCover) &&
                                size.width > 0 &&
                                size.height > 0
                            ) {
                                mediumShape.topStart.toPx(
                                    Size(size.width.toFloat(), size.height.toFloat()),
                                    density,
                                )
                            } else {
                                0f
                            }
                            surfaceStateHolder.setCornerRadiusPx(nextCornerRadiusPx)
                        },
                ) {
                    DynamicClipBrowserSurface(
                        tabsStateFlow = tabsStateFlow,
                        progressStateFlow = progressFlow,
                        surfaceHost = surfaceHost,
                        surfaceStateHolder = surfaceStateHolder,
                        isContentVisible = isSurfaceVisible,
                        coverColor = viewportCoverColor,
                        useDynamicToolbarClipping = useDynamicToolbarClipping,
                        baseBottomBarPx = baseBarHeightPx,
                        bottomBarScrollBehavior = bottomBarScrollBehavior,
                        modifier = Modifier
                            .fillMaxSize()
                            .layout { measurable, constraints ->
                                val topInsetPx = if (session.isFullscreen) 0 else statusBars.getTop(this)
                                val fullHeight = (constraints.maxHeight + topInsetPx).coerceAtLeast(0)
                                val placeable = measurable.measure(
                                    constraints.copy(
                                        minHeight = fullHeight,
                                        maxHeight = fullHeight,
                                    ),
                                )
                                layout(constraints.maxWidth, constraints.maxHeight) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                            .graphicsLayer {
                                translationY = if (session.isFullscreen) {
                                    0f
                                } else {
                                    -statusBars.getTop(this).toFloat() * collapseFractionProvider()
                                }
                            },
                    )

                    if (session.error == null) {
                        ActiveTabColdStartCover(
                            visible = showSnapshotCover,
                            transitionBitmap = transitionBitmap,
                            isPrivate = session.isPrivate,
                            fallbackSurfaceColor = viewportCoverColor,
                            tabId = activeState.selectedTabId,
                            fadeOutAnimationSpec = when {
                                !animationsEnabled -> null
                                isSharedCoverActive -> expressiveMotionScheme.fastEffectsSpec()
                                else -> expressiveMotionScheme.defaultEffectsSpec()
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
                }

                if (isPullToRefreshEnabled) {
                    OopsPullToRefreshIndicator(
                        state = pullToRefreshState,
                        isRefreshing = isUserPullRefreshing,
                        isPrivate = session.isPrivate,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .graphicsLayer {
                                translationY = if (session.isFullscreen) {
                                    0f
                                } else {
                                    statusBars.getTop(this).toFloat() * (1f - collapseFractionProvider())
                                }
                            },
                    )
                }

                if (!session.isFullscreen) {
                    StatusBarScrim(
                        isPrivate = session.isPrivate,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .graphicsLayer {
                                alpha = collapseFractionProvider()
                            },
                    )
                }
            }

            if (!session.isFullscreen && !useExternalBottomChrome) {
                BrowserBottomBar(
                    activeTabCount = activeState.activeTabCount,
                    tabPreviews = activeState.tabPreviews,
                    currentUrl = session.url,
                    isPrivate = session.isPrivate,
                    addressBarDisplayText = activeState.addressBarDisplayText,
                    addressBarFaviconUrl = activeState.addressBarFaviconUrl,
                    addressBarSearchEngineId = activeState.addressBarSearchEngineId,
                    isAddressBarSearchQuery = activeState.isAddressBarSearchQuery,
                    progressStateFlow = progressFlow,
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

        AnimatedVisibility(
            visible = !useExternalBottomChrome && isFindInPageActive,
            enter = slideInVertically(
                animationSpec = expressiveMotionScheme.fastSpatialSpec(),
                initialOffsetY = { it },
            ) + fadeIn(animationSpec = expressiveMotionScheme.fastEffectsSpec()),
            exit = if (!isImeVisible) {
                ExitTransition.None
            } else {
                slideOutVertically(
                    animationSpec = expressiveMotionScheme.fastSpatialSpec(),
                    targetOffsetY = { it },
                ) + fadeOut(animationSpec = expressiveMotionScheme.fastEffectsSpec())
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

@Composable
private fun StatusBarScrim(
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
) {
    val scrimBaseColor = if (isPrivate) {
        Color.Black
    } else {
        MaterialTheme.colorScheme.surface
    }
    val statusBars = WindowInsets.statusBars
    Box(
        modifier = modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val statusBarHeightPx = statusBars.getTop(this)
                val featherPx = STATUS_BAR_SCRIM_FEATHER_HEIGHT.roundToPx()
                val totalHeightPx = statusBarHeightPx + featherPx
                val placeable = measurable.measure(
                    constraints.copy(minHeight = totalHeightPx, maxHeight = totalHeightPx),
                )
                layout(placeable.width, placeable.height) {
                    placeable.placeRelative(0, 0)
                }
            }
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to scrimBaseColor.copy(alpha = 0.85f),
                        0.72f to scrimBaseColor.copy(alpha = 0.55f),
                        1.0f to Color.Transparent,
                    ),
                )
            },
    )
}

private val STATUS_BAR_SCRIM_FEATHER_HEIGHT = 18.dp

@ThemePreviews
@Composable
private fun StatusBarScrimPreview() {
    OopsTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(Color(0xFF3A7BD5)),
        ) {
            StatusBarScrim(
                isPrivate = false,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}
