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
package com.common.lore.feature.tabs.impl

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.component.fluid.LocalFluidBackdropController
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.ui.AtmosphericSystemBarsEffect
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.lore.core.ui.LocalSuppressBrowserSharedTransition
import com.common.lore.core.ui.LoreNoOpenTabsStage
import com.common.lore.core.ui.calculateOverviewTabCardMetrics
import com.common.lore.core.ui.rememberLoreChromeHaptics
import com.common.lore.feature.tabs.impl.components.TAB_GATHER_ANCHOR_SCALE
import com.common.lore.feature.tabs.impl.components.TabGatherGestureState
import com.common.lore.feature.tabs.impl.components.TabPreviewCard
import com.common.lore.feature.tabs.impl.components.TabsGatherClearAllHintOverlay
import com.common.lore.feature.tabs.impl.components.directionalTabCardEnterExitModifier
import com.common.lore.feature.tabs.impl.components.rememberTabGatherCoordinator
import com.common.lore.feature.tabs.impl.components.rememberTabsFluidCouplingState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.absoluteValue

private val SwitcherBottomChromeClearance = 64.dp

@Composable
internal fun TabsRoute(
    onOpenArchivedTabs: () -> Unit,
    onDismiss: () -> Unit,
    onShowUndoSnackbar: suspend (message: String, actionLabel: String) -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: TabsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val undoLabel = stringResource(R.string.feature_tabs_impl_undo)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                TabsEvent.DismissSheet -> onDismiss()

                is TabsEvent.ShowUndoSnackbar -> {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        val undone = withContext(NonCancellable) {
                            onShowUndoSnackbar(event.message, undoLabel)
                        }
                        if (undone) {
                            viewModel.onUndoClose()
                        }
                    }
                }
            }
        }
    }

    BackHandler(onBack = onDismiss)

    TabsSheetScreen(
        uiState = uiState,
        onOpenArchivedTabs = onOpenArchivedTabs,
        onDismiss = onDismiss,
        onTabClick = viewModel::onTabClick,
        onCloseTab = viewModel::onCloseTab,
        onClearAllTabs = viewModel::onClearAllTabs,
        activeLoadingTabId = viewModel.activeLoadingTabId,
        modifier = modifier,
    )
}

