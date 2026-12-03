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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.component.LoreForegroundEmblem
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.feature.onboarding.impl.OnboardingStep
import com.common.lore.feature.onboarding.impl.R
import com.common.lore.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.lore.feature.onboarding.impl.components.OnboardingBottomBar

/**
 * Step 1 (`WELCOME`): Top-positioned Lore emblem and centered `"Get what you want twice as fast."`
 * headline matching Figma Page 5 `#02 - Welcome`. Bottom action is hosted by [OnboardingBottomBar].
 */
@Composable
internal fun WelcomeStepContent(
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val emblemScale = remember { Animatable(if (animationsEnabled) 0.84f else 1f) }
    val emblemDesc = stringResource(R.string.feature_onboarding_impl_emblem_cd)

    LaunchedEffect(animationsEnabled) {
        if (animationsEnabled) {
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        } else {
            emblemScale.snapTo(1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
    ) {
        LoreForegroundEmblem(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
                .size(80.dp)
                .semantics { contentDescription = emblemDesc }
                .graphicsLayer {
                    val s = emblemScale.value
                    scaleX = s
                    scaleY = s
                },
        )

        val lineOne = stringResource(R.string.feature_onboarding_impl_welcome_line_one)
        val wantWord = stringResource(R.string.feature_onboarding_impl_welcome_want)
        val twiceWord = stringResource(R.string.feature_onboarding_impl_welcome_emphasis)
        val lineThree = stringResource(R.string.feature_onboarding_impl_welcome_line_three)

        val headline = buildAnnotatedString {
            append(lineOne)
            append('\n')
            append(wantWord)
            append(' ')
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                append(twiceWord)
            }
            append('\n')
            append(lineThree)
        }

        Text(
            text = headline,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@ThemePreviews
@Composable
private fun WelcomeStepContentPreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            OnboardingBackdrop(pageOffsetProvider = { 0f })
            WelcomeStepContent()
            OnboardingBottomBar(
                currentStep = OnboardingStep.WELCOME,
                isPrimaryCtaEnabled = true,
                pageOffsetProvider = { 0f },
                onPrimaryAction = {},
                onSkip = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
