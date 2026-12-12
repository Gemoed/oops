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
package com.common.oops.feature.settings.impl.components

import androidx.compose.ui.graphics.Color
import com.common.oops.feature.settings.impl.SettingsBadgeSeeds
import com.google.common.truth.Truth.assertThat
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import org.junit.Test

class SettingsBadgeColorCacheTest {

    @Test
    fun prewarmAndLookup_returnExactMaterialKolorPalettesForLightAndDark() {
        prewarmSettingsBadgeColors()

        for (seed in SettingsBadgeSeeds.all) {
            val expectedLight = dynamicColorScheme(
                seedColor = seed,
                isDark = false,
                style = PaletteStyle.Vibrant,
            )
            val actualLight = resolveOrComputeBadgeColors(seedColor = seed, isDark = false)
            assertThat(actualLight.containerColor).isEqualTo(expectedLight.primary)
            assertThat(actualLight.contentColor).isEqualTo(expectedLight.onPrimary)

            val expectedDark = dynamicColorScheme(
                seedColor = seed,
                isDark = true,
                style = PaletteStyle.Vibrant,
            )
            val actualDark = resolveOrComputeBadgeColors(seedColor = seed, isDark = true)
            assertThat(actualDark.containerColor).isEqualTo(expectedDark.primary)
            assertThat(actualDark.contentColor).isEqualTo(expectedDark.onPrimary)
        }
    }

    @Test
    fun unprewarmedSeedColor_computesAndCachesLightAndDarkPalettes() {
        val customSeed = Color(0xFFAB1234)
        val expectedLight = dynamicColorScheme(
            seedColor = customSeed,
            isDark = false,
            style = PaletteStyle.Vibrant,
        )
        val firstLookup = resolveOrComputeBadgeColors(seedColor = customSeed, isDark = false)
        val secondLookup = resolveOrComputeBadgeColors(seedColor = customSeed, isDark = false)

        assertThat(firstLookup.containerColor).isEqualTo(expectedLight.primary)
        assertThat(firstLookup.contentColor).isEqualTo(expectedLight.onPrimary)
        assertThat(secondLookup).isSameInstanceAs(firstLookup)
    }
}
