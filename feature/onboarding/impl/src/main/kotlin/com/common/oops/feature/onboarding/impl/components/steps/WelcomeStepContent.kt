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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsOnboardingTheme
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.ui.DevicePreviews
import com.common.oops.core.ui.rememberAreAnimationsEnabled
import com.common.oops.feature.onboarding.impl.R
import com.common.oops.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.oops.feature.onboarding.impl.components.OnboardingTokens
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val WelcomeIntroEasing = CubicBezierEasing(0.18f, 0.88f, 0.24f, 1.0f)
private val WelcomeButtonEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
private const val WELCOME_INTRO_DURATION_MS = 500
private const val WELCOME_BUTTON_DELAY_MS = 80L
private const val WELCOME_BUTTON_DURATION_MS = 360
private const val WELCOME_EMBLEM_START_SCALE = 2.65f
private const val WELCOME_EMBLEM_UNMASKED_SCALE = 1.38f
private const val WELCOME_EMBLEM_START_TILT_DEGREES = 0f
private const val WELCOME_EMBLEM_STICKER_TILT_DEGREES = -6.5f
private const val WELCOME_HEADLINE_START_SCALE = 1.34f
private val WelcomeEmblemStickerBorder = 3.5.dp
private val WelcomeHeadlineStartOffset = 26.dp
private val WelcomeButtonStartOffset = 14.dp
private val WelcomeHeadlineOpticalAlignment = BiasAlignment(0f, -0.04f)
private val WelcomeEmblemScuffWhiteHigh = Color.White.copy(alpha = 0.24f)
private val WelcomeEmblemScuffWhiteLow = Color.White.copy(alpha = 0.20f)
private val WelcomeEmblemScuffNavy = OnboardingTokens.InkOceanNavy.copy(alpha = 0.10f)
private val WelcomeEmblemShadowColor = OnboardingTokens.InkOceanNavy.copy(alpha = 0.34f)

