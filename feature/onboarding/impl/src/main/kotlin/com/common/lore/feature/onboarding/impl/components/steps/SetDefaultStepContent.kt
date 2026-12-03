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
package com.common.lore.feature.onboarding.impl.components.steps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.component.LoreForegroundEmblem
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.onboarding.impl.OnboardingStep
import com.common.lore.feature.onboarding.impl.R
import com.common.lore.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.lore.feature.onboarding.impl.components.OnboardingBottomBar

private val BadgeIndigoColor = Color(0xFF0A056E)
private val HeadlineCobaltBlue = Color(0xFF0C4BF2)

/**
 * Step 5 (`SET_DEFAULT`): Centered dark-indigo emblem badge, cobalt-blue `"Never see another ad."`
 * headline, and subtitle matching Figma Page 5 `#06`.
 */
@Composable
internal fun SetDefaultStepContent(
    modifier: Modifier = Modifier,
) {
    val emblemDesc = stringResource(R.string.feature_onboarding_impl_emblem_cd)

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp)
            .padding(top = 32.dp, bottom = 104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(118.dp)
                .clip(CircleShape)
                .background(BadgeIndigoColor)
                .semantics { contentDescription = emblemDesc },
            contentAlignment = Alignment.Center,
        ) {
            LoreForegroundEmblem(modifier = Modifier.size(74.dp))
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.feature_onboarding_impl_set_default_title),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = HeadlineCobaltBlue,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.feature_onboarding_impl_set_default_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = Color(0xFF1A153A).copy(alpha = 0.80f),
            textAlign = TextAlign.Center,
        )
    }
}

@ThemePreviews
@Composable
private fun SetDefaultStepContentPreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            OnboardingBackdrop(pageOffsetProvider = { 4f })
            SetDefaultStepContent()
            OnboardingBottomBar(
                currentStep = OnboardingStep.SET_DEFAULT,
                isPrimaryCtaEnabled = true,
                pageOffsetProvider = { 4f },
                onPrimaryAction = {},
                onSkip = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
