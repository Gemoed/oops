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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.ui.BROWSER_SPATIAL_TRANSITION_DURATION_MS
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.DevicePreviews
import com.common.lore.core.ui.LocalBrowserNavAnimatedVisibilityScope
import com.common.lore.core.ui.calculateOverviewTabCardMetrics
import com.common.lore.feature.tabs.impl.components.TabPreviewCard
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.absoluteValue

private val SwitcherBottomChromeClearance = 64.dp

/**
 * State machine governing the press-and-hold gather + swipe-up-to-clear-all gesture.
 */
internal sealed interface TabGatherGestureState {
    data object Resting : TabGatherGestureState
    data class Gathered(
        val anchorTabId: String,
        val dragOffsetY: Float = 0f,
    ) : TabGatherGestureState

    data object ClearingAll : TabGatherGestureState
}

@Composable
internal fun TabsRoute(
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
        onDismiss = onDismiss,
        onTabClick = viewModel::onTabClick,
        onCloseTab = viewModel::onCloseTab,
        onClearAllTabs = viewModel::onClearAllTabs,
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
    initialGatherState: TabGatherGestureState = TabGatherGestureState.Resting,
) {
    val readyState = uiState as TabsUiState.Ready
    val cs = MaterialTheme.colorScheme
    val backgroundInteraction = remember { MutableInteractionSource() }
    var gatherState by remember { mutableStateOf(initialGatherState) }
    var frozenTabsDuringExit by remember { mutableStateOf<List<TabSummary>?>(null) }
    var frozenSelectedTabIdDuringExit by remember { mutableStateOf<String?>(null) }
    var suppressEmptyPlaceholderOnClose by remember { mutableStateOf(false) }
    val displayTabs = frozenTabsDuringExit ?: readyState.tabs
    val activeTransitionTabId = frozenSelectedTabIdDuringExit ?: readyState.selectedTabId

    DisposableEffect(Unit) {
        onDispose {
            gatherState = TabGatherGestureState.Resting
            frozenTabsDuringExit = null
            frozenSelectedTabIdDuringExit = null
            suppressEmptyPlaceholderOnClose = false
        }
    }

    LaunchedEffect(displayTabs.isNotEmpty()) {
        if (displayTabs.isNotEmpty()) {
            suppressEmptyPlaceholderOnClose = true
        }
    }

    LaunchedEffect(readyState.tabs.isEmpty()) {
        if (readyState.tabs.isEmpty()) {
            gatherState = TabGatherGestureState.Resting
        }
    }

    val isPrivateActive = remember(displayTabs, activeTransitionTabId) {
        displayTabs.firstOrNull { it.id == activeTransitionTabId }?.isPrivate == true
    }

    val gradientColors = if (isPrivateActive) {
        listOf(
            cs.tertiaryContainer.copy(alpha = 0.85f),
            cs.surface,
            cs.tertiaryContainer.copy(alpha = 0.45f),
        )
    } else {
        listOf(
            cs.primaryContainer.copy(alpha = 0.48f),
            cs.surface,
            cs.secondaryContainer.copy(alpha = 0.42f),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cs.surface)
            .background(Brush.verticalGradient(gradientColors))
            .clickable(
                interactionSource = backgroundInteraction,
                indication = null,
                enabled = gatherState is TabGatherGestureState.Resting,
                onClick = onDismiss,
            ),
    ) {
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

                if (displayTabs.isEmpty()) {
                    if (!suppressEmptyPlaceholderOnClose) {
                        Box(modifier = Modifier.padding(top = statusBarTopPadding)) {
                            EmptyTabsPlaceholder()
                        }
                    }
                } else {
                    val selectedIndex = remember(displayTabs, activeTransitionTabId) {
                        displayTabs.indexOfFirst { it.id == activeTransitionTabId }
                            .takeIf { it >= 0 }
                            ?: displayTabs.lastIndex
                    }
                    val pagerState = rememberPagerState(initialPage = selectedIndex) { displayTabs.size }
                    val scope = rememberCoroutineScope()
                    val gatherReleaseAnimY = remember { Animatable(0f) }
                    val closingReflowOffsetX = remember { Animatable(0f) }
                    var reflowStartPage by remember { mutableIntStateOf(0) }
                    var reflowFromLeft by remember { mutableStateOf(true) }
                    var suppressSelectionSnap by remember { mutableStateOf(false) }
                    val navVisibilityScope = LocalBrowserNavAnimatedVisibilityScope.current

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
                    var lastGatherAnchorId by remember { mutableStateOf<String?>(null) }
                    val gatherProgress by animateFloatAsState(
                        targetValue = if (isGathered) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.88f,
                            stiffness = 520f,
                        ),
                        label = "tabGatherProgress",
                    )
                    val isVisuallyGathered = isGathered || gatherProgress > 0.002f
                    LaunchedEffect(isGathered, gatherProgress) {
                        if (!isGathered && gatherProgress <= 0.002f) {
                            lastGatherAnchorId = null
                        }
                    }

                    val activeAnchorId = (gatherState as? TabGatherGestureState.Gathered)?.anchorTabId
                        ?: lastGatherAnchorId?.takeIf { isVisuallyGathered }
                        ?: displayTabs.getOrNull(pagerState.currentPage)?.id
                    val anchorPage = remember(displayTabs, activeAnchorId, pagerState.currentPage) {
                        displayTabs.indexOfFirst { it.id == activeAnchorId }
                            .takeIf { it >= 0 }
                            ?: pagerState.currentPage
                    }
                    val currentDragY = when (val state = gatherState) {
                        is TabGatherGestureState.Gathered -> state.dragOffsetY
                        TabGatherGestureState.ClearingAll -> gatherReleaseAnimY.value
                        TabGatherGestureState.Resting -> gatherReleaseAnimY.value
                    }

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

                        val directionalEnterExitModifier = if (
                            navVisibilityScope != null &&
                            tab.id != activeTransitionTabId
                        ) {
                            val fromLeft = page < selectedIndex
                            with(navVisibilityScope) {
                                Modifier.animateEnterExit(
                                    enter = slideInHorizontally(
                                        animationSpec = tween(
                                            durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                                            easing = BrowserStandardEasing,
                                        ),
                                    ) { fullWidth -> if (fromLeft) -fullWidth / 3 else fullWidth / 3 } + fadeIn(
                                        animationSpec = tween(
                                            durationMillis = 120,
                                            easing = BrowserStandardEasing,
                                        ),
                                    ),
                                    exit = slideOutHorizontally(
                                        animationSpec = tween(
                                            durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                                            easing = BrowserStandardEasing,
                                        ),
                                    ) { fullWidth -> if (fromLeft) -fullWidth / 3 else fullWidth / 3 } + fadeOut(
                                        animationSpec = tween(
                                            durationMillis = 100,
                                            easing = BrowserStandardEasing,
                                        ),
                                    ),
                                )
                            }
                        } else {
                            Modifier
                        }

                        val cardZIndex = when {
                            isAnchorCard -> 10f
                            isVisuallyGathered -> (5f - distance).coerceAtLeast(0f)
                            else -> 0f
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = statusBarTopPadding)
                                .zIndex(cardZIndex)
                                .then(directionalEnterExitModifier)
                                .graphicsLayer {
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
                                        val s = lerp(restingScale, 1.07f, gatherProgress)
                                        scaleX = s
                                        scaleY = s
                                        translationX = reflowShift
                                        translationY = currentDragY
                                        alpha = 1f
                                    } else {
                                        val s = lerp(
                                            restingScale,
                                            (0.93f - 0.03f * distance).coerceAtLeast(0.74f),
                                            gatherProgress,
                                        )
                                        scaleX = s
                                        scaleY = s
                                        translationX = reflowShift -
                                            relativePage * slotStridePx * gatherProgress
                                        translationY = currentDragY * (1f - 0.04f * distance).coerceAtLeast(0.85f)
                                        alpha = lerp(
                                            restingAlpha,
                                            (0.85f - 0.18f * distance).coerceAtLeast(0f),
                                            gatherProgress,
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            TabPreviewCard(
                                tab = tab,
                                isSelected = tab.id == activeTransitionTabId,
                                metrics = metrics,
                                headerAlpha = { if (isVisuallyGathered) 1f - gatherProgress else 1f },
                                isPagerScrolling = { pagerState.isScrollInProgress },
                                onClick = {
                                    if (gatherState is TabGatherGestureState.Resting) {
                                        frozenTabsDuringExit = displayTabs
                                        frozenSelectedTabIdDuringExit = tab.id
                                        onTabClick(tab.id)
                                    }
                                },
                                onClose = {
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
                                    } else {
                                        onCloseTab(tab.id)
                                    }
                                },
                                onGatherStart = {
                                    scope.launch { gatherReleaseAnimY.snapTo(0f) }
                                    lastGatherAnchorId = tab.id
                                    gatherState = TabGatherGestureState.Gathered(
                                        anchorTabId = tab.id,
                                        dragOffsetY = 0f,
                                    )
                                },
                                onGatherDrag = { dragY ->
                                    val current = gatherState
                                    if (current is TabGatherGestureState.Gathered && current.anchorTabId == tab.id) {
                                        gatherState = current.copy(dragOffsetY = dragY)
                                    }
                                },
                                onGatherRelease = { shouldClearAll ->
                                    val current = gatherState
                                    if (current is TabGatherGestureState.Gathered && current.anchorTabId == tab.id) {
                                        scope.launch {
                                            gatherReleaseAnimY.snapTo(current.dragOffsetY)
                                            if (shouldClearAll) {
                                                gatherState = TabGatherGestureState.ClearingAll
                                                gatherReleaseAnimY.animateTo(
                                                    targetValue = -availableHeightPx * 1.1f,
                                                    animationSpec = tween(
                                                        durationMillis = 140,
                                                        easing = BrowserStandardEasing,
                                                    ),
                                                )
                                                onClearAllTabs()
                                            } else {
                                                gatherState = TabGatherGestureState.Resting
                                                gatherReleaseAnimY.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.64f,
                                                        stiffness = 580f,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = gatherState is TabGatherGestureState.Gathered,
                        enter = fadeIn(tween(150, easing = BrowserStandardEasing)) +
                            slideInVertically(tween(180, easing = BrowserStandardEasing)) { it / 2 },
                        exit = fadeOut(tween(110)) +
                            slideOutVertically(tween(110)) { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.feature_tabs_impl_swipe_up_clear_all),
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Reserve space matching the persistent shared bottom chrome (+ and revealed Settings).
            Spacer(modifier = Modifier.height(SwitcherBottomChromeClearance))
        }
    }
}

@Composable
private fun EmptyTabsPlaceholder() {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .clip(RoundedCornerShape(34.dp))
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(LoreIcons.Add),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = cs.onPrimaryContainer,
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.feature_tabs_impl_empty_active),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.feature_tabs_impl_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

internal class TabsUiStatePreviewParameterProvider : PreviewParameterProvider<TabsUiState> {
    private val now = 1_700_000_000_000L

    override val values: Sequence<TabsUiState> = sequenceOf(
        TabsUiState.Ready(
            tabs = listOf(
                TabSummary(
                    id = "2",
                    url = "https://developer.android.com/compose",
                    title = "Jetpack Compose",
                    createdAtEpochMs = now - 60_000L,
                    lastAccessedAtEpochMs = now - 60_000L,
                ),
                TabSummary(
                    id = "3",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo — Private Search",
                    createdAtEpochMs = now - 30_000L,
                    lastAccessedAtEpochMs = now - 30_000L,
                    isPrivate = true,
                ),
                TabSummary(
                    id = "1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin Programming Language",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
            ),
            selectedTabId = "1",
        ),
        TabsUiState.Ready(
            tabs = listOf(
                TabSummary(
                    id = "1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin Programming Language",
                    createdAtEpochMs = now - 60_000L,
                    lastAccessedAtEpochMs = now - 60_000L,
                ),
                TabSummary(
                    id = "p1",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo — Private Search",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                    isPrivate = true,
                ),
            ),
            selectedTabId = "p1",
        ),
        TabsUiState.Ready(
            tabs = emptyList(),
            selectedTabId = null,
        ),
    )
}

@ThemePreviews
@Composable
private fun TabsSheetScreenPreview(
    @PreviewParameter(TabsUiStatePreviewParameterProvider::class)
    uiState: TabsUiState,
) {
    LoreTheme {
        TabsSheetScreen(
            uiState = uiState,
            onDismiss = {},
            onTabClick = {},
            onCloseTab = {},
            onClearAllTabs = {},
        )
    }
}

@ThemePreviews
@Composable
private fun TabsSheetScreenGatheredPreview() {
    val sampleState = TabsUiStatePreviewParameterProvider().values.first() as TabsUiState.Ready
    LoreTheme {
        TabsSheetScreen(
            uiState = sampleState,
            onDismiss = {},
            onTabClick = {},
            onCloseTab = {},
            onClearAllTabs = {},
            initialGatherState = TabGatherGestureState.Gathered(
                anchorTabId = sampleState.selectedTabId.orEmpty(),
            ),
        )
    }
}

@DevicePreviews
@Composable
private fun TabsSheetScreenDevicePreview() {
    LoreTheme {
        TabsSheetScreen(
            uiState = TabsUiStatePreviewParameterProvider().values.first(),
            onDismiss = {},
            onTabClick = {},
            onCloseTab = {},
            onClearAllTabs = {},
        )
    }
}
