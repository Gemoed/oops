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
package com.common.oops.feature.onboarding.impl.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * Centralized design tokens for the 5-screen onboarding flow: shared 5-color pastel palette,
 * high-contrast semantic inks, 4dp/8dp spatial rhythm, and phone-frame geometry.
 */
internal object OnboardingTokens {
    // Shared onboarding pastel palette: ["#CDB4DB", "#FFC8DD", "#FFAFCC", "#BDE0FE", "#A2D2FF"]
    val PastelLavender = Color(0xFFCDB4DB)
    val PastelBlushPink = Color(0xFFFFC8DD)
    val PastelRosePink = Color(0xFFFFAFCC)
    val PastelIceBlue = Color(0xFFBDE0FE)
    val PastelSkyBlue = Color(0xFFA2D2FF)
    val PastelSurfaceBase = Color(0xFFFCFEFF)

    // Primary interactive accent & high-contrast inks
    val ActionCobalt = Color(0xFF0C4BF2)
    val InkOceanNavy = Color(0xFF094366)
    val InkDeepPlum = Color(0xFF3E1839)
    val InkTwilightIndigo = Color(0xFF192859)
    val InkSlateBlue = Color(0xFF2C4969)
    val InkCardPrimary = Color(0xFF161336)
    val InkCardSecondary = Color(0xFF5D505A)
    val InkToggleCard = Color(0xFF121622)

    // Shared screen & chrome spacing
    val ScreenHorizontalPadding = 20.dp
    val CompactHeightBreakpoint = 560.dp

    // Bottom bar geometry & colors (Steps 2–5)
    val BottomBarHorizontalPadding = 20.dp
    val BottomBarVerticalPadding = 14.dp
    val BottomBarHeight = 84.dp
    val BottomBarWaveHeight = 5.dp
    val BottomBarWaveCount = 11
    val BottomBarSlotClearance = 12.dp
    val ContentBottomClearance = 108.dp
    val BottomBarOverlayClearance = 96.dp
    val BottomBarShadowElevation = 8.dp
    val BottomBarShadowTint = InkCardPrimary.copy(alpha = 0.34f)

    // Bottom-to-top backdrop depth scrim tints
    val BackdropDepthWelcome = lerp(PastelLavender, InkTwilightIndigo, 0.30f)
    val BackdropDepthHighlights = lerp(PastelRosePink, InkDeepPlum, 0.36f)
    val BackdropDepthBlockAds = lerp(PastelSkyBlue, InkOceanNavy, 0.42f)
    val BackdropDepthSetDefault = lerp(PastelRosePink, InkDeepPlum, 0.28f)

    val BottomBarContainerColors = listOf(
        lerp(PastelSurfaceBase, PastelLavender, 0.34f), // Step 2: Soft pearl-lavender over #FFC8DD
        lerp(PastelSurfaceBase, PastelSkyBlue, 0.34f), // Step 3: Soft airy sky over #CDB4DB & bezel
        lerp(PastelSurfaceBase, PastelIceBlue, 0.38f), // Step 4: Soft misty ice-blue over #FFAFCC & bezel
        lerp(PastelSurfaceBase, PastelRosePink, 0.34f), // Step 5: Soft blush-rose over crisp white fade
    )

    val StepIndicatorColors = listOf(
        InkDeepPlum,
        InkOceanNavy,
        InkTwilightIndigo,
        ActionCobalt,
    )

    // Step 1: Welcome
    val WelcomeEmblemTopOffset = 48.dp
    val WelcomeEmblemCanvasSize = 160.dp
    val WelcomeEmblemLayoutWidth = 96.dp
    val WelcomeEmblemLayoutHeight = 56.dp
    val WelcomeButtonBottomPadding = 32.dp
    val WelcomeCompactSpacing = 24.dp

