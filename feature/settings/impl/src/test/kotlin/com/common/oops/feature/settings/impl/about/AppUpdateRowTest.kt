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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.model.update.UpdateError
import com.common.oops.core.model.update.UpdateInfo
import com.common.oops.core.model.update.UpdateStage
import com.common.oops.core.model.update.UpdateState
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
class AppUpdateRowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val info = UpdateInfo(
        versionName = "1.2.0",
        tagName = "android-v1.2.0",
        abi = "arm64-v8a",
        apkAssetName = "Oops-1.2.0-arm64-v8a.apk",
        apkUrl = "https://github.com/Gemoed/oops/releases/download/android-v1.2.0/Oops-1.2.0-arm64-v8a.apk",
        apkSizeBytes = 12_000_000L,
        sha256Hex = null,
        releaseUrl = "https://github.com/Gemoed/oops/releases/tag/android-v1.2.0",
        publishedAtEpochMs = 1L,
    )

    private fun text(resId: Int, vararg args: Any): String = RuntimeEnvironment.getApplication().getString(resId, *args)

    @Test
    fun notOfferedHidesRowEntirely() {
        composeTestRule.setContent {
            OopsTheme {
                AppUpdateRow(state = UpdateState.NotOffered, installedVersionName = "1.0.0")
            }
        }
        composeTestRule.onNodeWithText(text(R.string.feature_settings_impl_update_check_title))
            .assertDoesNotExist()
    }

    @Test
    fun actionableStatesRenderCopyAndInvokeCallback() {
        val states = listOf(
            UpdateState.Idle to text(R.string.feature_settings_impl_update_check_title),
            UpdateState.UpToDate to text(R.string.feature_settings_impl_update_up_to_date_title),
            UpdateState.Available(info) to text(R.string.feature_settings_impl_update_available_title),
            UpdateState.Downloading(info, 6_000_000L, 12_000_000L) to
                text(R.string.feature_settings_impl_update_downloading_title),
            UpdateState.NeedsPermission(info) to text(R.string.feature_settings_impl_update_needs_permission_title),
            UpdateState.NoCompatibleUpdate to text(R.string.feature_settings_impl_update_no_compatible_title),
            UpdateState.Failed(UpdateStage.CHECK, UpdateError.OFFLINE, true) to
                text(R.string.feature_settings_impl_update_failed_title),
        )
        var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        var clicked = 0
        composeTestRule.setContent {
            OopsTheme {
                AppUpdateRow(
                    state = state,
                    installedVersionName = "1.0.0",
                    onClick = { clicked += 1 },
                )
            }
        }
        var expectedClicks = 0
        for ((candidate, expectedTitle) in states) {
            composeTestRule.runOnIdle { state = candidate }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(expectedTitle).assertExists()
            composeTestRule.onNodeWithText(expectedTitle).assertIsEnabled().performClick()
            composeTestRule.waitForIdle()
            expectedClicks += 1
            assertThat(clicked).isEqualTo(expectedClicks)
        }
    }

    @Test
    fun nonActionableStatesRenderCopyWithoutTriggeringCallback() {
        val states = listOf(
            UpdateState.Checking to text(R.string.feature_settings_impl_update_checking_title),
            UpdateState.Verifying(info) to text(R.string.feature_settings_impl_update_verifying_title),
            UpdateState.Installing(info) to text(R.string.feature_settings_impl_update_installing_title),
        )
        var state by mutableStateOf<UpdateState>(UpdateState.Checking)
        var clicked = 0
        composeTestRule.setContent {
            OopsTheme {
                AppUpdateRow(
                    state = state,
                    installedVersionName = "1.0.0",
                    onClick = { clicked += 1 },
                )
            }
        }
        for ((candidate, expectedTitle) in states) {
            composeTestRule.runOnIdle { state = candidate }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(expectedTitle).assertExists().assertIsNotEnabled()
            assertThat(clicked).isEqualTo(0)
        }
    }

    @Test
    fun supportingCopyMatchesEveryStateAndErrorsAreStageMapped() {
        val context = RuntimeEnvironment.getApplication()
        var state by mutableStateOf<UpdateState>(UpdateState.Idle)

        composeTestRule.setContent {
            OopsTheme {
                AppUpdateRow(state = state, installedVersionName = "1.0.0")
            }
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_update_idle_supporting, "1.0.0"),
        ).assertExists()

        state = UpdateState.UpToDate
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_update_up_to_date_supporting),
        ).assertExists()

        state = UpdateState.Available(info)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("v1.2.0").assertExists()

        state = UpdateState.Downloading(info, 6_000_000L, 12_000_000L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            context.getString(
                R.string.feature_settings_impl_update_downloading_supporting,
                "1.2.0",
                50,
            ),
        ).assertExists()
        composeTestRule.onNodeWithContentDescription(
            context.getString(R.string.feature_settings_impl_update_progress_description),
            useUnmergedTree = true,
        ).assertExists()

        state = UpdateState.Downloading(info, 100L, null)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            context.getString(
                R.string.feature_settings_impl_update_downloading_supporting_indeterminate,
                "1.2.0",
            ),
        ).assertExists()

        state = UpdateState.Checking
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription(
            context.getString(R.string.feature_settings_impl_update_progress_description),
            useUnmergedTree = true,
        ).assertExists()

        val errors = mapOf(
            UpdateError.OFFLINE to R.string.feature_settings_impl_update_error_offline,
            UpdateError.RATE_LIMITED to R.string.feature_settings_impl_update_error_rate_limited,
            UpdateError.SERVER_ERROR to R.string.feature_settings_impl_update_error_server_error,
            UpdateError.MALFORMED_METADATA to R.string.feature_settings_impl_update_error_malformed_metadata,
            UpdateError.DOWNLOAD_FAILED to R.string.feature_settings_impl_update_error_download_failed,
            UpdateError.CHECKSUM_MISSING to R.string.feature_settings_impl_update_error_checksum_missing,
            UpdateError.CHECKSUM_MISMATCH to R.string.feature_settings_impl_update_error_checksum_mismatch,
            UpdateError.PERMISSION_DENIED to R.string.feature_settings_impl_update_error_permission_denied,
            UpdateError.INSTALLER_REJECTED to R.string.feature_settings_impl_update_error_installer_rejected,
        )
        for ((error, stringRes) in errors) {
            state = UpdateState.Failed(UpdateStage.INSTALL, error, retryable = true)
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(context.getString(stringRes)).assertExists()
        }
        val stageErrors = mapOf(
            UpdateStage.CHECK to R.string.feature_settings_impl_update_error_check_unknown,
            UpdateStage.DOWNLOAD to R.string.feature_settings_impl_update_error_download_unknown,
            UpdateStage.VERIFY to R.string.feature_settings_impl_update_error_verify_unknown,
            UpdateStage.INSTALL to R.string.feature_settings_impl_update_error_install_unknown,
        )
        for ((stage, stringRes) in stageErrors) {
            state = UpdateState.Failed(stage, UpdateError.UNKNOWN, retryable = true)
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(context.getString(stringRes)).assertExists()
        }
    }

    @Test
    fun aboutScreenHidesUpdateSectionForNotOfferedAndShowsItWhenOffered() {
        val context = RuntimeEnvironment.getApplication()
        var state by mutableStateOf<UpdateState>(UpdateState.NotOffered)

        composeTestRule.setContent {
            OopsTheme {
                AboutSettingsScreen(
                    versionLabel = "1.0.0 (1)",
                    onNavigateBack = {},
                    onContactTeam = {},
                    onOpenTermsAndPrivacy = {},
                    onOpenLicenses = {},
                    installedVersionName = "1.0.0",
                    updateState = state,
                )
            }
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_update_section_title),
        ).assertDoesNotExist()

        state = UpdateState.Available(info)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_update_section_title),
        ).performScrollTo().assertExists()
        composeTestRule.onNodeWithText(
            context.getString(R.string.feature_settings_impl_update_available_title),
        ).assertExists()
    }
}
