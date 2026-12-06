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
package com.common.lore.feature.onboarding.impl

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalInspectionMode
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.lore.feature.onboarding.impl.components.OnboardingBottomBar
import com.common.lore.feature.onboarding.impl.components.steps.BangsShowcaseStepContent
import com.common.lore.feature.onboarding.impl.components.steps.BlockAdsStepContent
import com.common.lore.feature.onboarding.impl.components.steps.HighlightsStepContent
import com.common.lore.feature.onboarding.impl.components.steps.SetDefaultStepContent
import com.common.lore.feature.onboarding.impl.components.steps.WelcomeStepContent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Single unified 5-screen onboarding host coordinating the frosted/grainy gradient backdrop,
 * directional [HorizontalPager], [BackHandler] backward stepping, and shared [OnboardingBottomBar].
 */
@Composable
internal fun OnboardingScreen(
    uiState: OnboardingUiState,
    demoBrowserSurfaceHost: BrowserSurfaceHost,
    demoBrowserNavigationState: StateFlow<ActiveTabNavigationState>,
    demoBrowserProgressState: StateFlow<ActiveTabProgressState>,
    onStepSelected: (OnboardingStep) -> Unit,
    onAdvanceStep: () -> Unit,
    onNavigateBackStep: () -> Boolean,
    onSelectDemoBang: (DemoBangSample?) -> Unit,
    onReloadDemoPage: () -> Unit,
    onToggleBlockAds: (Boolean) -> Unit,
    onSetDefaultClicked: () -> Unit,
    onSkipOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isInspectionMode = LocalInspectionMode.current
    val animationsEnabled = rememberAreAnimationsEnabled()
    val pagerState = rememberPagerState(
        initialPage = uiState.currentStep.index,
        pageCount = { OnboardingStep.entries.size },
    )

    val forwardGateConnection = remember(uiState.currentStep, uiState.selectedDemoBang) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val blockForwardOnBangs = uiState.currentStep == OnboardingStep.BANGS_SHOWCASE &&
                    uiState.selectedDemoBang == null
                return if (blockForwardOnBangs && available.x < 0f) {
                    Offset(x = available.x, y = 0f)
                } else {
                    Offset.Zero
                }
            }
        }
    }

    LaunchedEffect(uiState.currentStep) {
        val targetPage = uiState.currentStep.index
        if (pagerState.currentPage != targetPage) {
            if (animationsEnabled) {
                pagerState.animateScrollToPage(targetPage)
            } else {
                pagerState.scrollToPage(targetPage)
            }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                onStepSelected(OnboardingStep.fromIndex(settled))
            }
    }

    BackHandler(enabled = uiState.currentStep.index > 0) {
        onNavigateBackStep()
    }

    val pageOffsetProvider: () -> Float = {
        pagerState.currentPage + pagerState.currentPageOffsetFraction
    }
    val showBottomBar by remember(pagerState) {
        derivedStateOf {
            pagerState.currentPage > 0 || pagerState.currentPageOffsetFraction > 0.001f
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        OnboardingBackdrop(pageOffsetProvider = pageOffsetProvider)

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = if (isInspectionMode) 0 else 1,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(forwardGateConnection),
        ) { pageIndex ->
            when (OnboardingStep.fromIndex(pageIndex)) {
                OnboardingStep.WELCOME -> WelcomeStepContent(
                    onPrimaryAction = onAdvanceStep,
                )

                OnboardingStep.HIGHLIGHTS -> HighlightsStepContent()

                OnboardingStep.BANGS_SHOWCASE -> BangsShowcaseStepContent(
                    selectedSample = uiState.selectedDemoBang,
                    surfaceHost = demoBrowserSurfaceHost,
                    navigationStateFlow = demoBrowserNavigationState,
                    progressStateFlow = demoBrowserProgressState,
                    onSelectSample = onSelectDemoBang,
                    onReloadPage = onReloadDemoPage,
                )

                OnboardingStep.BLOCK_ADS -> BlockAdsStepContent(
                    isActiveStep = uiState.currentStep == OnboardingStep.BLOCK_ADS,
                    blockAdsEnabled = uiState.blockAdsEnabled,
                    onToggleBlockAds = onToggleBlockAds,
                )

                OnboardingStep.SET_DEFAULT -> SetDefaultStepContent()
            }
        }

        if (showBottomBar) {
            OnboardingBottomBar(
                currentStep = uiState.currentStep,
                isPrimaryCtaEnabled = uiState.isPrimaryCtaEnabled,
                pageOffsetProvider = pageOffsetProvider,
                onPrimaryAction = {
                    if (uiState.currentStep == OnboardingStep.SET_DEFAULT) {
                        onSetDefaultClicked()
                    } else {
                        onAdvanceStep()
                    }
                },
                onSkip = onSkipOnboarding,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun OnboardingScreenPreviewContent(state: OnboardingUiState) {
    LoreTheme {
        OnboardingScreen(
            uiState = state,
            demoBrowserSurfaceHost = object : BrowserSurfaceHost {
                override fun attachView(view: android.view.View, selectedTabId: String?) = Unit
            },
            demoBrowserNavigationState = MutableStateFlow(ActiveTabNavigationState()),
            demoBrowserProgressState = MutableStateFlow(ActiveTabProgressState()),
            onStepSelected = {},
            onAdvanceStep = {},
            onNavigateBackStep = { false },
            onSelectDemoBang = {},
            onReloadDemoPage = {},
            onToggleBlockAds = {},
            onSetDefaultClicked = {},
            onSkipOnboarding = {},
        )
    }
}

@ThemePreviews
@Composable
private fun OnboardingStep1WelcomePreview() {
    OnboardingScreenPreviewContent(
        state = OnboardingUiState(currentStep = OnboardingStep.WELCOME),
    )
}

@ThemePreviews
@Composable
private fun OnboardingStep2HighlightsPreview() {
    OnboardingScreenPreviewContent(
        state = OnboardingUiState(currentStep = OnboardingStep.HIGHLIGHTS),
    )
}

@ThemePreviews
@Composable
private fun OnboardingStep3BangsPreview() {
    OnboardingScreenPreviewContent(
        state = OnboardingUiState(currentStep = OnboardingStep.BANGS_SHOWCASE),
    )
}

@ThemePreviews
@Composable
private fun OnboardingStep3BangsResultPreview() {
    OnboardingScreenPreviewContent(
        state = OnboardingUiState(
            currentStep = OnboardingStep.BANGS_SHOWCASE,
            selectedDemoBang = OnboardingDemoCatalog.samples.first(),
        ),
    )
}

@ThemePreviews
@Composable
private fun OnboardingStep4BlockAdsPreview() {
    OnboardingScreenPreviewContent(
        state = OnboardingUiState(
            currentStep = OnboardingStep.BLOCK_ADS,
            blockAdsEnabled = true,
        ),
    )
}

@ThemePreviews
@Composable
private fun OnboardingStep5SetDefaultPreview() {
    OnboardingScreenPreviewContent(
        state = OnboardingUiState(currentStep = OnboardingStep.SET_DEFAULT),
    )
}
