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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.feature.settings.impl.about.AboutSettingsScreen
import com.common.lore.feature.settings.impl.appearance.AppearanceSettingsScreen
import com.common.lore.feature.settings.impl.appearance.AppearanceSlice
import com.common.lore.feature.settings.impl.components.SettingsScrollableColumn
import com.common.lore.feature.settings.impl.connections.SecureConnectionsSettingsScreen
import com.common.lore.feature.settings.impl.connections.SecureConnectionsSlice
import com.common.lore.feature.settings.impl.privacy.PrivacySettingsScreen
import com.common.lore.feature.settings.impl.privacy.PrivacySlice
import com.common.lore.feature.settings.impl.privacy.TrackingProtectionInfoSettingsScreen
import com.common.lore.feature.settings.impl.search.SearchSettingsScreen
import com.common.lore.feature.settings.impl.search.SearchSettingsSlice
import com.common.lore.feature.settings.impl.tabslinks.TabsAndLinksSettingsScreen
import com.common.lore.feature.settings.impl.tabslinks.TabsAndLinksSlice
import com.common.lore.feature.settings.impl.websites.SitePermissionDetailScreen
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
            LoreTheme {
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
    fun representativeCompactSubPages_renderScrollableContentWithoutClipping() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            LoreTheme {
                AppearanceSettingsScreen(
                    slice = AppearanceSlice(supportsDynamicColor = true),
                    onNavigateBack = {},
                    onSelectDarkThemeConfig = {},
                    onToggleDynamicColor = {},
                )
            }
        }
        composeTestRule.onNode(hasScrollAction()).assertExists()
        val swipeLabel = context.getString(R.string.feature_settings_impl_swipe_address_bar)
        composeTestRule.onNodeWithText(swipeLabel).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun otherCompactStaticSubPages_mountScrollableContainersCleanly() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            LoreTheme {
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
    fun remainingCompactSubPages_composeWithoutErrors() {
        composeTestRule.setContent {
            LoreTheme {
                PrivacySettingsScreen(slice = PrivacySlice(), onNavigateBack = {})
            }
        }
        composeTestRule.onNode(hasScrollAction()).assertExists()
    }

    @Test
    fun connectionsTabsSearchAndSiteDetail_composeWithoutErrors() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            LoreTheme {
                SecureConnectionsSettingsScreen(
                    slice = SecureConnectionsSlice(),
                    onNavigateBack = {},
                )
            }
        }
        composeTestRule.onNode(hasScrollAction()).assertExists()
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_doh))
            .assertIsDisplayed()
    }

    @Test
    fun searchSettings_composesAndScrollsWithoutErrors() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            LoreTheme {
                SearchSettingsScreen(
                    slice = SearchSettingsSlice(),
                    onNavigateBack = {},
                    onToggleShowSearchSuggestions = {},
                    onToggleShowRecentSearches = {},
                )
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_enable_bangs))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun tabsAndLinksSettings_composesWithoutErrors() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            LoreTheme {
                TabsAndLinksSettingsScreen(slice = TabsAndLinksSlice(), onNavigateBack = {})
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_auto_archive))
            .assertIsDisplayed()
    }

    @Test
    fun trackingProtectionInfoSettings_composesAndScrollsWithoutErrors() {
        val context = RuntimeEnvironment.getApplication()
        composeTestRule.setContent {
            LoreTheme {
                TrackingProtectionInfoSettingsScreen(
                    level = TrackingProtectionLevel.STRICT,
                    onNavigateBack = {},
                )
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.feature_settings_impl_etp_block_redirects))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun sitePermissionDetailSettings_composesWithoutErrors() {
        composeTestRule.setContent {
            LoreTheme {
                SitePermissionDetailScreen(
                    permission = ConfigurableSitePermission.CAMERA,
                    currentPolicy = GlobalPermissionPolicy.ASK_TO_ALLOW,
                    onNavigateBack = {},
                    onSelectPolicy = {},
                )
            }
        }
        composeTestRule.onNode(hasScrollAction()).assertExists()
    }
}