@Composable
internal fun TabsSheetScreen(
    uiState: TabsUiState,
    onDismiss: () -> Unit,
    onTabClick: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onClearAllTabs: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenArchivedTabs: () -> Unit = {},
    activeLoadingTabId: StateFlow<String?> = remember { MutableStateFlow(null) },
    initialGatherState: TabGatherGestureState = TabGatherGestureState.Resting,
) {
    val readyState = uiState as TabsUiState.Ready
    val backgroundInteraction = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    val (gatherCoordinator, gatherProgressState) = rememberTabGatherCoordinator(
        initialGatherState = initialGatherState,
        scope = scope,
    )
    val gatherState = gatherCoordinator.gatherState
    var frozenTabsDuringExit by remember { mutableStateOf<List<TabSummary>?>(null) }
    var frozenSelectedTabIdDuringExit by remember { mutableStateOf<String?>(null) }
    var suppressEmptyForClosingTransition by remember { mutableStateOf(false) }
    val navVisibilityScope = LocalBrowserNavAnimatedVisibilityScope.current
    val isNavExiting = navVisibilityScope?.transition?.targetState == EnterExitState.PostExit
    val suppressSharedTransition = LocalSuppressBrowserSharedTransition.current
    var lastObservedEmpty by remember { mutableStateOf(readyState.tabs.isEmpty()) }
    var freezeEmptyDuringNavExit by remember { mutableStateOf(false) }
    if ((isNavExiting || suppressSharedTransition) && lastObservedEmpty && frozenTabsDuringExit == null) {
        freezeEmptyDuringNavExit = true
    } else if (!isNavExiting && !suppressSharedTransition) {
        lastObservedEmpty = readyState.tabs.isEmpty()
        freezeEmptyDuringNavExit = false
    }
    val displayTabs = when {
        freezeEmptyDuringNavExit -> emptyList()
        frozenTabsDuringExit != null -> frozenTabsDuringExit!!
        else -> readyState.tabs
    }
    val activeTransitionTabId = frozenSelectedTabIdDuringExit ?: readyState.selectedTabId

    if (displayTabs.isNotEmpty() && suppressEmptyForClosingTransition) {
        suppressEmptyForClosingTransition = false
    }

    DisposableEffect(Unit) {
        onDispose {
            gatherCoordinator.reset()
            frozenTabsDuringExit = null
            frozenSelectedTabIdDuringExit = null
            suppressEmptyForClosingTransition = false
            freezeEmptyDuringNavExit = false
        }
    }

    LaunchedEffect(readyState.tabs.isEmpty()) {
        if (readyState.tabs.isEmpty()) {
            gatherCoordinator.gatherState = TabGatherGestureState.Resting
        }
    }

    val isPrivateActive = remember(displayTabs, activeTransitionTabId) {
        displayTabs.firstOrNull { it.id == activeTransitionTabId }?.isPrivate == true
    }

    val isInspectionMode = LocalInspectionMode.current
    if (!isInspectionMode) {
        AtmosphericSystemBarsEffect()
    }
    val fluidController = LocalFluidBackdropController.current
    val tabsFluidCoupling = rememberTabsFluidCouplingState()

    LaunchedEffect(gatherCoordinator, fluidController) {
        if (fluidController == null) return@LaunchedEffect
        snapshotFlow {
            if (gatherCoordinator.gatherState is TabGatherGestureState.Gathered) {
                gatherCoordinator.gatherDragY
            } else {
                gatherCoordinator.gatherReleaseAnimY.value
            }
        }.collect { offsetY ->
            val currentGatherState = gatherCoordinator.gatherState
            if (currentGatherState is TabGatherGestureState.Resting && offsetY == 0f) {
                tabsFluidCoupling.resetGatherBaseline()
            } else {
                tabsFluidCoupling.onGatherOffsetChanged(
                    fluidController = fluidController,
                    offsetY = offsetY,
                    isClearingAll = currentGatherState is TabGatherGestureState.ClearingAll,
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { layoutSize ->
                tabsFluidCoupling.updateViewport(
                    widthPx = layoutSize.width.toFloat(),
                    heightPx = layoutSize.height.toFloat(),
                )
            }
            .clickable(
                interactionSource = backgroundInteraction,
                indication = null,
                enabled = gatherState is TabGatherGestureState.Resting && displayTabs.isNotEmpty(),
                onClick = onDismiss,
            ),
    ) {
        LoreAtmosphericBackdrop(
            modifier = Modifier.fillMaxSize(),
            isPrivateTintActive = isPrivateActive,
        )

        if (displayTabs.isEmpty()) {
            if (!suppressEmptyForClosingTransition) {
                LoreNoOpenTabsStage(
                    animateLogoEntry = false,
                    emblemContentDescription = stringResource(R.string.feature_tabs_impl_lore_emblem_description),
                    bottomChromeClearance = SwitcherBottomChromeClearance * 0.5f,
                    renderBackdrop = false,
                    applySystemBarsEffect = false,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val density = LocalDensity.current
                    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val browserViewportHeight = (maxHeight - statusBarTopPadding).coerceAtLeast(1.dp)
                    val metrics = remember(maxWidth, browserViewportHeight) {
                        calculateOverviewTabCardMetrics(
                            availableWidth = maxWidth,
                            availableHeight = browserViewportHeight,
                            viewportWidth = maxWidth,
                            viewportHeight = browserViewportHeight,
                            headerClearance = 56.dp,
                        )
                    }
                    val availableHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                    val slotStridePx = with(density) { (metrics.cardWidth + metrics.pageSpacing).toPx() }
                    val statusBarTopPx = with(density) { statusBarTopPadding.roundToPx() }
                    val fallbackCardHeightPx = with(density) { (metrics.cardHeight + 34.dp).roundToPx() }
                    var anchorCardHeightPx by remember { mutableIntStateOf(0) }
                    val selectedIndex = remember(displayTabs, activeTransitionTabId) {
                        displayTabs.indexOfFirst { it.id == activeTransitionTabId }
                            .takeIf { it >= 0 }
                            ?: displayTabs.lastIndex
                    }
                    val pagerState = rememberPagerState(initialPage = selectedIndex) { displayTabs.size }
                    val chromeHaptics = rememberLoreChromeHaptics()
                    val latestDisplayTabs by rememberUpdatedState(displayTabs)
                    LaunchedEffect(pagerState, chromeHaptics) {
                        var lastScrollTabId = latestDisplayTabs.getOrNull(pagerState.currentPage)?.id
                        snapshotFlow {
                            val currentId = latestDisplayTabs.getOrNull(pagerState.currentPage)?.id
                            pagerState.isScrollInProgress to currentId
                        }.collect { (isScrolling, currentId) ->
                            if (currentId != null && currentId != lastScrollTabId) {
                                if (isScrolling) {
                                    chromeHaptics.performTabScrollTick()
                                }
                                lastScrollTabId = currentId
                            }
                        }
                    }
                    LaunchedEffect(pagerState, fluidController, slotStridePx) {
                        if (fluidController == null || slotStridePx <= 0f) return@LaunchedEffect
                        snapshotFlow {
                            (pagerState.currentPage + pagerState.currentPageOffsetFraction) * slotStridePx
                        }.collect { scrollPx ->
                            tabsFluidCoupling.onPagerScrollChanged(fluidController, scrollPx)
                        }
                    }
                    val closingReflowOffsetX = remember { Animatable(0f) }
                    var reflowStartPage by remember { mutableIntStateOf(0) }
                    var reflowFromLeft by remember { mutableStateOf(true) }
                    var suppressSelectionSnap by remember { mutableStateOf(false) }

                    LaunchedEffect(readyState.selectedTabId) {
                        if (suppressSelectionSnap) {
                            suppressSelectionSnap = false
                            return@LaunchedEffect
                        }
                        if (pagerState.isScrollInProgress || frozenTabsDuringExit != null) {
                            return@LaunchedEffect
                        }
                        val target = displayTabs.indexOfFirst { it.id == readyState.selectedTabId }
                            .takeIf { it >= 0 }
                            ?: displayTabs.lastIndex
                        if (target in displayTabs.indices && target != pagerState.currentPage) {
                            pagerState.scrollToPage(target)
                        }
                    }

                    val isGathered = gatherState !is TabGatherGestureState.Resting
                    val isVisuallyGathered by remember(isGathered) {
                        derivedStateOf { isGathered || gatherProgressState.value > 0.002f }
                    }

                    val activeAnchorId = (gatherState as? TabGatherGestureState.Gathered)?.anchorTabId
                        ?: gatherCoordinator.lastGatherAnchorId?.takeIf { isVisuallyGathered }
                        ?: displayTabs.getOrNull(pagerState.currentPage)?.id
                    val anchorPage = remember(displayTabs, activeAnchorId, pagerState.currentPage) {
                        displayTabs.indexOfFirst { it.id == activeAnchorId }
                            .takeIf { it >= 0 }
                            ?: pagerState.currentPage
                    }

                    val currentLoadingTabId by activeLoadingTabId.collectAsStateWithLifecycle()

                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = gatherState is TabGatherGestureState.Resting,
                        beyondViewportPageCount = 1,
                        contentPadding = PaddingValues(horizontal = metrics.horizontalContentPadding),
                        pageSpacing = metrics.pageSpacing,
                        modifier = Modifier.fillMaxSize(),
                        key = { displayTabs[it].id },
                    ) { page ->
                        val tab = displayTabs[page]
                        val isAnchorCard = isVisuallyGathered && tab.id == activeAnchorId
                        val relativePage = page - anchorPage
                        val distance = abs(relativePage).coerceAtLeast(1)

                        val directionalEnterExitModifier = directionalTabCardEnterExitModifier(
                            navVisibilityScope = navVisibilityScope,
                            isSelectedTransitionCard = tab.id == activeTransitionTabId,
                            fromLeft = page < selectedIndex,
                        )

                        val cardZIndex = when {
                            isAnchorCard -> 10f
                            isVisuallyGathered -> (5f - distance).coerceAtLeast(0f)
                            else -> 0f
                        }
                        val headerAlphaProvider = remember(gatherCoordinator, gatherProgressState) {
                            {
                                val isGatheredNow = gatherCoordinator.gatherState !is TabGatherGestureState.Resting ||
                                    gatherProgressState.value > 0.002f
                                if (isGatheredNow) 1f - gatherProgressState.value else 1f
                            }
                        }
                        val isPagerScrollingProvider = remember(pagerState) {
                            { pagerState.isScrollInProgress }
                        }
                        val onCardClick = remember(tab.id, chromeHaptics, gatherCoordinator) {
                            {
                                if (gatherCoordinator.gatherState is TabGatherGestureState.Resting) {
                                    chromeHaptics.performTabExpandClick()
                                    frozenTabsDuringExit = latestDisplayTabs
                                    frozenSelectedTabIdDuringExit = tab.id
                                    onTabClick(tab.id)
                                }
                            }
                        }
                        val onCardClose = remember(tab.id, page, displayTabs.size, slotStridePx) {
                            {
                                val totalBefore = displayTabs.size
                                if (totalBefore > 1) {
                                    val closedWasLast = page == totalBefore - 1
                                    val startOffsetX = if (closedWasLast) -slotStridePx else slotStridePx
                                    reflowFromLeft = closedWasLast
                                    reflowStartPage = page
                                    suppressSelectionSnap = true
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        closingReflowOffsetX.snapTo(startOffsetX)
                                        onCloseTab(tab.id)
                                        closingReflowOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(
                                                durationMillis = 135,
                                                easing = BrowserStandardEasing,
                                            ),
                                        )
                                    }
                                    Unit
                                } else {
                                    suppressEmptyForClosingTransition = true
                                    onCloseTab(tab.id)
                                }
                            }
                        }
                        val onCardGatherStart = remember(tab.id, gatherCoordinator) {
                            { gatherCoordinator.startGather(tab.id) }
                        }
                        val onCardGatherDrag = remember(tab.id, gatherCoordinator) {
                            { dragY: Float -> gatherCoordinator.dragGather(tab.id, dragY) }
                        }
                        val onCardGatherRelease = remember(tab.id, availableHeightPx, gatherCoordinator) {
                            { shouldClearAll: Boolean ->
                                gatherCoordinator.releaseGather(
                                    tabId = tab.id,
                                    shouldClearAll = shouldClearAll,
                                    availableHeightPx = availableHeightPx,
                                    onClearAllTabs = {
                                        suppressEmptyForClosingTransition = true
                                        onClearAllTabs()
                                    },
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = statusBarTopPadding)
                                .zIndex(cardZIndex)
                                .then(directionalEnterExitModifier)
                                .graphicsLayer {
                                    val gp = gatherProgressState.value
                                    val dragY = if (gatherCoordinator.gatherState is TabGatherGestureState.Gathered) {
                                        gatherCoordinator.gatherDragY
                                    } else {
                                        gatherCoordinator.gatherReleaseAnimY.value
                                    }
                                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                        .absoluteValue
                                        .coerceIn(0f, 1f)
                                    val restingScale = 1f - 0.05f * pageOffset
                                    val restingAlpha = 1f - 0.18f * pageOffset
                                    val reflowShift = if (reflowFromLeft || page >= reflowStartPage) {
                                        closingReflowOffsetX.value
                                    } else {
                                        0f
                                    }
                                    if (isAnchorCard) {
                                        val s = lerp(restingScale, TAB_GATHER_ANCHOR_SCALE, gp)
                                        scaleX = s
                                        scaleY = s
                                        translationX = reflowShift
                                        translationY = dragY
                                        alpha = 1f
                                    } else {
                                        val s = lerp(
                                            restingScale,
                                            (0.93f - 0.03f * distance).coerceAtLeast(0.74f),
                                            gp,
                                        )
                                        scaleX = s
                                        scaleY = s
                                        translationX = reflowShift -
                                            relativePage * slotStridePx * gp
                                        translationY = dragY * (1f - 0.04f * distance).coerceAtLeast(0.85f)
                                        alpha = lerp(
                                            restingAlpha,
                                            (0.85f - 0.18f * distance).coerceAtLeast(0f),
                                            gp,
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            TabPreviewCard(
                                tab = tab,
                                isSelected = tab.id == activeTransitionTabId,
                                metrics = metrics,
                                isLoading = tab.id == currentLoadingTabId,
                                headerAlpha = headerAlphaProvider,
                                isPagerScrolling = isPagerScrollingProvider,
                                onClick = onCardClick,
                                onClose = onCardClose,
                                onGatherStart = onCardGatherStart,
                                onGatherDrag = onCardGatherDrag,
                                onGatherRelease = onCardGatherRelease,
                                fluidController = fluidController,
                                tabsFluidCoupling = tabsFluidCoupling,
                                modifier = if (tab.id == activeAnchorId) {
                                    Modifier.onSizeChanged { anchorCardHeightPx = it.height }
                                } else {
                                    Modifier
                                },
                            )
                        }
                    }

                    TabsGatherClearAllHintOverlay(
                        visible = gatherState is TabGatherGestureState.Gathered,
                        statusBarTopPx = statusBarTopPx,
                        anchorCardHeightPxProvider = { anchorCardHeightPx },
                        fallbackCardHeightPx = fallbackCardHeightPx,
                    )
                }

                // Reserve space matching the persistent shared bottom chrome (+ and revealed Settings).
                Spacer(modifier = Modifier.height(SwitcherBottomChromeClearance))
            }
        }

        if (gatherState is TabGatherGestureState.Resting && !suppressEmptyForClosingTransition) {
            Surface(
                onClick = onOpenArchivedTabs,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(LoreIcons.ArchiveFilled),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.feature_tabs_impl_archived_tabs),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
