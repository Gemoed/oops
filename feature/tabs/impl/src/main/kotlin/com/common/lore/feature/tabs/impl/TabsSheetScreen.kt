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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.platform.LocalWindowInfo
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
import com.common.lore.core.ui.BrowserSpatialEaseOut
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
    val displayTabs = frozenTabsDuringExit ?: readyState.tabs

    DisposableEffect(Unit) {
        onDispose {
            gatherState = TabGatherGestureState.Resting
            frozenTabsDuringExit = null
        }
    }

    LaunchedEffect(readyState.tabs.isEmpty()) {
        if (readyState.tabs.isEmpty()) {
            gatherState = TabGatherGestureState.Resting
        }
    }

    val isPrivateActive = remember(displayTabs, readyState.selectedTabId) {
        displayTabs.firstOrNull { it.id == readyState.selectedTabId }?.isPrivate == true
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
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val windowInfo = LocalWindowInfo.current
                val density = LocalDensity.current
                val containerSize = windowInfo.containerSize
                val viewportWidth = with(density) {
                    containerSize.width.takeIf { it > 0 }?.toDp() ?: maxWidth
                }
                val viewportHeight = with(density) {
                    containerSize.height.takeIf { it > 0 }?.toDp() ?: maxHeight
                }
                val metrics = remember(maxWidth, maxHeight, viewportWidth, viewportHeight) {
                    calculateOverviewTabCardMetrics(
                        availableWidth = maxWidth,
                        availableHeight = maxHeight,
                        viewportWidth = viewportWidth,
                        viewportHeight = viewportHeight,
                    )
                }
                val availableHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val slotStridePx = with(density) { (metrics.cardWidth + metrics.pageSpacing).toPx() }

                if (displayTabs.isEmpty()) {
                    EmptyTabsPlaceholder()
                } else {
                    val selectedIndex = remember(displayTabs, readyState.selectedTabId) {
                        displayTabs.indexOfFirst { it.id == readyState.selectedTabId }
                            .takeIf { it >= 0 }
                            ?: displayTabs.lastIndex
                    }
                    val pagerState = rememberPagerState(initialPage = selectedIndex) { displayTabs.size }
                    val scope = rememberCoroutineScope()
                    val gatherReleaseAnimY = remember { Animatable(0f) }
                    val navVisibilityScope = LocalBrowserNavAnimatedVisibilityScope.current

                    LaunchedEffect(displayTabs.size, readyState.selectedTabId) {
                        val target = displayTabs.indexOfFirst { it.id == readyState.selectedTabId }
                            .takeIf { it >= 0 }
                            ?: displayTabs.lastIndex
                        if (target in displayTabs.indices && frozenTabsDuringExit == null) {
                            pagerState.scrollToPage(target)
                        }
                    }

                    val isGathered = gatherState !is TabGatherGestureState.Resting
                    val gatherProgress by animateFloatAsState(
                        targetValue = if (isGathered) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.86f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "tabGatherProgress",
                    )

                    val activeAnchorId = (gatherState as? TabGatherGestureState.Gathered)?.anchorTabId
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
                        beyondViewportPageCount = 2,
                        contentPadding = PaddingValues(horizontal = metrics.horizontalContentPadding),
                        pageSpacing = metrics.pageSpacing,
                        modifier = Modifier.fillMaxSize(),
                        key = { displayTabs[it].id },
                    ) { page ->
                        val tab = displayTabs[page]
                        val isAnchorCard = isGathered && tab.id == activeAnchorId
                        val relativePage = page - anchorPage
                        val distance = abs(relativePage).coerceAtLeast(1)

                        val directionalEnterExitModifier = if (
                            navVisibilityScope != null &&
                            tab.id != readyState.selectedTabId
                        ) {
                            val fromLeft = page < selectedIndex
                            with(navVisibilityScope) {
                                Modifier.animateEnterExit(
                                    enter = slideInHorizontally(
                                        animationSpec = tween(
                                            durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                                            easing = BrowserSpatialEaseOut,
                                        ),
                                    ) { fullWidth -> if (fromLeft) -fullWidth / 2 else fullWidth / 2 } + fadeIn(
                                        animationSpec = tween(
                                            durationMillis = 240,
                                            easing = BrowserSpatialEaseOut,
                                        ),
                                    ),
                                    exit = slideOutHorizontally(
                                        animationSpec = tween(
                                            durationMillis = BROWSER_SPATIAL_TRANSITION_DURATION_MS,
                                            easing = BrowserSpatialEaseOut,
                                        ),
                                    ) { fullWidth -> if (fromLeft) -fullWidth / 2 else fullWidth / 2 } + fadeOut(
                                        animationSpec = tween(
                                            durationMillis = 180,
                                            easing = BrowserSpatialEaseOut,
                                        ),
                                    ),
                                )
                            }
                        } else {
                            Modifier
                        }

                        val cardZIndex = when {
                            isAnchorCard -> 10f
                            isGathered -> (5f - distance).coerceAtLeast(0f)
                            page == pagerState.settledPage -> 1f
                            else -> 0f
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(cardZIndex)
                                .then(directionalEnterExitModifier)
                                .graphicsLayer {
                                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                        .absoluteValue
                                        .coerceIn(0f, 1f)
                                    val restingScale = 1f - 0.06f * pageOffset
                                    val restingAlpha = 1f - 0.25f * pageOffset
                                    if (isAnchorCard) {
                                        val s = lerp(restingScale, 1.07f, gatherProgress)
                                        scaleX = s
                                        scaleY = s
                                        translationY = currentDragY
                                        alpha = 1f - ((-currentDragY) / (availableHeightPx * 0.9f)).coerceIn(0f, 0.7f)
                                    } else {
                                        val s = lerp(
                                            restingScale,
                                            (0.93f - 0.03f * distance).coerceAtLeast(0.74f),
                                            gatherProgress,
                                        )
                                        scaleX = s
                                        scaleY = s
                                        translationX = -relativePage * slotStridePx * 0.92f * gatherProgress
                                        translationY = currentDragY * (1f - 0.06f * distance).coerceAtLeast(0.5f)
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
                                isSelected = tab.id == readyState.selectedTabId,
                                metrics = metrics,
                                headerAlpha = if (isGathered) 1f - gatherProgress else 1f,
                                onClick = {
                                    if (gatherState is TabGatherGestureState.Resting) {
                                        frozenTabsDuringExit = displayTabs
                                        onTabClick(tab.id)
                                    }
                                },
                                onClose = { onCloseTab(tab.id) },
                                onGatherStart = {
                                    scope.launch { gatherReleaseAnimY.snapTo(0f) }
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
                                                    targetValue = -availableHeightPx * 1.25f,
                                                    animationSpec = tween(
                                                        durationMillis = 240,
                                                        easing = BrowserSpatialEaseOut,
                                                    ),
                                                )
                                                onClearAllTabs()
                                            } else {
                                                gatherState = TabGatherGestureState.Resting
                                                gatherReleaseAnimY.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.85f,
                                                        stiffness = Spring.StiffnessMediumLow,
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
                        enter = fadeIn(tween(180, easing = BrowserSpatialEaseOut)) +
                            slideInVertically(tween(220, easing = BrowserSpatialEaseOut)) { it / 2 },
                        exit = fadeOut(tween(140)) +
                            slideOutVertically(tween(140)) { it / 2 },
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
