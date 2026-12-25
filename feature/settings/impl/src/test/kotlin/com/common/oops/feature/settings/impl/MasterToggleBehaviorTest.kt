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
package com.common.oops.feature.settings.impl

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.feature.settings.impl.privacy.HttpsOnlySettingsScreen
import com.common.oops.feature.settings.impl.tabslinks.TabsAndLinksSettingsScreen
import com.common.oops.feature.settings.impl.tabslinks.TabsAndLinksSlice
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
            OopsTheme {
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
        composeTestRule.onNodeWithText(privateTabsLabel).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertThat(currentMode).isEqualTo(HttpsOnlyMode.PRIVATE_TABS)

        composeTestRule.onNode(isToggleable()).performScrollTo().assertIsOn().performClick()
        composeTestRule.waitForIdle()
        assertThat(currentMode).isEqualTo(HttpsOnlyMode.OFF)
        composeTestRule.onNode(isToggleable()).assertIsOff()

        composeTestRule.onNode(isToggleable()).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertThat(currentMode).isEqualTo(HttpsOnlyMode.PRIVATE_TABS)
        composeTestRule.onNode(isToggleable()).assertIsOn()
        composeTestRule.onNode(isSelectable() and hasText(privateTabsLabel, substring = true))
            .performScrollTo()
            .assertIsSelected()
        assertThat(recordedModes).containsExactly(
            HttpsOnlyMode.PRIVATE_TABS,
            HttpsOnlyMode.OFF,
            HttpsOnlyMode.PRIVATE_TABS,
        ).inOrder()
    }

    @Test
    fun tabsAndLinks_inlineTogglesRestorePriorModes() {
        val context = RuntimeEnvironment.getApplication()
        var slice by mutableStateOf(TabsAndLinksSlice())

        composeTestRule.setContent {
            OopsTheme {
                TabsAndLinksSettingsScreen(
                    slice = slice,
                    onNavigateBack = {},
                    onSelectAutoArchiveDuration = { slice = slice.copy(autoArchiveDuration = it) },
                    onSelectOpenLinksInAppsMode = { slice = slice.copy(openLinksInAppsMode = it) },
                )
            }
        }

        val sevenDaysLabel = context.getString(R.string.feature_settings_impl_archive_7d)
        composeTestRule.onNodeWithText(sevenDaysLabel).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertThat(slice.autoArchiveDuration).isEqualTo(AutoArchiveDuration.DAYS_7)

        val archiveSwitch = composeTestRule.onAllNodes(isToggleable())[0]
        archiveSwitch.performScrollTo().assertIsOn().performClick()
        composeTestRule.waitForIdle()
        assertThat(slice.autoArchiveDuration).isEqualTo(AutoArchiveDuration.NEVER)

        archiveSwitch.performScrollTo().assertIsOff().performClick()
        composeTestRule.waitForIdle()
        assertThat(slice.autoArchiveDuration).isEqualTo(AutoArchiveDuration.DAYS_7)
        composeTestRule.onNode(isSelectable() and hasText(sevenDaysLabel, substring = true))
            .performScrollTo()
            .assertIsSelected()

        val alwaysLabel = context.getString(R.string.feature_settings_impl_open_links_always)
        composeTestRule.onNodeWithText(alwaysLabel).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertThat(slice.openLinksInAppsMode).isEqualTo(OpenLinksInAppsMode.ALWAYS)

        val openLinksSwitch = composeTestRule.onAllNodes(isToggleable())[1]
        openLinksSwitch.performScrollTo().assertIsOn().performClick()
        composeTestRule.waitForIdle()
        assertThat(slice.openLinksInAppsMode).isEqualTo(OpenLinksInAppsMode.NEVER)

        openLinksSwitch.performScrollTo().assertIsOff().performClick()
        composeTestRule.waitForIdle()
        assertThat(slice.openLinksInAppsMode).isEqualTo(OpenLinksInAppsMode.ALWAYS)
        composeTestRule.onNode(isSelectable() and hasText(alwaysLabel, substring = true))
            .performScrollTo()
            .assertIsSelected()
    }
}