/**
 * Step 1 (`WELCOME`): Standalone welcome screen without the shared bottom bar.
 *
 * Choreographs a snappy ~500ms two-stage entrance across the pastel canvas with zero tap lockout:
 * 1. The full launcher icon styled as a tilted, slightly scuffed `extraExtraLarge` vinyl
 *    sticker glides from optical center up to top-center while the `Instrument Serif` hero
 *    headline scales and fades crisply into optical center.
 * 2. The surface-styled `"Get in"` button lifts smoothly into bottom-center and accepts taps
 *    immediately from first frame appearance.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WelcomeStepContent(
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier,
    animationsEnabled: Boolean = rememberAreAnimationsEnabled(),
) {
    val isInspectionMode = LocalInspectionMode.current
    val shouldAnimate = animationsEnabled && !isInspectionMode

    var hasPlayedIntro by rememberSaveable { mutableStateOf(false) }
    val skipToSettled = !shouldAnimate || hasPlayedIntro

    val introProgress = remember {
        Animatable(if (skipToSettled) 1f else 0f)
    }
    val buttonProgress = remember {
        Animatable(if (skipToSettled) 1f else 0f)
    }

    LaunchedEffect(skipToSettled) {
        if (skipToSettled) {
            introProgress.snapTo(1f)
            buttonProgress.snapTo(1f)
            return@LaunchedEffect
        }
        coroutineScope {
            launch {
                introProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = WELCOME_INTRO_DURATION_MS,
                        easing = WelcomeIntroEasing,
                    ),
                )
            }
            launch {
                delay(WELCOME_BUTTON_DELAY_MS)
                buttonProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = WELCOME_BUTTON_DURATION_MS,
                        easing = WelcomeButtonEasing,
                    ),
                )
            }
        }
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

    val headlineStyle = MaterialTheme.typography.displayMediumEmphasized.copy(
        fontSize = 50.sp,
        lineHeight = 52.sp,
        letterSpacing = (-0.5).sp,
    )
    val density = LocalDensity.current
    val containerHeightPx = LocalWindowInfo.current.containerSize.height
    val windowHeightDp = if (containerHeightPx > 0) {
        with(density) { containerHeightPx.toDp() }
    } else {
        LocalConfiguration.current.screenHeightDp.dp
    }
    val buttonHeight = ButtonDefaults.MediumContainerHeight

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = OnboardingTokens.ScreenHorizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        if (windowHeightDp >= OnboardingTokens.CompactHeightBreakpoint) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp),
            ) {
                Text(
                    text = headline,
                    style = headlineStyle,
                    color = OnboardingTokens.InkOceanNavy,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(WelcomeHeadlineOpticalAlignment)
                        .graphicsLayer {
                            val progress = introProgress.value
                            val scale = lerp(WELCOME_HEADLINE_START_SCALE, 1f, progress)
                            alpha = lerp(0.18f, 1f, progress)
                            scaleX = scale
                            scaleY = scale
                            translationY = WelcomeHeadlineStartOffset.toPx() * (1f - progress)
                        },
                )

                WelcomeEmblemBadge(
                    contentDescription = emblemDesc,
                    rotationZProvider = {
                        lerp(
                            WELCOME_EMBLEM_START_TILT_DEGREES,
                            WELCOME_EMBLEM_STICKER_TILT_DEGREES,
                            introProgress.value,
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = OnboardingTokens.WelcomeEmblemTopOffset)
                        .graphicsLayer {
                            val progress = introProgress.value
                            val scale = lerp(WELCOME_EMBLEM_START_SCALE, 1f, progress)
                            val targetHeightPx = if (containerHeightPx > 0) {
                                containerHeightPx.toFloat()
                            } else {
                                windowHeightDp.toPx()
                            }
                            val restingCenterY =
                                OnboardingTokens.WelcomeEmblemTopOffset.toPx() +
                                    OnboardingTokens.WelcomeEmblemSize.toPx() * 0.5f
                            val startTranslationY = (targetHeightPx * 0.45f) - restingCenterY
                            scaleX = scale
                            scaleY = scale
                            translationY = startTranslationY * (1f - progress)
                        },
                )

                WelcomePrimaryButton(
                    onClick = onPrimaryAction,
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
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = OnboardingTokens.WelcomeCompactSpacing),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(
                    OnboardingTokens.WelcomeCompactSpacing,
                    Alignment.CenterVertically,
                ),
            ) {
                WelcomeEmblemBadge(
                    contentDescription = emblemDesc,
                    rotationZProvider = { WELCOME_EMBLEM_STICKER_TILT_DEGREES },
                )

                Text(
                    text = headline,
                    style = headlineStyle,
                    color = OnboardingTokens.InkOceanNavy,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(4.dp))

                WelcomePrimaryButton(
                    onClick = onPrimaryAction,
                    modifier = Modifier.heightIn(min = buttonHeight),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomeEmblemBadge(
    contentDescription: String,
    rotationZProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val stickerShape = MaterialTheme.shapes.extraLarge
    val density = LocalDensity.current
    Box(
        modifier = modifier
            .size(OnboardingTokens.WelcomeEmblemSize)
            .graphicsLayer {
                rotationZ = rotationZProvider()
            }
            .shadow(
                elevation = 8.dp,
                shape = stickerShape,
                ambientColor = WelcomeEmblemShadowColor,
                spotColor = WelcomeEmblemShadowColor,
            )
            .clip(stickerShape)
            .drawWithCache {
                val borderWidthPx = WelcomeEmblemStickerBorder.toPx()
                val halfBorderPx = borderWidthPx * 0.5f
                val cornerRadiusPx = stickerShape.topStart.toPx(size, density) - halfBorderPx
                val borderCorner = CornerRadius(cornerRadiusPx.coerceAtLeast(0f))
                val borderStroke = Stroke(width = borderWidthPx)
                val borderTopLeft = Offset(halfBorderPx, halfBorderPx)
                val borderSize = size.copy(
                    width = (size.width - borderWidthPx).coerceAtLeast(0f),
                    height = (size.height - borderWidthPx).coerceAtLeast(0f),
                )
                val w = size.width
                val h = size.height
                val scuff1Start = Offset(w * 0.16f, h * 0.20f)
                val scuff1End = Offset(w * 0.26f, h * 0.13f)
                val scuff1Width = 1.2.dp.toPx()
                val scuff2Start = Offset(w * 0.19f, h * 0.84f)
                val scuff2End = Offset(w * 0.30f, h * 0.78f)
                val scuff2Width = 1.1.dp.toPx()
                val scuff3Start = Offset(w * 0.74f, h * 0.82f)
                val scuff3End = Offset(w * 0.83f, h * 0.73f)
                val scuff3Width = 1.0.dp.toPx()

                onDrawWithContent {
                    drawContent()
                    drawRoundRect(
                        color = OnboardingTokens.PastelSurfaceBase,
                        topLeft = borderTopLeft,
                        size = borderSize,
                        cornerRadius = borderCorner,
                        style = borderStroke,
                    )
                    // Subtle edge-zone vinyl scuff marks (kept outside the central icon artwork)
                    drawLine(
                        color = WelcomeEmblemScuffWhiteHigh,
                        start = scuff1Start,
                        end = scuff1End,
                        strokeWidth = scuff1Width,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = WelcomeEmblemScuffWhiteLow,
                        start = scuff2Start,
                        end = scuff2End,
                        strokeWidth = scuff2Width,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = WelcomeEmblemScuffNavy,
                        start = scuff3Start,
                        end = scuff3End,
                        strokeWidth = scuff3Width,
                        cap = StrokeCap.Round,
                    )
                }
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(OopsIcons.LauncherBackground),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = WELCOME_EMBLEM_UNMASKED_SCALE
                    scaleY = WELCOME_EMBLEM_UNMASKED_SCALE
                },
        )
        Image(
            painter = painterResource(OopsIcons.LauncherForeground),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = WELCOME_EMBLEM_UNMASKED_SCALE
                    scaleY = WELCOME_EMBLEM_UNMASKED_SCALE
                },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonHeight = ButtonDefaults.MediumContainerHeight
    val buttonShapes = ButtonDefaults.shapesFor(buttonHeight)
    Button(
        onClick = onClick,
        shapes = buttonShapes,
        colors = ButtonDefaults.buttonColors(
            containerColor = OnboardingTokens.WelcomeButtonContainer,
            contentColor = OnboardingTokens.InkOceanNavy,
            disabledContainerColor = OnboardingTokens.WelcomeButtonContainer.copy(alpha = 0.45f),
            disabledContentColor = OnboardingTokens.InkOceanNavy.copy(alpha = 0.50f),
        ),
        border = BorderStroke(1.dp, OnboardingTokens.WelcomeButtonBorder),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 2.dp,
            pressedElevation = 0.dp,
        ),
        modifier = modifier,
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

@DevicePreviews
@ThemePreviews
@Composable
private fun WelcomeStepContentPreview() {
    OopsTheme {
        OopsOnboardingTheme {
            Box(modifier = Modifier.fillMaxSize()) {
                OnboardingBackdrop(pageOffsetProvider = { 0f })
                WelcomeStepContent(onPrimaryAction = {})
            }
        }
    }
}
