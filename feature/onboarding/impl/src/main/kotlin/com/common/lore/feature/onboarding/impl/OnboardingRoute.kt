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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Public single-host route for the 5-screen onboarding flow, wired to [OnboardingViewModel] and
 * the system default-browser role launcher.
 */
@Composable
fun OnboardingRoute(
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.onDefaultBrowserPromptReturned()
    }

    OnboardingScreen(
        uiState = uiState,
        demoBrowserSurfaceHost = viewModel.demoBrowserSurfaceHost,
        demoBrowserNavigationState = viewModel.demoBrowserNavigationState,
        demoBrowserProgressState = viewModel.demoBrowserProgressState,
        onStepSelected = viewModel::onStepSelected,
        onAdvanceStep = viewModel::onAdvanceStep,
        onNavigateBackStep = viewModel::onNavigateBackStep,
        onSelectDemoBang = viewModel::onSelectDemoBang,
        onReloadDemoPage = viewModel::onReloadDemoPage,
        onToggleBlockAds = viewModel::onToggleBlockAds,
        onSetDefaultClicked = {
            viewModel.onSetDefaultClicked { intent ->
                defaultBrowserLauncher.launch(intent)
            }
        },
        onSkipOnboarding = viewModel::onSkipOnboarding,
        modifier = modifier,
    )
}
