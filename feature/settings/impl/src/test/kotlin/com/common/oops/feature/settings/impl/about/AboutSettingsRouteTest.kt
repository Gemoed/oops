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
package com.common.oops.feature.settings.impl.about

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.feature.settings.api.AppLinksConfig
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
class AboutSettingsRouteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val config = AppLinksConfig.requireValid(
        termsPrivacyUrl = "https://oops.test/terms-and-privacy",
        contactTeamEmail = "feedback@oops.test",
    )

    @Test
    fun termsActionOpensConfiguredOfficialUrl() {
        val context = RuntimeEnvironment.getApplication()
        var openedUrl: String? = null

        composeTestRule.setContent {
            OopsTheme {
                AboutSettingsRoute(
                    appLinksConfig = config,
                    onNavigateBack = {},
                    onOpenTermsAndPrivacy = { url -> openedUrl = url },
                    onOpenLicenses = {},
                    onShowSnackbar = { _, _ -> false },
                    launchEmailIntent = { _, _ -> },
                )
            }
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_help_terms_privacy),
        ).performScrollTo().performClick()

        composeTestRule.waitForIdle()
        assertThat(openedUrl).isEqualTo(config.termsPrivacyUrl)
    }

    @Test
    fun feedbackActionLaunchesMailtoIntentWithConfiguredContactEmail() {
        val context = RuntimeEnvironment.getApplication()
        var launchedIntent: Intent? = null

        composeTestRule.setContent {
            OopsTheme {
                AboutSettingsRoute(
                    appLinksConfig = config,
                    onNavigateBack = {},
                    onOpenTermsAndPrivacy = {},
                    onOpenLicenses = {},
                    onShowSnackbar = { _, _ -> false },
                    launchEmailIntent = { _, intent -> launchedIntent = intent },
                )
            }
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_help_contact_team),
        ).performScrollTo().performClick()

        composeTestRule.waitForIdle()
        val intent = launchedIntent
        assertThat(intent).isNotNull()
        assertThat(intent!!.action).isEqualTo(Intent.ACTION_SENDTO)
        assertThat(intent.dataString).isEqualTo("mailto:${config.contactTeamEmail}")
        assertThat(intent.getStringExtra(Intent.EXTRA_SUBJECT)).isNotEmpty()
        assertThat(intent.getStringExtra(Intent.EXTRA_TEXT)).isNotEmpty()
    }

    @Test
    fun feedbackActionWithoutEmailHandlerShowsFallbackSnackbar() {
        val context = RuntimeEnvironment.getApplication()
        var snackbarMessage: String? = null

        composeTestRule.setContent {
            OopsTheme {
                AboutSettingsRoute(
                    appLinksConfig = config,
                    onNavigateBack = {},
                    onOpenTermsAndPrivacy = {},
                    onOpenLicenses = {},
                    onShowSnackbar = { message, _ ->
                        snackbarMessage = message
                        true
                    },
                    launchEmailIntent = { _, _ ->
                        throw ActivityNotFoundException("No email app")
                    },
                )
            }
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_help_contact_team),
        ).performScrollTo().performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            snackbarMessage != null
        }
        assertThat(snackbarMessage).isEqualTo(
            context.getString(R.string.feature_settings_impl_help_contact_no_email_app),
        )
    }
}
