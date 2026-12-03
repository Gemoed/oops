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
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.lore.feature.onboarding.impl.components.OnboardingBottomBar
import com.common.lore.feature.onboarding.impl.components.steps.BangsShowcaseStepContent
import com.common.lore.feature.onboarding.impl.components.steps.BlockAdsStepContent
import com.common.lore.feature.onboarding.impl.components.steps.HighlightsStepContent
import com.common.lore.feature.onboarding.impl.components.steps.SetDefaultStepContent
import com.common.lore.feature.onboarding.impl.components.steps.WelcomeStepContent
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Single unified 5-screen onboarding host coordinating the frosted/grainy gradient backdrop,
 * directional [HorizontalPager], [BackHandler] backward stepping, and shared [OnboardingBottomBar].
 */
@Composable
internal fun OnboardingScreen(
    uiState: OnboardingUiState,
    onStepSelected: (OnboardingStep) -> Unit,
    onAdvanceStep: () -> Unit,
    onNavigateBackStep: () -> Boolean,
    onSelectDemoBang: (DemoBangSample?) -> Unit,
    onToggleBlockAds: (Boolean) -> Unit,
    onSetDefaultClicked: () -> Unit,
    onSkipOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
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

    Box(modifier = modifier.fillMaxSize()) {
        OnboardingBackdrop(pageOffsetProvider = pageOffsetProvider)

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(forwardGateConnection),
        ) { pageIndex ->
            when (OnboardingStep.fromIndex(pageIndex)) {
                OnboardingStep.WELCOME -> WelcomeStepContent()

                OnboardingStep.HIGHLIGHTS -> HighlightsStepContent()

                OnboardingStep.BANGS_SHOWCASE -> BangsShowcaseStepContent(
                    selectedSample = uiState.selectedDemoBang,
                    onSelectSample = onSelectDemoBang,
                )

                OnboardingStep.BLOCK_ADS -> BlockAdsStepContent(
                    isActiveStep = uiState.currentStep == OnboardingStep.BLOCK_ADS,
                    blockAdsEnabled = uiState.blockAdsEnabled,
                    onToggleBlockAds = onToggleBlockAds,
                )

                OnboardingStep.SET_DEFAULT -> SetDefaultStepContent()
            }
        }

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

private class OnboardingPreviewParameterProvider : PreviewParameterProvider<OnboardingUiState> {
    override val values: Sequence<OnboardingUiState> = sequenceOf(
        OnboardingUiState(currentStep = OnboardingStep.WELCOME),
        OnboardingUiState(currentStep = OnboardingStep.HIGHLIGHTS),
        OnboardingUiState(currentStep = OnboardingStep.BANGS_SHOWCASE),
        OnboardingUiState(
            currentStep = OnboardingStep.BANGS_SHOWCASE,
            selectedDemoBang = OnboardingDemoCatalog.samples.first(),
        ),
        OnboardingUiState(currentStep = OnboardingStep.BLOCK_ADS, blockAdsEnabled = true),
        OnboardingUiState(currentStep = OnboardingStep.SET_DEFAULT),
    )
}

@ThemePreviews
@Composable
private fun OnboardingScreenPreview(
    @PreviewParameter(OnboardingPreviewParameterProvider::class)
    state: OnboardingUiState,
) {
    LoreTheme {
        OnboardingScreen(
            uiState = state,
            onStepSelected = {},
            onAdvanceStep = {},
            onNavigateBackStep = { false },
            onSelectDemoBang = {},
            onToggleBlockAds = {},
            onSetDefaultClicked = {},
            onSkipOnboarding = {},
        )
    }
}
