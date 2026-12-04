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
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.model.browser.LanguageModelInfo
import com.common.lore.core.model.browser.LanguageModelStatus
import com.common.lore.core.model.browser.TranslationLanguage
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.feature.settings.impl.privacy.ClearBrowsingDataSettingsScreen
import com.common.lore.feature.settings.impl.privacy.ClearBrowsingDataUiState
import com.common.lore.feature.settings.impl.websites.TranslationLanguagesScreen
import com.common.lore.feature.settings.impl.websites.TranslationSettingsUiState
import com.common.lore.feature.settings.impl.websites.WebsitesSettingsScreen
import com.common.lore.feature.settings.impl.websites.WebsitesSlice
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class DynamicListIsolationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun clearBrowsingData_togglingSingleCategory_updatesOnlyThatCategoryAndDeleteButtonState() {
        val context = RuntimeEnvironment.getApplication()
        var confirmedCategories: Set<BrowsingDataCategory>? = null

        composeTestRule.setContent {
            LoreTheme {
                ClearBrowsingDataSettingsScreen(
                    uiState = ClearBrowsingDataUiState(openTabCount = 3, historyCount = 12),
                    onNavigateBack = {},
                    onOpenClearDataDialog = {},
                    onDismissClearDataDialog = {},
                    onConfirmClearData = { confirmedCategories = it },
                )
            }
        }

        val openTabsLabel = context.getString(R.string.feature_settings_impl_clear_open_tabs)
        val historyLabel = context.getString(R.string.feature_settings_impl_clear_history)
        val cookiesLabel = context.getString(R.string.feature_settings_impl_clear_cookies)
        val cacheLabel = context.getString(R.string.feature_settings_impl_clear_cache)
        val permissionsLabel = context.getString(R.string.feature_settings_impl_clear_site_permissions)
        val deleteAction = context.getString(R.string.feature_settings_impl_delete_data_action)

        composeTestRule.onNodeWithText(cacheLabel).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isToggleable() and hasText(openTabsLabel, substring = true)).assertIsOn()
        composeTestRule.onNode(isToggleable() and hasText(historyLabel, substring = true)).assertIsOn()
        composeTestRule.onNode(isToggleable() and hasText(cookiesLabel, substring = true)).assertIsOn()
        composeTestRule.onNode(isToggleable() and hasText(cacheLabel, substring = true)).assertIsOff()
        composeTestRule.onNode(isToggleable() and hasText(permissionsLabel, substring = true)).assertIsOn()
        composeTestRule.onNodeWithText(deleteAction).assertIsEnabled()

        // Uncheck remaining categories; delete button disables once none are selected.
        composeTestRule.onNodeWithText(openTabsLabel).performClick()
        composeTestRule.onNodeWithText(historyLabel).performClick()
        composeTestRule.onNodeWithText(cookiesLabel).performClick()
        composeTestRule.onNodeWithText(permissionsLabel).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(deleteAction).assertIsNotEnabled()

        // Re-check a single category; delete button re-enables.
        composeTestRule.onNodeWithText(cacheLabel).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(deleteAction).assertIsEnabled()
        assertThat(confirmedCategories).isNull()
    }

    @Test
    fun translationLanguages_busyStateUpdate_onlyChangesTargetLanguageActionAndFormatsSizes() {
        val context = RuntimeEnvironment.getApplication()
        val spanish = LanguageModelInfo(
            language = TranslationLanguage("es", "Spanish"),
            status = LanguageModelStatus.NOT_DOWNLOADED,
            sizeBytes = 28_500_000L,
        )
        val french = LanguageModelInfo(
            language = TranslationLanguage("fr", "French"),
            status = LanguageModelStatus.DOWNLOADED,
            sizeBytes = 512 * 1024L,
        )
        val models = listOf(spanish, french)
        var uiState by mutableStateOf(
            TranslationSettingsUiState(
                isEngineLoading = false,
                isSupported = true,
                languageModels = models,
                busyLanguageCodes = emptySet(),
            ),
        )

        composeTestRule.setContent {
            LoreTheme {
                TranslationLanguagesScreen(
                    uiState = uiState,
                    onNavigateBack = {},
                    onManageLanguageModel = { _, _ -> },
                )
            }
        }

        val downloadDesc = context.getString(R.string.feature_settings_impl_translations_download_action)
        val deleteDesc = context.getString(R.string.feature_settings_impl_translations_delete_action)
        val downloadedPrefix = context.getString(R.string.feature_settings_impl_translations_downloaded)

        composeTestRule.onNodeWithText("27.2 MB").assertExists()
        composeTestRule.onNodeWithText("$downloadedPrefix • 512 KB").assertExists()
        composeTestRule.onNodeWithContentDescription(downloadDesc).assertExists()
        composeTestRule.onNodeWithContentDescription(deleteDesc).assertExists()

        // Mark only Spanish as busy; French delete button stays visible while Spanish download icon is replaced.
        uiState = uiState.copy(busyLanguageCodes = setOf("es"))
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasContentDescription(downloadDesc)).assertDoesNotExist()
        composeTestRule.onNode(hasContentDescription(deleteDesc)).assertExists()
    }

    @Test
    fun websitesSettings_narrowedScalarFlags_controlTranslationAvailabilityAndOfferSwitch() {
        val context = RuntimeEnvironment.getApplication()
        var offerPopup by mutableStateOf(false)
        var isSupported by mutableStateOf(true)
        var toggleCalls = 0

        composeTestRule.setContent {
            LoreTheme {
                WebsitesSettingsScreen(
                    slice = WebsitesSlice(),
                    isTranslationEngineLoading = false,
                    isTranslationSupported = isSupported,
                    offerTranslationPopupEnabled = offerPopup,
                    onNavigateBack = {},
                    onToggleOfferTranslation = { enabled ->
                        toggleCalls++
                        offerPopup = enabled
                    },
                )
            }
        }

        val offerTitle = context.getString(R.string.feature_settings_impl_translations_offer_popup)
        val unsupportedText = context.getString(R.string.feature_settings_impl_translations_unsupported)

        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText(offerTitle))
        composeTestRule.onNode(isToggleable()).assertIsOff()
        composeTestRule.onNodeWithText(offerTitle).performClick()
        composeTestRule.waitForIdle()
        assertThat(toggleCalls).isEqualTo(1)
        composeTestRule.onNode(isToggleable()).assertIsOn()
        composeTestRule.onNode(hasText(unsupportedText)).assertDoesNotExist()

        isSupported = false
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText(unsupportedText))
        composeTestRule.onNodeWithText(unsupportedText).assertExists()
    }
}
