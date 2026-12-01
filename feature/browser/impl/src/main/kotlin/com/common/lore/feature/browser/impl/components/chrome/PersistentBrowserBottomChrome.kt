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
package com.common.lore.feature.browser.impl.components.chrome

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.common.lore.core.common.url.LoreUrlUtils
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalBrowserSharedTransitionScope
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.feature.browser.impl.components.BrowserBottomBarHeight
import com.common.lore.feature.browser.impl.components.BrowserChromeVisibilityState
import com.common.lore.feature.browser.impl.components.REVEAL_FADE_DURATION_MS
import kotlin.math.roundToInt

private val BottomChromeMorphSpring = spring<Float>(
    dampingRatio = 0.96f,
    stiffness = 750f,
)

/**
 * Persistent floating bottom chrome layer shared across active browsing (`BROWSER`),
 * Tab Preview Sheet (`TWO_BUTTON_OVERVIEW`), and No Open Tabs (`TWO_BUTTON_OVERVIEW`).
 *
 * Drives a single interruptible [Animatable] spring (`0f` = 3-control floating browser bar,
 * `1f` = 2-control Settings + `+` overview bar) inside [FloatingBrowserBottomBar], ensuring
 * symmetric forward/reverse transitions, zero Phase-1 composition reads, and scroll-offset reset.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun PersistentBrowserBottomChrome(
    state: BrowserChromeVisibilityState,
    onEditCurrentUrl: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenNewTabSearch: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)? = null,
    scrollBehavior: BottomAppBarScrollBehavior? = null,
    modifier: Modifier = Modifier,
) {
    val isTwoButtonMode = state.isTwoButtonMode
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

    LaunchedEffect(isTwoButtonMode, scrollBehavior) {
        if (isTwoButtonMode) {
            scrollBehavior?.state?.heightOffset = 0f
        }
    }

    val sharedTransitionScope = LocalBrowserSharedTransitionScope.current
    val overlayModifier = if (sharedTransitionScope != null) {
        with(sharedTransitionScope) {
            Modifier.renderInSharedTransitionScopeOverlay(
                renderInOverlay = { isTransitionActive && state.isVisible },
                zIndexInOverlay = 1f,
            )
        }
    } else {
        Modifier
    }

    AnimatedVisibility(
        visible = state.isVisible,
        enter = slideInVertically(
            animationSpec = tween(durationMillis = 150, easing = BrowserStandardEasing),
        ) { it } + fadeIn(animationSpec = tween(durationMillis = 110, easing = BrowserStandardEasing)),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 130, easing = BrowserExitEasing),
        ) { it } + fadeOut(animationSpec = tween(durationMillis = 90)),
        modifier = modifier
            .fillMaxWidth()
            .then(overlayModifier),
    ) {
        val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val barContainerHeight = BrowserBottomBarHeight + navBottomPadding
        val barContainerHeightPx = with(LocalDensity.current) { barContainerHeight.toPx() }
        val activeScrollBehavior = if (isTwoButtonMode) null else scrollBehavior
        val morphProgress = remember {
            Animatable(if (isTwoButtonMode) 1f else 0f)
        }

        SideEffect {
            activeScrollBehavior?.state?.heightOffsetLimit = -barContainerHeightPx
        }

        LaunchedEffect(isTwoButtonMode, animationsEnabled) {
            val target = if (isTwoButtonMode) 1f else 0f
            if (!animationsEnabled) {
                morphProgress.snapTo(target)
            } else if (morphProgress.value != target || morphProgress.isRunning) {
                morphProgress.animateTo(
                    targetValue = target,
                    animationSpec = BottomChromeMorphSpring,
                )
            }
        }

        val displayHost = remember(state.currentUrl, state.hasOpenTabs) {
            if (!state.hasOpenTabs || state.currentUrl.isBlank()) {
                ""
            } else {
                LoreUrlUtils.extractDisplayHost(state.currentUrl)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barContainerHeight)
                .clipToBounds()
                .graphicsLayer {
                    alpha = if (state.isCommitRevealPending) 0f else commitRevealAlpha.value
                    translationY = -(activeScrollBehavior?.state?.heightOffset ?: 0f)
                        .roundToInt()
                        .toFloat()
                }
                .then(
                    if (state.isCommitRevealPending) {
                        Modifier.clearAndSetSemantics {}
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            FloatingBrowserBottomBar(
                displayHost = displayHost,
                tabPreviews = state.tabPreviews,
                activeTabCount = state.activeTabCount,
                isPrivate = state.isPrivate,
                isTwoButtonMode = isTwoButtonMode,
                morphProgressProvider = { morphProgress.value },
                onEditCurrentUrl = {
                    if (!state.isCommitRevealPending) {
                        onEditCurrentUrl()
                    }
                },
                onOpenPageOptions = {
                    if (!state.isCommitRevealPending) {
                        onOpenPageOptions()
                    }
                },
                onOpenTabs = {
                    if (!state.isCommitRevealPending) {
                        onOpenTabs()
                    }
                },
                onOpenNewTabSearch = {
                    if (!state.isCommitRevealPending) {
                        onOpenNewTabSearch()
                    }
                },
                onOpenSettings = {
                    if (!state.isCommitRevealPending) {
                        onOpenSettings()
                    }
                },
                onSwipeToAdjacentTab = if (isTwoButtonMode || state.isCommitRevealPending) {
                    null
                } else {
                    onSwipeToAdjacentTab
                },
                modifier = Modifier.padding(bottom = navBottomPadding),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun PersistentBrowserBottomChromeBrowserPreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxWidth()) {
            PersistentBrowserBottomChrome(
                state = BrowserChromeVisibilityState(
                    isVisible = true,
                    hasOpenTabs = true,
                    isTabSwitcherOpen = false,
                    isPrivate = false,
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
                            url = "https://kotlinlang.org",
                            title = "Kotlin",
                            createdAtEpochMs = 1_700_000_001_000L,
                            lastAccessedAtEpochMs = 1_700_000_001_000L,
                        ),
                    ),
                    currentUrl = "https://kotlinlang.org/docs/home.html",
                ),
                onEditCurrentUrl = {},
                onOpenTabs = {},
                onOpenNewTabSearch = {},
                onOpenPageOptions = {},
                onOpenSettings = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun PersistentBrowserBottomChromeTabPreviewSheetPreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxWidth()) {
            PersistentBrowserBottomChrome(
                state = BrowserChromeVisibilityState(
                    isVisible = true,
                    hasOpenTabs = true,
                    isTabSwitcherOpen = true,
                    isPrivate = false,
                    activeTabCount = 2,
                    currentUrl = "https://kotlinlang.org/docs/home.html",
                ),
                onEditCurrentUrl = {},
                onOpenTabs = {},
                onOpenNewTabSearch = {},
                onOpenPageOptions = {},
                onOpenSettings = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun PersistentBrowserBottomChromeNoOpenTabsPreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            LoreAtmosphericBackdrop(modifier = Modifier.fillMaxSize())
            PersistentBrowserBottomChrome(
                state = BrowserChromeVisibilityState(
                    isVisible = true,
                    hasOpenTabs = false,
                    isTabSwitcherOpen = false,
                ),
                onEditCurrentUrl = {},
                onOpenTabs = {},
                onOpenNewTabSearch = {},
                onOpenPageOptions = {},
                onOpenSettings = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
