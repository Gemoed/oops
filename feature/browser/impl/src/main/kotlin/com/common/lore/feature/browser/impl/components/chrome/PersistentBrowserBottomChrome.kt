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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalBrowserSharedTransitionScope
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.BrowserBottomBarHeight
import com.common.lore.feature.browser.impl.components.BrowserChromeVisibilityState
import com.common.lore.feature.browser.impl.components.REVEAL_FADE_DURATION_MS
import kotlin.math.roundToInt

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
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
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
        val activeScrollBehavior = if (isBarContainerHidden) null else scrollBehavior
        val barSlideFraction = remember {
            Animatable(if (isBarContainerHidden) 1f else 0f)
        }

        SideEffect {
            activeScrollBehavior?.state?.heightOffsetLimit = -barContainerHeightPx
        }

        LaunchedEffect(isBarContainerHidden, animationsEnabled) {
            val target = if (isBarContainerHidden) 1f else 0f
            if (!animationsEnabled) {
                barSlideFraction.snapTo(target)
            } else if (barSlideFraction.value != target) {
                if (!isBarContainerHidden) {
                    // Let route entry layout commit before starting the slide-in clock so the
                    // bottom bar slides up smoothly across visible frames when a tab expands.
                    withFrameNanos { }
                    barSlideFraction.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 200, easing = BrowserStandardEasing),
                    )
                } else {
                    barSlideFraction.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 155, easing = BrowserExitEasing),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barContainerHeight)
                .clipToBounds()
                .graphicsLayer {
                    alpha = if (state.isCommitRevealPending) 0f else commitRevealAlpha.value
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = navBottomPadding)
                    .height(BrowserBottomBarHeight)
                    .padding(horizontal = BrowserBottomBarHorizontalPadding)
                    .graphicsLayer {
                        alpha = barSlideFraction.value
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

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scrollTranslationY = -(activeScrollBehavior?.state?.heightOffset ?: 0f)
                        translationY = ((barSlideFraction.value * size.height) + scrollTranslationY)
                            .roundToInt()
                            .toFloat()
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = navBottomPadding)
                    .height(BrowserBottomBarHeight)
                    .graphicsLayer {
                        translationY = -(activeScrollBehavior?.state?.heightOffset ?: 0f)
                            .roundToInt()
                            .toFloat()
                    },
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
@ThemePreviews
@Composable
private fun PersistentBrowserBottomChromePreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            LoreAtmosphericBackdrop(modifier = Modifier.fillMaxSize())
            PersistentBrowserBottomChrome(
                state = BrowserChromeVisibilityState(
                    isVisible = true,
                    hasOpenTabs = false,
                    isTabSwitcherOpen = false,
                ),
                onOpenTabs = {},
                onOpenNewTabSearch = {},
                onOpenPageOptions = {},
                onOpenSettings = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
