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
package com.common.lore.core.designsystem.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.common.lore.core.designsystem.R

private val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

internal val bodyFontFamily = FontFamily(
    Font(
        googleFont = GoogleFont("Geist"),
        fontProvider = provider,
    ),
)

internal val displayFontFamily = FontFamily(
    Font(
        googleFont = GoogleFont("TikTok Sans"),
        fontProvider = provider,
    ),
)

// Default Material 3 typography values
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val baseline = Typography()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal val LoreTypography = Typography(
    displayLarge = baseline.displayLarge.copy(fontFamily = displayFontFamily),
    displayMedium = baseline.displayMedium.copy(fontFamily = displayFontFamily),
    displaySmall = baseline.displaySmall.copy(fontFamily = displayFontFamily),
    headlineLarge = baseline.headlineLarge.copy(fontFamily = displayFontFamily),
    headlineMedium = baseline.headlineMedium.copy(fontFamily = displayFontFamily),
    headlineSmall = baseline.headlineSmall.copy(fontFamily = displayFontFamily),
    titleLarge = baseline.titleLarge.copy(fontFamily = bodyFontFamily),
    titleMedium = baseline.titleMedium.copy(fontFamily = bodyFontFamily),
    titleSmall = baseline.titleSmall.copy(fontFamily = bodyFontFamily),
    bodyLarge = baseline.bodyLarge.copy(fontFamily = bodyFontFamily),
    bodyMedium = baseline.bodyMedium.copy(fontFamily = bodyFontFamily),
    bodySmall = baseline.bodySmall.copy(fontFamily = bodyFontFamily),
    labelLarge = baseline.labelLarge.copy(fontFamily = bodyFontFamily),
    labelMedium = baseline.labelMedium.copy(fontFamily = bodyFontFamily),
    labelSmall = baseline.labelSmall.copy(fontFamily = bodyFontFamily),
    displayLargeEmphasized = baseline.displayLargeEmphasized.copy(fontFamily = displayFontFamily),
    displayMediumEmphasized = baseline.displayMediumEmphasized.copy(fontFamily = displayFontFamily),
    displaySmallEmphasized = baseline.displaySmallEmphasized.copy(fontFamily = displayFontFamily),
    headlineLargeEmphasized = baseline.headlineLargeEmphasized.copy(fontFamily = displayFontFamily),
    headlineMediumEmphasized = baseline.headlineMediumEmphasized.copy(fontFamily = displayFontFamily),
    headlineSmallEmphasized = baseline.headlineSmallEmphasized.copy(fontFamily = displayFontFamily),
    titleLargeEmphasized = baseline.titleLargeEmphasized.copy(fontFamily = bodyFontFamily),
    titleMediumEmphasized = baseline.titleMediumEmphasized.copy(fontFamily = bodyFontFamily),
    titleSmallEmphasized = baseline.titleSmallEmphasized.copy(fontFamily = bodyFontFamily),
    bodyLargeEmphasized = baseline.bodyLargeEmphasized.copy(fontFamily = bodyFontFamily),
    bodyMediumEmphasized = baseline.bodyMediumEmphasized.copy(fontFamily = bodyFontFamily),
    bodySmallEmphasized = baseline.bodySmallEmphasized.copy(fontFamily = bodyFontFamily),
    labelLargeEmphasized = baseline.labelLargeEmphasized.copy(fontFamily = bodyFontFamily),
    labelMediumEmphasized = baseline.labelMediumEmphasized.copy(fontFamily = bodyFontFamily),
    labelSmallEmphasized = baseline.labelSmallEmphasized.copy(fontFamily = bodyFontFamily),
)
