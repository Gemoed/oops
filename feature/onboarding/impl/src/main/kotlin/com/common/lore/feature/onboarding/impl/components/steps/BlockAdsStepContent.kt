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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.feature.onboarding.impl.OnboardingStep
import com.common.lore.feature.onboarding.impl.R
import com.common.lore.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.lore.feature.onboarding.impl.components.OnboardingBottomBar
import com.common.lore.feature.onboarding.impl.components.OnboardingPhoneFrame
import kotlinx.coroutines.delay

private val ArticleInk = Color(0xFF121622)
private val ArticleMuted = Color(0xFF5D6475)

/**
 * Step 4 (`BLOCK_ADS`): Modeled on Figma Page 5 `#04`/`#05` using the 0.30/0.70 vertical rhythm
 * with the shared phone frame hosting the `"Out West"` article, animated ad & cookie banner
 * collapse, and floating interactive `"Block ads"` switch card.
 */
@Composable
internal fun BlockAdsStepContent(
    isActiveStep: Boolean,
    blockAdsEnabled: Boolean,
    onToggleBlockAds: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    var hasRunEntryDemo by rememberSaveable { mutableStateOf(false) }
    var displayedSwitchOn by remember { mutableStateOf(!animationsEnabled && blockAdsEnabled) }

    LaunchedEffect(isActiveStep, animationsEnabled) {
        if (isActiveStep && !hasRunEntryDemo) {
            hasRunEntryDemo = true
            if (animationsEnabled && blockAdsEnabled) {
                displayedSwitchOn = false
                delay(550L)
                displayedSwitchOn = true
            } else {
                displayedSwitchOn = blockAdsEnabled
            }
        }
    }

    LaunchedEffect(blockAdsEnabled, hasRunEntryDemo) {
        if (hasRunEntryDemo) {
            displayedSwitchOn = blockAdsEnabled
        }
    }

    val showClutter = !displayedSwitchOn

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.30f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.feature_onboarding_impl_block_ads_title),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }

            OnboardingPhoneFrame(
                darkStatusBar = false,
                statusBarBackgroundColor = Color.White,
                modifier = Modifier
                    .weight(0.70f)
                    .fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .animateContentSize(tween(260, easing = BrowserStandardEasing)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimatedVisibility(
                            visible = showClutter,
                            enter = fadeIn(tween(220, easing = BrowserStandardEasing)) + expandVertically(),
                            exit = fadeOut(tween(260, easing = BrowserStandardEasing)) + shrinkVertically(),
                        ) {
                            SimulatedTopAdBanner()
                        }

                        Text(
                            text = stringResource(R.string.feature_onboarding_impl_article_masthead),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Black,
                            ),
                            color = ArticleInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            listOf(
                                R.string.feature_onboarding_impl_article_nav_one,
                                R.string.feature_onboarding_impl_article_nav_two,
                                R.string.feature_onboarding_impl_article_nav_three,
                            ).forEach { navRes ->
                                Text(
                                    text = stringResource(navRes),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = ArticleInk,
                                )
                            }
                        }

                        HorizontalDivider(color = ArticleInk.copy(alpha = 0.14f))

                        Text(
                            text = stringResource(R.string.feature_onboarding_impl_article_kicker),
                            style = MaterialTheme.typography.labelMedium,
                            color = ArticleMuted,
                        )
                        Text(
                            text = stringResource(R.string.feature_onboarding_impl_article_headline),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = ArticleInk,
                        )
                        Text(
                            text = stringResource(R.string.feature_onboarding_impl_article_date),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = ArticleMuted,
                        )

                        TrailScenicPreviewCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showClutter,
                        enter = fadeIn(tween(220)) + expandVertically(),
                        exit = fadeOut(tween(260)) + shrinkVertically(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 82.dp),
                    ) {
                        SimulatedCookieConsentBar()
                    }
                }
            }
        }

        // Floating interactive "Block ads" card matching Figma Page 5 #04/#05
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            shadowElevation = 10.dp,
            onClick = {
                val next = !displayedSwitchOn
                displayedSwitchOn = next
                onToggleBlockAds(next)
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 114.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    painter = painterResource(LoreIcons.CirclePlaceholderOff),
                    contentDescription = null,
                    tint = ArticleInk,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.feature_onboarding_impl_block_ads_switch_label),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ArticleInk,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = displayedSwitchOn,
                    onCheckedChange = { next ->
                        displayedSwitchOn = next
                        onToggleBlockAds(next)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF4F46E5),
                        uncheckedThumbColor = Color(0xFF6B7280),
                        uncheckedTrackColor = Color(0xFFE5E7EB),
                    ),
                )
            }
        }
    }
}

@Composable
private fun SimulatedTopAdBanner() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.feature_onboarding_impl_article_advertisement),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            color = ArticleMuted,
        )
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color(0xFF0E1117),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.feature_onboarding_impl_article_ad_brand),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.feature_onboarding_impl_article_ad_copy),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun TrailScenicPreviewCard(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFBCE3F7), Color(0xFF8ECAE6), Color(0xFF5D92A8)),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val mountain = Path().apply {
                moveTo(0f, size.height * 0.62f)
                lineTo(size.width * 0.28f, size.height * 0.42f)
                lineTo(size.width * 0.56f, size.height * 0.54f)
                lineTo(size.width * 0.84f, size.height * 0.36f)
                lineTo(size.width, size.height * 0.48f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path = mountain, color = Color(0xFF3E6C7A))

            val ridge = Path().apply {
                moveTo(0f, size.height * 0.72f)
                lineTo(size.width * 0.44f, size.height * 0.56f)
                lineTo(size.width, size.height * 0.68f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path = ridge, color = Color(0xFF284852))
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = size.minDimension * 0.14f,
                center = Offset(size.width * 0.75f, size.height * 0.24f),
            )
        }
    }
}

@Composable
private fun SimulatedCookieConsentBar() {
    Surface(
        color = Color(0xFF1F3C9B),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.feature_onboarding_impl_simulated_cookie_copy),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@ThemePreviews
@Composable
private fun BlockAdsStepContentPreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            OnboardingBackdrop(pageOffsetProvider = { 3f })
            BlockAdsStepContent(
                isActiveStep = true,
                blockAdsEnabled = true,
                onToggleBlockAds = {},
            )
            OnboardingBottomBar(
                currentStep = OnboardingStep.BLOCK_ADS,
                isPrimaryCtaEnabled = true,
                pageOffsetProvider = { 3f },
                onPrimaryAction = {},
                onSkip = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
