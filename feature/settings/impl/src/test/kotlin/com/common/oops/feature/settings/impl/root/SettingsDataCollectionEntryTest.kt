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
package com.common.oops.feature.settings.impl.root

import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation3.runtime.NavKey
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.feature.settings.api.DataCollectionSettingsNavKey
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
class SettingsDataCollectionEntryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun searchIndexFindsDataCollectionDestination() {
        val context = RuntimeEnvironment.getApplication()
        val result = SettingsSearchIndex.search(
            query = "data collection",
            availability = SettingsAvailabilityContext(supportsDynamicColor = true),
            resolveString = { resId -> context.getString(resId) },
        )
        val items = (result as SettingsSearchUiState.Results).groups.flatMap { it.items }
        val entry = items.first { it.id == "privacy.data_collection" }
        assertThat(entry.action).isEqualTo(SettingsSearchAction.Navigate(DataCollectionSettingsNavKey))
    }

    @Test
    fun dataCollectionRootRowNavigatesToDestination() {
        val context = RuntimeEnvironment.getApplication()
        val navigated = mutableListOf<NavKey>()

        composeTestRule.setContent {
            OopsTheme {
                SettingsScreen(
                    uiState = SettingsRootUiState(
                        isDefaultBrowser = true,
                        supportsDynamicColor = false,
                    ),
                    onNavigateTo = { navigated += it },
                    onNavigateBack = {},
                    onRequestDefaultBrowser = {},
                )
            }
        }

        val title = context.getString(R.string.feature_settings_impl_data_collection_title)
        composeTestRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
        composeTestRule.onNodeWithText(title).performClick()
        composeTestRule.waitForIdle()

        assertThat(navigated).containsExactly(DataCollectionSettingsNavKey)
    }
}
