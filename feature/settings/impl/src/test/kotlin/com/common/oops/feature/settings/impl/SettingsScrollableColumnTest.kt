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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.feature.settings.impl.about.AboutSettingsScreen
import com.common.oops.feature.settings.impl.appearance.AppearanceSettingsScreen
import com.common.oops.feature.settings.impl.appearance.AppearanceSlice
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.datastorage.DataAndStorageSettingsScreen
import com.common.oops.feature.settings.impl.datastorage.DataAndStorageSlice
import com.common.oops.feature.settings.impl.gestures.GesturesSettingsScreen
import com.common.oops.feature.settings.impl.gestures.GesturesSlice
import com.common.oops.feature.settings.impl.privacy.PrivacySettingsScreen
import com.common.oops.feature.settings.impl.privacy.PrivacySlice
import com.common.oops.feature.settings.impl.root.SettingsRootUiState
import com.common.oops.feature.settings.impl.root.SettingsScreen
import com.common.oops.feature.settings.impl.search.SearchSettingsScreen
import com.common.oops.feature.settings.impl.search.SearchSettingsSlice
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
class SettingsScrollableColumnTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun settingsScrollableColumn_exposesScrollActionAndBottomClearance() {
        composeTestRule.setContent {
            OopsTheme {
                SettingsScrollableColumn(
                    padding = PaddingValues(top = 64.dp),
                    modifier = Modifier.testTag("scrollable-column"),
                ) {
                    repeat(25) { index ->
                        Text(text = "Item $index")
                    }
                }
            }
        }

        val scrollNode = composeTestRule.onNode(hasScrollAction())
        scrollNode.assertExists()
        composeTestRule.onNodeWithTag("scrollable-column").assertExists()
        composeTestRule.onNodeWithText("Item 24").performScrollTo().assertIsDisplayed()
        scrollNode.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -200f) }
        composeTestRule.waitForIdle()
        assertThat(composeTestRule.onNodeWithText("Item 0")).isNotNull()
    }

    @Test
    fun rootSettings_exposesUniformCategoryHubs() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            OopsTheme {
                SettingsScreen(
                    uiState = SettingsRootUiState(isDefaultBrowser = true, supportsDynamicColor = true),
                    onNavigateTo = {},
                    onNavigateBack = {},
                    onRequestDefaultBrowser = {},
                )
            }
        }
        val lazyList = composeTestRule.onNode(hasScrollToKeyAction())
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_root_search_title))
            .assertIsDisplayed()
        lazyList.performScrollToKey("group-browsing")
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_root_gestures_title))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_root_tabs_title))
            .performScrollTo()
            .assertIsDisplayed()
        lazyList.performScrollToKey("group-privacy-data")
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_root_privacy_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_root_data_storage_title))
            .performScrollTo()
            .assertIsDisplayed()
        lazyList.performScrollToKey("group-about")
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_help_and_settings))
            .assertIsDisplayed()
    }

    @Test
    fun appearanceAndGesturesSettings_areCleanlySeparated() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            OopsTheme {
                AppearanceSettingsScreen(
                    slice = AppearanceSlice(supportsDynamicColor = true),
                    onNavigateBack = {},
                    onSelectDarkThemeConfig = {},
                    onToggleDynamicColor = {},
                )
            }
        }
        composeTestRule.onNode(hasScrollAction()).assertExists()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_global_site_settings_force_dark_title),
        ).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_swipe_address_bar),
        ).assertDoesNotExist()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_delete_downloads_title),
        ).assertDoesNotExist()
        composeTestRule.onNode(hasText("app icon", substring = true, ignoreCase = true))
            .assertDoesNotExist()
    }

    @Test
    fun gesturesSettings_showsGestureAndToolbarToggles() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            OopsTheme {
                GesturesSettingsScreen(
                    slice = GesturesSlice(),
                    onNavigateBack = {},
                )
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_pull_to_refresh))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_scroll_to_hide_toolbar))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_swipe_address_bar))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun aboutSettings_mountsScrollableContainerCleanly() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            OopsTheme {
                AboutSettingsScreen(
                    versionLabel = "1.0.0 (1)",
                    onNavigateBack = {},
                    onContactTeam = {},
                    onOpenTermsAndPrivacy = {},
                    onOpenLicenses = {},
                )
            }
        }
        composeTestRule.onNode(hasScrollAction()).assertExists()
        val appInfoTitle = context.getString(R.string.feature_settings_impl_help_app_info)
        composeTestRule.onNodeWithText(appInfoTitle).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun privacyAndSecuritySettings_showsAdBlockTrackingHttpsOnlyAndCookieToggle() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            OopsTheme {
                PrivacySettingsScreen(slice = PrivacySlice(), onNavigateBack = {})
            }
        }
        composeTestRule.onNode(hasScrollAction()).assertExists()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_global_site_settings_block_ads_title),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_tracking_protection),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_https_only_mode),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_cookie_banner_title),
        ).performScrollTo().assertIsDisplayed()
        composeTestRule.onNode(hasText("DNS", substring = true, ignoreCase = true))
            .assertDoesNotExist()
        composeTestRule.onNode(hasText("DoH", substring = true, ignoreCase = true))
            .assertDoesNotExist()
    }

    @Test
    fun searchAndAddressBarSettings_showsMergedControls() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            OopsTheme {
                SearchSettingsScreen(
                    slice = SearchSettingsSlice(),
                    onNavigateBack = {},
                    onToggleShowSearchSuggestions = {},
                    onToggleShowRecentSearches = {},
                )
            }
        }
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_show_clipboard_suggestions),
        ).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_enable_bangs),
        ).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_auto_open_keyboard),
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun tabsAndLinksSettings_showsInlineArchiveAndOpenLinksControls() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            OopsTheme {
                TabsAndLinksSettingsScreen(slice = TabsAndLinksSlice(), onNavigateBack = {})
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_archive_24h))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_open_links_ask))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun dataAndStorageSettings_showsClearDataAndDeleteDownloads() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            OopsTheme {
                DataAndStorageSettingsScreen(slice = DataAndStorageSlice(), onNavigateBack = {})
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_clear_browsing_data))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_delete_downloads_title))
            .assertIsDisplayed()
    }
}
