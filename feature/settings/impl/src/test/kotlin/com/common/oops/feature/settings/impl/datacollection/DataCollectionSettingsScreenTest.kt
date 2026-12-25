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
package com.common.oops.feature.settings.impl.datacollection

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.feature.settings.impl.R
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DataCollectionSettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun usageAndTechnicalDataToggleReflectsStateAndFiresCallback() {
        val context = RuntimeEnvironment.getApplication()
        var state by mutableStateOf(DataCollectionSettingsUiState(sharingEnabled = true))
        val toggles = mutableListOf<Boolean>()

        composeTestRule.setContent {
            OopsTheme {
                DataCollectionSettingsScreen(
                    uiState = state,
                    onNavigateBack = {},
                    onSharingEnabledChanged = { enabled ->
                        toggles += enabled
                        state = state.copy(sharingEnabled = enabled)
                    },
                    onOpenTermsAndPrivacy = {},
                )
            }
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_data_collection_usage_data_title),
        ).assertExists()
        composeTestRule.onNode(isToggleable()).assertIsOn().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isToggleable()).assertIsOff()
        assertThat(toggles).containsExactly(false)

        composeTestRule.onNode(isToggleable()).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isToggleable()).assertIsOn()
        assertThat(toggles).containsExactly(false, true).inOrder()
    }

    @Test
    fun privacyLinkInvokesConfiguredOpenCallback() {
        val context = RuntimeEnvironment.getApplication()
        var opened = 0

        composeTestRule.setContent {
            OopsTheme {
                DataCollectionSettingsScreen(
                    uiState = DataCollectionSettingsUiState(sharingEnabled = true),
                    onNavigateBack = {},
                    onOpenTermsAndPrivacy = { opened += 1 },
                )
            }
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_data_collection_privacy_link_title),
        ).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertThat(opened).isEqualTo(1)
    }
}
