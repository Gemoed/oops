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
package com.common.oops.core.designsystem

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import com.common.oops.core.designsystem.theme.DarkAndroidColorScheme
import com.common.oops.core.designsystem.theme.DarkDefaultColorScheme
import com.common.oops.core.designsystem.theme.LightAndroidColorScheme
import com.common.oops.core.designsystem.theme.LightDefaultColorScheme
import com.common.oops.core.designsystem.theme.LocalOopsStandardMotionScheme
import com.common.oops.core.designsystem.theme.OopsExpressiveMotionScheme
import com.common.oops.core.designsystem.theme.OopsOnboardingTheme
import com.common.oops.core.designsystem.theme.OopsReducedMotionScheme
import com.common.oops.core.designsystem.theme.OopsStandardMotionScheme
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.OopsThemeDefaults
import com.common.oops.core.designsystem.theme.bodyFontFamily
import com.common.oops.core.designsystem.theme.displayFontFamily
import com.common.oops.core.designsystem.theme.onboardingDisplayFontFamily
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ThemeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun darkThemeFalse_androidThemeFalse_usesLightDefaultColorScheme() {
        composeTestRule.setContent {
            OopsTheme(darkTheme = false, androidTheme = false) {
                assertColorSchemesEqual(LightDefaultColorScheme, MaterialTheme.colorScheme)
            }
        }
    }

    @Test
    fun darkThemeTrue_androidThemeFalse_usesDarkDefaultColorScheme() {
        composeTestRule.setContent {
            OopsTheme(darkTheme = true, androidTheme = false) {
                assertColorSchemesEqual(DarkDefaultColorScheme, MaterialTheme.colorScheme)
            }
        }
    }

    @Test
    fun darkThemeFalse_androidThemeTrue_usesLightAndroidColorScheme() {
        composeTestRule.setContent {
            OopsTheme(darkTheme = false, androidTheme = true) {
                assertColorSchemesEqual(LightAndroidColorScheme, MaterialTheme.colorScheme)
            }
        }
    }

    @Test
    fun darkThemeTrue_androidThemeTrue_usesDarkAndroidColorScheme() {
        composeTestRule.setContent {
            OopsTheme(darkTheme = true, androidTheme = true) {
                assertColorSchemesEqual(DarkAndroidColorScheme, MaterialTheme.colorScheme)
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Test
    fun oopsTheme_usesDisplayAndBodyFontFamilies() {
        composeTestRule.setContent {
            OopsTheme {
                val typography = MaterialTheme.typography
                assertEquals(displayFontFamily, typography.displayLarge.fontFamily)
                assertEquals(displayFontFamily, typography.displayMedium.fontFamily)
                assertEquals(displayFontFamily, typography.displaySmall.fontFamily)
                assertEquals(displayFontFamily, typography.displayLargeEmphasized.fontFamily)
                assertEquals(displayFontFamily, typography.displayMediumEmphasized.fontFamily)
                assertEquals(displayFontFamily, typography.displaySmallEmphasized.fontFamily)
                assertEquals(displayFontFamily, typography.headlineLarge.fontFamily)
                assertEquals(displayFontFamily, typography.headlineMedium.fontFamily)
                assertEquals(displayFontFamily, typography.headlineSmall.fontFamily)
                assertEquals(displayFontFamily, typography.headlineLargeEmphasized.fontFamily)
                assertEquals(displayFontFamily, typography.headlineMediumEmphasized.fontFamily)
                assertEquals(displayFontFamily, typography.headlineSmallEmphasized.fontFamily)
                assertEquals(bodyFontFamily, typography.titleLarge.fontFamily)
                assertEquals(bodyFontFamily, typography.titleLargeEmphasized.fontFamily)
                assertEquals(bodyFontFamily, typography.titleMedium.fontFamily)
                assertEquals(bodyFontFamily, typography.titleMediumEmphasized.fontFamily)
                assertEquals(bodyFontFamily, typography.titleSmall.fontFamily)
                assertEquals(bodyFontFamily, typography.bodyLarge.fontFamily)
                assertEquals(bodyFontFamily, typography.bodyMedium.fontFamily)
                assertEquals(bodyFontFamily, typography.bodySmall.fontFamily)
                assertEquals(bodyFontFamily, typography.labelLarge.fontFamily)
                assertEquals(bodyFontFamily, typography.labelMedium.fontFamily)
                assertEquals(bodyFontFamily, typography.labelSmall.fontFamily)
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Test
    fun oopsOnboardingTheme_usesInstrumentSerifDisplayAndBodyFontFamilies() {
        composeTestRule.setContent {
            OopsTheme {
                OopsOnboardingTheme {
                    val typography = MaterialTheme.typography
                    assertEquals(onboardingDisplayFontFamily, typography.displayLarge.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.displayMedium.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.displaySmall.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.displayLargeEmphasized.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.displayMediumEmphasized.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.displaySmallEmphasized.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.headlineLarge.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.headlineMedium.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.headlineSmall.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.headlineLargeEmphasized.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.headlineMediumEmphasized.fontFamily)
                    assertEquals(onboardingDisplayFontFamily, typography.headlineSmallEmphasized.fontFamily)
                    assertEquals(bodyFontFamily, typography.titleLarge.fontFamily)
                    assertEquals(bodyFontFamily, typography.bodyLarge.fontFamily)
                    assertEquals(bodyFontFamily, typography.labelSmall.fontFamily)
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Test
    fun oopsTheme_providesExpressiveAndStandardMotionSchemes() {
        composeTestRule.setContent {
            OopsTheme(reducedMotionOverride = false) {
                assertEquals(OopsExpressiveMotionScheme, MaterialTheme.motionScheme)
                assertEquals(OopsStandardMotionScheme, LocalOopsStandardMotionScheme.current)
                assertEquals(OopsStandardMotionScheme, OopsThemeDefaults.standardMotionScheme)
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Test
    fun oopsOnboardingTheme_preservesActiveMotionScheme() {
        composeTestRule.setContent {
            OopsTheme(reducedMotionOverride = false) {
                OopsOnboardingTheme {
                    assertEquals(OopsExpressiveMotionScheme, MaterialTheme.motionScheme)
                    assertEquals(OopsStandardMotionScheme, LocalOopsStandardMotionScheme.current)
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Test
    fun oopsTheme_reducedMotionOverrideSwitchesToReducedMotionScheme() {
        composeTestRule.setContent {
            OopsTheme(reducedMotionOverride = true) {
                assertEquals(OopsReducedMotionScheme, MaterialTheme.motionScheme)
                assertEquals(OopsReducedMotionScheme, LocalOopsStandardMotionScheme.current)
                OopsOnboardingTheme {
                    assertEquals(OopsReducedMotionScheme, MaterialTheme.motionScheme)
                }
            }
        }
    }

    @Composable
    private fun assertColorSchemesEqual(
        expected: androidx.compose.material3.ColorScheme,
        actual: androidx.compose.material3.ColorScheme,
    ) {
        assertEquals(expected.primary, actual.primary)
        assertEquals(expected.secondary, actual.secondary)
        assertEquals(expected.tertiary, actual.tertiary)
        assertEquals(expected.background, actual.background)
        assertEquals(expected.surface, actual.surface)
    }
}
