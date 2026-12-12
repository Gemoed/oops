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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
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
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.ui.adaptiveIconPainterResource
import com.common.oops.core.ui.rememberAreAnimationsEnabled
import com.common.oops.feature.onboarding.impl.R
import com.common.oops.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.oops.feature.onboarding.impl.components.OnboardingTokens
import kotlinx.coroutines.delay

private val WelcomeIntroEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val WELCOME_EMBLEM_START_SCALE = 1.5f
private const val WELCOME_EMBLEM_UNMASKED_SCALE = 1.38f
private const val WELCOME_EMBLEM_STICKER_TILT_DEGREES = -6.5f
private val WelcomeEmblemStickerBorder = 3.5.dp
private val WelcomeHeadlineStartBlur = 18.dp
private val WelcomeHeadlineStartOffset = 12.dp
private val WelcomeButtonStartOffset = 16.dp
private val WelcomeHeadlineOpticalAlignment = BiasAlignment(0f, -0.04f)

/**
 * Step 1 (`WELCOME`): Standalone welcome screen without the shared bottom bar.
 *
 * Choreographs a cohesive two-stage entrance across the pastel canvas:
 * 1. The full launcher icon styled as a tilted, slightly scuffed `extraExtraLarge` vinyl
 *    sticker glides from optical center up to top-center while the `Instrument Serif` hero
 *    headline sharpens out of blur into optical center.
 * 2. The surface-styled `"Get in"` button lifts smoothly into bottom-end, visually anchored
 *    by the same sky-blue and ocean-navy palette as the emblem and headline.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WelcomeStepContent(
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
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
    val appIconPainter = adaptiveIconPainterResource(
        context = context,
        id = OopsIcons.LauncherPreview,
        applySystemMask = false,
        unmaskedScale = WELCOME_EMBLEM_UNMASKED_SCALE,
    )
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
            WelcomeEmblemBadge(
                painter = appIconPainter,
                contentDescription = emblemDesc,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = OnboardingTokens.WelcomeEmblemTopOffset)
                    .graphicsLayer {
                        val progress = introProgress.value
                        val scale = lerp(WELCOME_EMBLEM_START_SCALE, 1f, progress)
                        val restingCenterY =
                            OnboardingTokens.WelcomeEmblemTopOffset.toPx() +
                                OnboardingTokens.WelcomeEmblemSize.toPx() * 0.5f
                        val startTranslationY = if (containerHeightPx > 0f) {
                            (containerHeightPx * 0.46f) - restingCenterY
                        } else {
                            0f
                        }
                        scaleX = scale
                        scaleY = scale
                        translationY = startTranslationY * (1f - progress)
                    },
            )

            Text(
                text = headline,
                style = headlineStyle,
                color = OnboardingTokens.InkOceanNavy,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(WelcomeHeadlineOpticalAlignment)
                    .graphicsLayer {
                        val progress = introProgress.value
                        val blurPx = WelcomeHeadlineStartBlur.toPx() * (1f - progress)
                        val scale = lerp(1.05f, 1f, progress)
                        alpha = lerp(0.28f, 1f, progress)
                        scaleX = scale
                        scaleY = scale
                        translationY = WelcomeHeadlineStartOffset.toPx() * (1f - progress)
                        renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.5f) {
                            BlurEffect(blurPx, blurPx, TileMode.Decal)
                        } else {
                            null
                        }
                    },
            )

            WelcomePrimaryButton(
                onClick = {
                    if (buttonProgress.value > 0.25f) {
                        onPrimaryAction()
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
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
                WelcomeEmblemBadge(
                    painter = appIconPainter,
                    contentDescription = emblemDesc,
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
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = buttonHeight),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomeEmblemBadge(
    painter: Painter?,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val stickerShape = MaterialTheme.shapes.extraLarge
    Box(
        modifier = modifier
            .size(OnboardingTokens.WelcomeEmblemSize)
            .graphicsLayer {
                rotationZ = WELCOME_EMBLEM_STICKER_TILT_DEGREES
            }
            .shadow(
                elevation = 8.dp,
                shape = stickerShape,
                ambientColor = OnboardingTokens.InkOceanNavy.copy(alpha = 0.34f),
                spotColor = OnboardingTokens.InkOceanNavy.copy(alpha = 0.34f),
            )
            .clip(stickerShape)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = WelcomeEmblemStickerBorder,
                    color = OnboardingTokens.PastelSurfaceBase,
                    shape = stickerShape,
                )
                .drawBehind {
                    drawStickerScuffs()
                },
        )
    }
}

private fun DrawScope.drawStickerScuffs() {
    val w = size.width
    val h = size.height

    // Subtle edge-zone vinyl scuff marks (kept outside the central icon artwork)
    drawLine(
        color = Color.White.copy(alpha = 0.24f),
        start = Offset(w * 0.16f, h * 0.20f),
        end = Offset(w * 0.26f, h * 0.13f),
        strokeWidth = 1.2.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color.White.copy(alpha = 0.20f),
        start = Offset(w * 0.19f, h * 0.84f),
        end = Offset(w * 0.30f, h * 0.78f),
        strokeWidth = 1.1.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = OnboardingTokens.InkOceanNavy.copy(alpha = 0.10f),
        start = Offset(w * 0.74f, h * 0.82f),
        end = Offset(w * 0.83f, h * 0.73f),
        strokeWidth = 1.0.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonHeight = ButtonDefaults.MediumContainerHeight
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapesFor(buttonHeight),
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
