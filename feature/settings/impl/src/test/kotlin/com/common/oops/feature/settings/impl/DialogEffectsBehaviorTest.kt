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
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.feature.settings.impl.components.AddSearchEngineDialog
import com.common.oops.feature.settings.impl.search.CustomSearchUrlError
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DialogEffectsBehaviorTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun addSearchEngineDialog_usesLatestClearErrorsCallbackForBothFields() {
        val context = RuntimeEnvironment.getApplication()
        var firstCallbackCount = 0
        var secondCallbackCount = 0
        var activeCallback by mutableStateOf({ firstCallbackCount++ })

        composeTestRule.setContent {
            OopsTheme {
                AddSearchEngineDialog(
                    nameError = true,
                    urlError = CustomSearchUrlError.BLANK_OR_MALFORMED,
                    onConfirmAdd = { _, _ -> },
                    onDismiss = {},
                    onClearErrors = { activeCallback() },
                )
            }
        }

        // Update callback across recomposition before editing either field.
        activeCallback = { secondCallbackCount++ }
        composeTestRule.waitForIdle()

        val nameLabel = context.getString(R.string.feature_settings_impl_add_search_engine_name_label)
        val urlLabel = context.getString(R.string.feature_settings_impl_add_search_engine_url_label)

        composeTestRule.onNodeWithText(nameLabel).performTextInput("Kagi")
        composeTestRule.waitForIdle()
        assertThat(firstCallbackCount).isEqualTo(0)
        assertThat(secondCallbackCount).isEqualTo(1)

        composeTestRule.onNodeWithText(urlLabel).performTextInput("https://kagi.com/search?q=%s")
        composeTestRule.waitForIdle()
        assertThat(firstCallbackCount).isEqualTo(0)
        assertThat(secondCallbackCount).isEqualTo(2)
    }
}
