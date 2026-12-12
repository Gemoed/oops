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
package com.common.oops.feature.onboarding.impl

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

/**
 * Internal single-host route for the 4-screen onboarding flow, wired to [OnboardingViewModel],
 * [LifecycleResumeEffect] status refreshes, and safe system default-browser prompt launching.
 */
@Composable
internal fun OnboardingRoute(
    modifier: Modifier = Modifier,
    onOnboardingCompleted: () -> Unit = {},
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.onDefaultBrowserPromptReturned()
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is OnboardingEffect.LaunchDefaultBrowserPrompt -> {
                        val intent = viewModel.createDefaultBrowserPromptIntent(effect.useRolePrompt)
                        try {
                            defaultBrowserLauncher.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            viewModel.onDefaultBrowserPromptLaunchFailed()
                        } catch (_: SecurityException) {
                            viewModel.onDefaultBrowserPromptLaunchFailed()
                        }
                    }
                }
            }
        }
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onRefreshDefaultBrowserStatus()
        onPauseOrDispose {}
    }

    when (val state = uiState) {
        OnboardingUiState.Loading -> Box(modifier = modifier.fillMaxSize())

        is OnboardingUiState.Ready -> {
            LaunchedEffect(state.isCompleting) {
                if (state.isCompleting) {
                    onOnboardingCompleted()
                }
            }
            OnboardingScreen(
                uiState = state,
                onStepSelected = viewModel::onStepSelected,
                onAdvanceStep = viewModel::onAdvanceStep,
                onNavigateBackStep = viewModel::onNavigateBackStep,
                onToggleBlockAds = viewModel::onToggleBlockAds,
                onSetDefaultClicked = viewModel::onSetDefaultClicked,
                onSkipOnboarding = viewModel::onSkipOnboarding,
                modifier = modifier,
            )
        }
    }
}
