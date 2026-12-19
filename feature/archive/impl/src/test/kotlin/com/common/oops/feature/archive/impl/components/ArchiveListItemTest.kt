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
package com.common.oops.feature.archive.impl.components

import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.feature.archive.impl.R
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class ArchiveListItemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = RuntimeEnvironment.getApplication()

    private val tab = TabSummary(
        id = "archived-1",
        url = "https://example.test/article",
        title = "Archived article",
        createdAtEpochMs = 1L,
        lastAccessedAtEpochMs = 1L,
    )

    @Test
    fun rowTap_stillRestoresAndHasNoInlineDeleteAffordance() {
        var rowClickCount = 0
        composeTestRule.setContent {
            OopsTheme {
                ArchiveListItem(
                    tab = tab,
                    index = 0,
                    count = 1,
                    isSelectedProvider = { false },
                    onClick = { rowClickCount++ },
                    onLongClick = {},
                )
            }
        }

        composeTestRule.onNodeWithText(tab.title).performTouchInput { click() }
        composeTestRule.waitForIdle()

        assertThat(rowClickCount).isEqualTo(1)
        composeTestRule.onNodeWithContentDescription(
            context.getString(R.string.feature_archive_impl_delete),
        ).assertDoesNotExist()
    }

    @Test
    fun selectionMode_keepsRowClickAndHidesDeleteAffordance() {
        var rowClickCount = 0
        composeTestRule.setContent {
            OopsTheme {
                ArchiveListItem(
                    tab = tab,
                    index = 0,
                    count = 1,
                    isSelectedProvider = { true },
                    onClick = { rowClickCount++ },
                    onLongClick = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription(
            context.getString(R.string.feature_archive_impl_delete),
        ).assertDoesNotExist()

        composeTestRule.onNodeWithText(tab.title).performTouchInput { click() }
        composeTestRule.waitForIdle()
        assertThat(rowClickCount).isEqualTo(1)
    }
}
