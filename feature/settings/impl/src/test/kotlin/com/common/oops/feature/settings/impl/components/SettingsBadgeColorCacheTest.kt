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

import com.common.oops.feature.settings.impl.SettingsBadgeSeeds
import com.google.common.truth.Truth.assertThat
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import org.junit.Test

class SettingsBadgeColorCacheTest {

    @Test
    fun staticBadgePairs_matchMaterialKolorVibrantPalettesForAll17Seeds() {
        assertThat(SettingsBadgeSeeds.pairs).hasSize(17)
        assertThat(SettingsBadgeSeeds.all).hasSize(17)

        for (seed in SettingsBadgeSeeds.all) {
            val expectedLight = dynamicColorScheme(
                seedColor = seed,
                isDark = false,
                style = PaletteStyle.Vibrant,
            )
            val actualLight = resolveBadgeColors(seedColor = seed, isDark = false)
            assertThat(actualLight).isNotNull()
            assertThat(actualLight!!.first).isEqualTo(expectedLight.primary)
            assertThat(actualLight.second).isEqualTo(expectedLight.onPrimary)

            val expectedDark = dynamicColorScheme(
                seedColor = seed,
                isDark = true,
                style = PaletteStyle.Vibrant,
            )
            val actualDark = resolveBadgeColors(seedColor = seed, isDark = true)
            assertThat(actualDark).isNotNull()
            assertThat(actualDark!!.first).isEqualTo(expectedDark.primary)
            assertThat(actualDark.second).isEqualTo(expectedDark.onPrimary)
        }
    }
}
