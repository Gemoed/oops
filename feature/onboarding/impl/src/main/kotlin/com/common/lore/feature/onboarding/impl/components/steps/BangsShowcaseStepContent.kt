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

import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.feature.onboarding.impl.DemoBangSample
import com.common.lore.feature.onboarding.impl.OnboardingDemoCatalog
import com.common.lore.feature.onboarding.impl.OnboardingStep
import com.common.lore.feature.onboarding.impl.R
import com.common.lore.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.lore.feature.onboarding.impl.components.OnboardingBottomBar
import com.common.lore.feature.onboarding.impl.components.OnboardingPhoneFrame
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Step 3 (`BANGS_SHOWCASE`): Inside the phone frame, renders the authentic shared Lore search
 * sheet (`LoreSearchInputPill` + `SearchSheetListItem` + `BangTriggerBadge`) that commits into a
 * live GeckoView `BrowserSurface` with real transitions while swapping the top headline into a
 * centered checkmark badge.
 */
@Composable
internal fun BangsShowcaseStepContent(
    selectedSample: DemoBangSample?,
    surfaceHost: BrowserSurfaceHost,
    navigationStateFlow: StateFlow<ActiveTabNavigationState>,
    progressStateFlow: StateFlow<ActiveTabProgressState>,
    onSelectSample: (DemoBangSample?) -> Unit,
    onReloadPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.22f),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = selectedSample != null,
                transitionSpec = {
                    if (targetState) {
                        (
                            fadeIn(tween(180, easing = BrowserStandardEasing)) +
                                scaleIn(
                                    initialScale = 0.22f,
                                    animationSpec = spring(
                                        dampingRatio = 0.62f,
                                        stiffness = 420f,
                                    ),
                                )
                            ).togetherWith(
                            fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)),
                        )
                    } else {
                        (
                            fadeIn(tween(220, easing = BrowserStandardEasing)) +
                                scaleIn(initialScale = 0.92f, animationSpec = tween(220))
                            ).togetherWith(
                            fadeOut(tween(140)) + scaleOut(targetScale = 0.5f, animationSpec = tween(140)),
                        )
                    }
                },
                label = "BangsStepHeaderTransition",
            ) { hasTriedBang ->
                if (hasTriedBang) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(58.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(LoreIcons.Checkmark),
                                contentDescription = stringResource(R.string.feature_onboarding_impl_bangs_checked_cd),
                                tint = Color(0xFF5C56C9),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                } else {
                    val prefix = stringResource(R.string.feature_onboarding_impl_bangs_prefix)
                    val emphasis = stringResource(R.string.feature_onboarding_impl_bangs_emphasis)
                    val suffix = stringResource(R.string.feature_onboarding_impl_bangs_suffix)
                    val headline = buildAnnotatedString {
                        append(prefix)
                        append(' ')
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(emphasis)
                        }
                        append('\n')
                        append(suffix)
                    }
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        val isResultState = selectedSample != null
        OnboardingPhoneFrame(
            darkStatusBar = !isResultState,
            statusBarBackgroundColor = if (isResultState) Color.White else Color.Transparent,
            modifier = Modifier
                .weight(0.78f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            AnimatedContent(
                targetState = selectedSample,
                transitionSpec = {
                    fadeIn(tween(220, easing = BrowserStandardEasing))
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "OnboardingPhoneBangContent",
            ) { activeSample ->
                if (activeSample == null) {
                    MiniLoreSearchSheetPreview(onSelectSample = onSelectSample)
                } else {
                    MiniLoreResultPagePreview(
                        sample = activeSample,
                        surfaceHost = surfaceHost,
                        navigationStateFlow = navigationStateFlow,
                        progressStateFlow = progressStateFlow,
                        onReset = { onSelectSample(null) },
                        onReload = onReloadPage,
                    )
                }
            }
        }
    }
}

private val PreviewSurfaceHost = object : BrowserSurfaceHost {
    override fun attachView(view: View, selectedTabId: String?) = Unit
}

@ThemePreviews
@Composable
private fun BangsShowcaseStepContentPreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            OnboardingBackdrop(pageOffsetProvider = { 2f })
            BangsShowcaseStepContent(
                selectedSample = null,
                surfaceHost = PreviewSurfaceHost,
                navigationStateFlow = MutableStateFlow(ActiveTabNavigationState()),
                progressStateFlow = MutableStateFlow(ActiveTabProgressState()),
                onSelectSample = {},
                onReloadPage = {},
            )
            OnboardingBottomBar(
                currentStep = OnboardingStep.BANGS_SHOWCASE,
                isPrimaryCtaEnabled = false,
                pageOffsetProvider = { 2f },
                onPrimaryAction = {},
                onSkip = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun BangsShowcaseStepResultPreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            OnboardingBackdrop(pageOffsetProvider = { 2f })
            BangsShowcaseStepContent(
                selectedSample = OnboardingDemoCatalog.samples.first(),
                surfaceHost = PreviewSurfaceHost,
                navigationStateFlow = MutableStateFlow(
                    ActiveTabNavigationState(
                        tabId = "onboarding-demo-tab",
                        url = "https://en.wikipedia.org/wiki/Florida_Man",
                    ),
                ),
                progressStateFlow = MutableStateFlow(
                    ActiveTabProgressState(hasPaintedFirstFrame = true),
                ),
                onSelectSample = {},
                onReloadPage = {},
            )
            OnboardingBottomBar(
                currentStep = OnboardingStep.BANGS_SHOWCASE,
                isPrimaryCtaEnabled = true,
                pageOffsetProvider = { 2f },
                onPrimaryAction = {},
                onSkip = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
