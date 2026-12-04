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
package com.common.lore.feature.settings.impl

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.HttpsOnlyMode
import com.common.lore.core.model.data.OpenLinksInAppsMode
import com.common.lore.feature.settings.impl.connections.HttpsOnlySettingsScreen
import com.common.lore.feature.settings.impl.tabslinks.AutoArchiveSettingsScreen
import com.common.lore.feature.settings.impl.tabslinks.OpenLinksInAppsSettingsScreen
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MasterToggleBehaviorTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun httpsOnly_toggleOffAndBackOn_restoresPriorActiveMode() {
        val context = RuntimeEnvironment.getApplication()
        var currentMode by mutableStateOf(HttpsOnlyMode.ALL_TABS)
        val recordedModes = mutableListOf<HttpsOnlyMode>()

        composeTestRule.setContent {
            LoreTheme {
                HttpsOnlySettingsScreen(
                    currentMode = currentMode,
                    onNavigateBack = {},
                    onSelectHttpsOnlyMode = { mode ->
                        recordedModes += mode
                        currentMode = mode
                    },
                )
            }
        }

        val privateTabsLabel = context.getString(R.string.feature_settings_impl_https_only_private_tabs)
        composeTestRule.onNodeWithText(privateTabsLabel).performClick()
        composeTestRule.waitForIdle()
        assertThat(currentMode).isEqualTo(HttpsOnlyMode.PRIVATE_TABS)

        composeTestRule.onNode(isToggleable()).assertIsOn().performClick()
        composeTestRule.waitForIdle()
        assertThat(currentMode).isEqualTo(HttpsOnlyMode.OFF)
        composeTestRule.onNode(isToggleable()).assertIsOff()

        composeTestRule.onNode(isToggleable()).performClick()
        composeTestRule.waitForIdle()
        assertThat(currentMode).isEqualTo(HttpsOnlyMode.PRIVATE_TABS)
        composeTestRule.onNode(isToggleable()).assertIsOn()
        composeTestRule.onNode(isSelectable() and androidx.compose.ui.test.hasText(privateTabsLabel, substring = true))
            .assertIsSelected()
        assertThat(recordedModes).containsExactly(
            HttpsOnlyMode.PRIVATE_TABS,
            HttpsOnlyMode.OFF,
            HttpsOnlyMode.PRIVATE_TABS,
        ).inOrder()
    }

    @Test
    fun autoArchive_toggleOffAndBackOn_restoresPriorActiveDuration() {
        val context = RuntimeEnvironment.getApplication()
        var currentDuration by mutableStateOf(AutoArchiveDuration.HOURS_24)

        composeTestRule.setContent {
            LoreTheme {
                AutoArchiveSettingsScreen(
                    currentDuration = currentDuration,
                    onNavigateBack = {},
                    onSelectAutoArchiveDuration = { currentDuration = it },
                )
            }
        }

        val thirtyDaysLabel = context.getString(R.string.feature_settings_impl_archive_30d)
        composeTestRule.onNodeWithText(thirtyDaysLabel).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertThat(currentDuration).isEqualTo(AutoArchiveDuration.DAYS_30)

        composeTestRule.onNode(isToggleable()).performScrollTo().assertIsOn().performClick()
        composeTestRule.waitForIdle()
        assertThat(currentDuration).isEqualTo(AutoArchiveDuration.NEVER)

        composeTestRule.onNode(isToggleable()).performScrollTo().assertIsOff().performClick()
        composeTestRule.waitForIdle()
        assertThat(currentDuration).isEqualTo(AutoArchiveDuration.DAYS_30)
        composeTestRule.onNode(isSelectable() and androidx.compose.ui.test.hasText(thirtyDaysLabel, substring = true))
            .assertIsSelected()
    }

    @Test
    fun openLinksInApps_toggleOffAndBackOn_restoresPriorActiveMode() {
        val context = RuntimeEnvironment.getApplication()
        var currentMode by mutableStateOf(OpenLinksInAppsMode.ASK_BEFORE_OPENING)

        composeTestRule.setContent {
            LoreTheme {
                OpenLinksInAppsSettingsScreen(
                    currentMode = currentMode,
                    onNavigateBack = {},
                    onSelectMode = { currentMode = it },
                )
            }
        }

        val alwaysLabel = context.getString(R.string.feature_settings_impl_open_links_always)
        composeTestRule.onNodeWithText(alwaysLabel).performClick()
        composeTestRule.waitForIdle()
        assertThat(currentMode).isEqualTo(OpenLinksInAppsMode.ALWAYS)

        composeTestRule.onNode(isToggleable()).assertIsOn().performClick()
        composeTestRule.waitForIdle()
        assertThat(currentMode).isEqualTo(OpenLinksInAppsMode.NEVER)

        composeTestRule.onNode(isToggleable()).assertIsOff().performClick()
        composeTestRule.waitForIdle()
        assertThat(currentMode).isEqualTo(OpenLinksInAppsMode.ALWAYS)
        composeTestRule.onNode(isSelectable() and androidx.compose.ui.test.hasText(alwaysLabel, substring = true))
            .assertIsSelected()
    }
}