    // Step 2: Highlights
    val HighlightsHeadlineGap = 36.dp
    val HighlightsCompactSpacing = 28.dp
    val HighlightCardContainer = lerp(PastelSurfaceBase, PastelBlushPink, 0.16f)
    val HighlightCardBorder = lerp(PastelSurfaceBase, PastelLavender, 0.34f)
    val HighlightCardContentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    val HighlightCardOuterCorner = CornerSize(24.dp)
    val HighlightBadgeSize = 40.dp
    val HighlightBadgeIconSize = 20.dp
    val BadgePrivacyRose = Color(0xFFC8376B)
    val BadgeExtensionsPlum = Color(0xFF7E4499)
    val BadgeBangsCobalt = ActionCobalt
    val BadgeNavigateCerulean = Color(0xFF0B69A3)

    // Steps 3 & 4: Phone showcase framing
    const val HEADER_WEIGHT = 0.22f
    const val PHONE_FRAME_WEIGHT = 0.78f
    val PhoneFrameHorizontalInset = 12.dp
    val PhoneFrameOuterCorner = 48.dp
    val PhoneFrameBezelPadding = 10.dp
    val PhoneFrameInnerCorner = 38.dp
    val PhoneFrameBezelBorderColor = Color.White.copy(alpha = 0.95f)
    val PhoneFrameHardwareButtonColor = Color.White.copy(alpha = 0.88f)
    val PhoneFrameDarkInk = Color(0xFF151824)

    // Step 3: !Bangs Showcase
    val Step3KeyboardHeight = 120.dp
    val Step3CompactKeyboardHeight = 108.dp
    val Step3KeyboardBackground = Color(0xFFFEF7FF)
    val Step3SheetOuterMargin = 6.dp
    val Step3SheetInnerPadding = 8.dp
    val Step3SheetHeaderBodyGap = 6.dp
    val Step3SheetCornerRadius = 30.dp
    val Step3SheetListTopCorner = 16.dp
    val Step3SheetListBottomCorner = 22.dp
    val TryItArrowStartColor = Color(0xFF7A5AF8)
    val TryItArrowMidColor = Color(0xFFC04EE3)
    val TryItArrowEndColor = Color(0xFFFF3B8D)
    val LoadingCurtainMidTop = Color(0xFF5A52D5)
    val LoadingCurtainMidBottom = Color(0xFF3E35A8)
    val LoadingCurtainEdge = Color(0xFF7D53C9)

    // Step 4: Block Ads
    val BlockAdsCardHorizontalMargin = 16.dp
    val BlockAdsCardBottomClearance = 116.dp
    val BlockAdsCardCornerRadius = 20.dp
    val BlockAdsScrimHeight = 256.dp
    val ToggleCardContainer = lerp(PastelSurfaceBase, PastelIceBlue, 0.22f)
    val ToggleCardBorder = lerp(PastelSurfaceBase, PastelIceBlue, 0.56f)
    val ToggleCardUncheckedThumb = Color(0xFF546482)
    val ToggleCardUncheckedTrack = Color(0xFFDCE6F2)
    val ToggleCardScrimTopMid = lerp(PastelSurfaceBase, PastelIceBlue, 0.45f).copy(alpha = 0.38f)
    val ToggleCardScrimMid = lerp(PastelIceBlue, PastelSkyBlue, 0.35f).copy(alpha = 0.78f)
    val ToggleCardScrimBottom = lerp(PastelSkyBlue, InkOceanNavy, 0.14f).copy(alpha = 0.96f)

    // Step 5: Set Default
    val SetDefaultAppIconSize = 164.dp
    val SetDefaultAppIconShape = RoundedCornerShape(34.dp)
    val SetDefaultAppIconShadowElevation = 12.dp
    val SetDefaultAppIconShadowTint = InkOceanNavy.copy(alpha = 0.28f)
    const val SET_DEFAULT_APP_ICON_TILT_DEGREES = 6f
    val SetDefaultIconToTitleGap = 52.dp
    val SetDefaultTitleToSubtitleGap = 22.dp
    val SetDefaultSubtitleMaxWidth = 316.dp
}
