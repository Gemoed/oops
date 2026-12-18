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
package com.common.oops.feature.browser.impl.components.options

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.feature.browser.impl.R
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class PageOptionsActionGridDownloadsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun downloadsActionIsVisibleAndInvokesCallback() {
        val context = RuntimeEnvironment.getApplication()
        var downloadsClicks = 0

        composeTestRule.setContent {
            ScrollableGrid(
                onOpenDownloads = { downloadsClicks++ },
            )
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_browser_impl_action_downloads),
        ).performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeTestRule.waitForIdle()
        assertThat(downloadsClicks).isEqualTo(1)
    }

    @Composable
    private fun ScrollableGrid(onOpenDownloads: () -> Unit) {
        OopsTheme {
            PageOptionsActionGrid(
                session = ActiveTabNavigationState(
                    url = "https://oops.test",
                    title = "Oops",
                ),
                hasActivePage = true,
                isCurrentPageBookmarked = false,
                onToggleBookmark = {},
                onFindInPage = {},
                onShareLink = {},
                onZoomOut = {},
                onZoomIn = {},
                onResetZoom = {},
                onToggleDesktopMode = {},
                onOpenDownloads = onOpenDownloads,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        }
    }
}
