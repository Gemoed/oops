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
package com.common.oops.feature.onboarding.impl.components.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsOnboardingTheme
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.ui.DevicePreviews
import com.common.oops.feature.onboarding.impl.OnboardingStep
import com.common.oops.feature.onboarding.impl.R
import com.common.oops.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.oops.feature.onboarding.impl.components.OnboardingBottomBar
import com.common.oops.feature.onboarding.impl.components.OnboardingEmblemSticker
import com.common.oops.feature.onboarding.impl.components.OnboardingTokens

/**
 * Step 4 (`SET_DEFAULT`): Centered tilted circular vinyl-sticker app icon matching Step 1's sticker
 * finish, emphasized display headline, and subtitle over the pastel-to-white Figma backdrop.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SetDefaultStepContent(
    modifier: Modifier = Modifier,
) {
    val emblemDesc = stringResource(R.string.feature_onboarding_impl_emblem_cd)

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = OnboardingTokens.ScreenHorizontalPadding)
                .padding(top = 24.dp, bottom = OnboardingTokens.ContentBottomClearance),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            OnboardingEmblemSticker(
                size = OnboardingTokens.SetDefaultAppIconSize,
                contentDescription = emblemDesc,
                rotationZProvider = { OnboardingTokens.SET_DEFAULT_APP_ICON_TILT_DEGREES },
                shape = CircleShape,
                borderWidth = OnboardingTokens.SetDefaultAppIconBorderWidth,
            )

            Spacer(modifier = Modifier.height(OnboardingTokens.SetDefaultIconToTitleGap))

            Text(
                text = stringResource(R.string.feature_onboarding_impl_set_default_title),
                style = MaterialTheme.typography.displayMediumEmphasized,
                color = OnboardingTokens.InkOceanNavy,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(OnboardingTokens.SetDefaultTitleToSubtitleGap))

            Text(
                text = stringResource(R.string.feature_onboarding_impl_set_default_subtitle),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = OnboardingTokens.InkSlateBlue,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = OnboardingTokens.SetDefaultSubtitleMaxWidth),
            )
        }
    }
}

@DevicePreviews
@ThemePreviews
@Composable
private fun SetDefaultStepContentPreview() {
    OopsTheme {
        OopsOnboardingTheme {
            Box(modifier = Modifier.fillMaxSize()) {
                OnboardingBackdrop(pageOffsetProvider = { 3f })
                SetDefaultStepContent()
                OnboardingBottomBar(
                    currentStep = OnboardingStep.SET_DEFAULT,
                    isPrimaryCtaEnabled = true,
                    pageOffsetProvider = { 3f },
                    onPrimaryAction = {},
                    onSkip = {},
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
