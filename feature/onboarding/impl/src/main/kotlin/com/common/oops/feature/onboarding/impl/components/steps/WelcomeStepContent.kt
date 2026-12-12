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

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.ui.rememberAreAnimationsEnabled
import com.common.oops.feature.onboarding.impl.R
import com.common.oops.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.oops.feature.onboarding.impl.components.OnboardingTokens
import kotlinx.coroutines.delay

private val WelcomeIntroEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val WELCOME_EMBLEM_START_SCALE = 2.0f
private val WelcomeHeadlineStartBlur = 20.dp
private val WelcomeHeadlineStartOffset = 12.dp
private val WelcomeButtonStartOffset = 16.dp

/**
 * Step 1 (`WELCOME`): Standalone welcome screen without the shared bottom bar.
 *
 * Choreographs the two-stage entrance:
 * 1. The current foreground logo scales down from center to top-center while the centered
 *    `displayMediumEmphasized` headline sharpens out of blur in the middle of the screen.
 * 2. The Material 3 Expressive medium `"Let's go"` button fades and lifts in at the bottom
 *    with content-aware width.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WelcomeStepContent(
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isInspectionMode = LocalInspectionMode.current
    val animationsEnabled = rememberAreAnimationsEnabled()
    val shouldAnimate = animationsEnabled && !isInspectionMode

    var hasPlayedIntro by rememberSaveable { mutableStateOf(false) }
    val skipToSettled = !shouldAnimate || hasPlayedIntro

    val introProgress = remember(skipToSettled) {
        Animatable(if (skipToSettled) 1f else 0f)
    }
    val buttonProgress = remember(skipToSettled) {
        Animatable(if (skipToSettled) 1f else 0f)
    }

    LaunchedEffect(skipToSettled) {
        if (skipToSettled) {
            introProgress.snapTo(1f)
            buttonProgress.snapTo(1f)
            return@LaunchedEffect
        }
        introProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 850, easing = WelcomeIntroEasing),
        )
        delay(120L)
        buttonProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 420, easing = WelcomeIntroEasing),
        )
        hasPlayedIntro = true
    }

    val emblemDesc = stringResource(R.string.feature_onboarding_impl_emblem_cd)
    val lineOne = stringResource(R.string.feature_onboarding_impl_welcome_line_one)
    val wantWord = stringResource(R.string.feature_onboarding_impl_welcome_want)
    val emphasisWord = stringResource(R.string.feature_onboarding_impl_welcome_emphasis)
    val lineThree = stringResource(R.string.feature_onboarding_impl_welcome_line_three)

    val headline = remember(lineOne, wantWord, emphasisWord, lineThree) {
        buildAnnotatedString {
            append(lineOne)
            append('\n')
            append(wantWord)
            append(' ')
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                append(emphasisWord)
            }
            append('\n')
            append(lineThree)
        }
    }

    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    val buttonHeight = ButtonDefaults.MediumContainerHeight

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = OnboardingTokens.ScreenHorizontalPadding)
            .onSizeChanged { size ->
                containerHeightPx = size.height.toFloat()
            },
    ) {
        if (maxHeight >= OnboardingTokens.CompactHeightBreakpoint) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = OnboardingTokens.WelcomeEmblemTopOffset)
                    .size(
                        width = OnboardingTokens.WelcomeEmblemLayoutWidth,
                        height = OnboardingTokens.WelcomeEmblemLayoutHeight,
                    )
                    .graphicsLayer {
                        val progress = introProgress.value
                        val scale = lerp(WELCOME_EMBLEM_START_SCALE, 1f, progress)
                        val restingCenterY =
                            OnboardingTokens.WelcomeEmblemTopOffset.toPx() +
                                OnboardingTokens.WelcomeEmblemLayoutHeight.toPx() * 0.5f
                        val startTranslationY = if (containerHeightPx > 0f) {
                            (containerHeightPx * 0.5f) - restingCenterY
                        } else {
                            0f
                        }
                        scaleX = scale
                        scaleY = scale
                        translationY = startTranslationY * (1f - progress)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(OopsIcons.LauncherForeground),
                    contentDescription = emblemDesc,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.requiredSize(OnboardingTokens.WelcomeEmblemCanvasSize),
                )
            }

            Text(
                text = headline,
                style = MaterialTheme.typography.displayMediumEmphasized,
                color = OnboardingTokens.InkOceanNavy,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        val progress = introProgress.value
                        val blurPx = WelcomeHeadlineStartBlur.toPx() * (1f - progress)
                        val scale = lerp(1.06f, 1f, progress)
                        alpha = lerp(0.30f, 1f, progress)
                        scaleX = scale
                        scaleY = scale
                        translationY = WelcomeHeadlineStartOffset.toPx() * (1f - progress)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.5f) {
                            renderEffect = BlurEffect(blurPx, blurPx, TileMode.Decal)
                        } else {
                            renderEffect = null
                        }
                    },
            )

            Button(
                onClick = {
                    if (buttonProgress.value > 0.25f) {
                        onPrimaryAction()
                    }
                },
                shapes = ButtonDefaults.shapesFor(buttonHeight),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OnboardingTokens.ActionCobalt,
                    contentColor = Color.White,
                    disabledContainerColor = OnboardingTokens.ActionCobalt.copy(alpha = 0.38f),
                    disabledContentColor = Color.White.copy(alpha = 0.72f),
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = OnboardingTokens.WelcomeButtonBottomPadding)
                    .heightIn(min = buttonHeight)
                    .graphicsLayer {
                        val progress = buttonProgress.value
                        val scale = lerp(0.95f, 1f, progress)
                        alpha = progress
                        scaleX = scale
                        scaleY = scale
                        translationY = WelcomeButtonStartOffset.toPx() * (1f - progress)
                    },
                contentPadding = ButtonDefaults.contentPaddingFor(
                    buttonHeight = buttonHeight,
                    hasEndIcon = false,
                ),
            ) {
                Text(
                    text = stringResource(R.string.feature_onboarding_impl_lets_go),
                    style = ButtonDefaults.textStyleFor(buttonHeight),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = OnboardingTokens.WelcomeCompactSpacing),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(
                    OnboardingTokens.WelcomeCompactSpacing,
                    Alignment.CenterVertically,
                ),
            ) {
                Box(
                    modifier = Modifier.size(
                        width = OnboardingTokens.WelcomeEmblemLayoutWidth,
                        height = OnboardingTokens.WelcomeEmblemLayoutHeight,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(OopsIcons.LauncherForeground),
                        contentDescription = emblemDesc,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.requiredSize(OnboardingTokens.WelcomeEmblemCanvasSize),
                    )
                }

                Text(
                    text = headline,
                    style = MaterialTheme.typography.displayMediumEmphasized,
                    color = OnboardingTokens.InkOceanNavy,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onPrimaryAction,
                    shapes = ButtonDefaults.shapesFor(buttonHeight),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OnboardingTokens.ActionCobalt,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.heightIn(min = buttonHeight),
                    contentPadding = ButtonDefaults.contentPaddingFor(
                        buttonHeight = buttonHeight,
                        hasEndIcon = false,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.feature_onboarding_impl_lets_go),
                        style = ButtonDefaults.textStyleFor(buttonHeight),
                    )
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun WelcomeStepContentPreview() {
    OopsTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            OnboardingBackdrop(pageOffsetProvider = { 0f })
            WelcomeStepContent(onPrimaryAction = {})
        }
    }
}
