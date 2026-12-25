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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.update.UpdateError
import com.common.oops.core.model.update.UpdateInfo
import com.common.oops.core.model.update.UpdateStage
import com.common.oops.core.model.update.UpdateState
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsIconBadge
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.settingsPrimarySegmentedColors
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors

internal fun UpdateState.isActionable(): Boolean = when (this) {
    UpdateState.Idle,
    UpdateState.UpToDate,
    is UpdateState.Available,
    is UpdateState.Downloading,
    is UpdateState.NeedsPermission,
    UpdateState.NoCompatibleUpdate,
    -> true

    is UpdateState.Failed -> retryable

    else -> false
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppUpdateRow(
    state: UpdateState,
    installedVersionName: String = "",
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (state is UpdateState.NotOffered) return
    val itemColors = if (state is UpdateState.Available || state is UpdateState.Downloading) {
        settingsPrimarySegmentedColors()
    } else {
        settingsSegmentedColors()
    }
    val title = updateRowTitle(state)
    val supporting = updateRowSupporting(state, installedVersionName)
    val actionable = state.isActionable()
    val progressDescription = stringResource(R.string.feature_settings_impl_update_progress_description)

    SegmentedListItem(
        onClick = onClick,
        enabled = actionable,
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        colors = itemColors,
        contentPadding = SettingsSegmentedContentPadding,
        modifier = modifier,
        leadingContent = {
            SettingsIconBadge(iconRes = OopsIcons.Refresh)
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = supporting)
                when (state) {
                    is UpdateState.Checking,
                    is UpdateState.Verifying,
                    is UpdateState.Installing,
                    -> {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = progressDescription },
                        )
                    }

                    is UpdateState.Downloading -> {
                        val total = state.totalBytes
                        if (total != null && total > 0L) {
                            val fraction = (state.bytesDownloaded.toFloat() / total.toFloat())
                                .coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = progressDescription },
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = progressDescription },
                            )
                        }
                    }

                    else -> Unit
                }
            }
        },
    ) {
        Text(text = title)
    }
}

@Composable
private fun updateRowTitle(state: UpdateState): String = when (state) {
    UpdateState.NotOffered,
    UpdateState.Idle,
    -> stringResource(R.string.feature_settings_impl_update_check_title)

    UpdateState.UpToDate -> stringResource(R.string.feature_settings_impl_update_up_to_date_title)

    UpdateState.Checking -> stringResource(R.string.feature_settings_impl_update_checking_title)

    is UpdateState.Available -> stringResource(R.string.feature_settings_impl_update_available_title)

    is UpdateState.Downloading -> stringResource(R.string.feature_settings_impl_update_downloading_title)

    is UpdateState.Verifying -> stringResource(R.string.feature_settings_impl_update_verifying_title)

    is UpdateState.NeedsPermission -> stringResource(R.string.feature_settings_impl_update_needs_permission_title)

    is UpdateState.Installing -> stringResource(R.string.feature_settings_impl_update_installing_title)

    UpdateState.NoCompatibleUpdate -> stringResource(R.string.feature_settings_impl_update_no_compatible_title)

    is UpdateState.Failed -> stringResource(R.string.feature_settings_impl_update_failed_title)
}

@Composable
private fun updateRowSupporting(
    state: UpdateState,
    installedVersionName: String,
): String = when (state) {
    UpdateState.NotOffered -> ""

    UpdateState.Idle -> stringResource(
        R.string.feature_settings_impl_update_idle_supporting,
        installedVersionName,
    )

    UpdateState.UpToDate -> stringResource(R.string.feature_settings_impl_update_up_to_date_supporting)

    UpdateState.Checking -> stringResource(R.string.feature_settings_impl_update_checking_supporting)

    is UpdateState.Available -> stringResource(
        R.string.feature_settings_impl_update_available_supporting,
        state.info.versionName,
    )

    is UpdateState.Downloading -> {
        val total = state.totalBytes
        if (total != null && total > 0L) {
            val percent = ((state.bytesDownloaded.toFloat() / total.toFloat()) * 100f)
                .toInt()
                .coerceIn(0, 100)
            stringResource(
                R.string.feature_settings_impl_update_downloading_supporting,
                state.info.versionName,
                percent,
            )
        } else {
            stringResource(
                R.string.feature_settings_impl_update_downloading_supporting_indeterminate,
                state.info.versionName,
            )
        }
    }

    is UpdateState.Verifying -> stringResource(R.string.feature_settings_impl_update_verifying_supporting)

    is UpdateState.NeedsPermission -> stringResource(
        R.string.feature_settings_impl_update_needs_permission_supporting,
    )

    is UpdateState.Installing -> stringResource(R.string.feature_settings_impl_update_installing_supporting)

    UpdateState.NoCompatibleUpdate -> stringResource(
        R.string.feature_settings_impl_update_no_compatible_supporting,
    )

    is UpdateState.Failed -> stringResource(updateErrorStringRes(state.stage, state.error))
}

private fun updateErrorStringRes(stage: UpdateStage, error: UpdateError): Int = when (error) {
    UpdateError.OFFLINE -> R.string.feature_settings_impl_update_error_offline

    UpdateError.RATE_LIMITED -> R.string.feature_settings_impl_update_error_rate_limited

    UpdateError.SERVER_ERROR -> R.string.feature_settings_impl_update_error_server_error

    UpdateError.MALFORMED_METADATA -> R.string.feature_settings_impl_update_error_malformed_metadata

    UpdateError.DOWNLOAD_FAILED -> R.string.feature_settings_impl_update_error_download_failed

    UpdateError.CHECKSUM_MISSING -> R.string.feature_settings_impl_update_error_checksum_missing

    UpdateError.CHECKSUM_MISMATCH -> R.string.feature_settings_impl_update_error_checksum_mismatch

    UpdateError.PERMISSION_DENIED -> R.string.feature_settings_impl_update_error_permission_denied

    UpdateError.INSTALLER_REJECTED -> R.string.feature_settings_impl_update_error_installer_rejected

    UpdateError.UNKNOWN -> when (stage) {
        UpdateStage.CHECK -> R.string.feature_settings_impl_update_error_check_unknown

        UpdateStage.DOWNLOAD -> R.string.feature_settings_impl_update_error_download_unknown

        UpdateStage.VERIFY -> R.string.feature_settings_impl_update_error_verify_unknown

        UpdateStage.PERMISSION,
        UpdateStage.INSTALL,
        -> R.string.feature_settings_impl_update_error_install_unknown
    }
}

private val previewInfo = UpdateInfo(
    versionName = "1.2.0",
    tagName = "android-v1.2.0",
    abi = "arm64-v8a",
    apkAssetName = "Oops-1.2.0-arm64-v8a.apk",
    apkUrl = "https://github.com/Gemoed/oops/releases/download/android-v1.2.0/Oops-1.2.0-arm64-v8a.apk",
    apkSizeBytes = 12_000_000L,
    sha256Hex = null,
    releaseUrl = "https://github.com/Gemoed/oops/releases/tag/android-v1.2.0",
    publishedAtEpochMs = 0L,
)

@ThemePreviews
@Composable
private fun AppUpdateRowIdlePreview() {
    PreviewContainer { AppUpdateRow(state = UpdateState.Idle, installedVersionName = "1.0.0") }
}

@ThemePreviews
@Composable
private fun AppUpdateRowUpToDatePreview() {
    PreviewContainer { AppUpdateRow(state = UpdateState.UpToDate) }
}

@ThemePreviews
@Composable
private fun AppUpdateRowCheckingPreview() {
    PreviewContainer { AppUpdateRow(state = UpdateState.Checking) }
}

@ThemePreviews
@Composable
private fun AppUpdateRowAvailablePreview() {
    PreviewContainer { AppUpdateRow(state = UpdateState.Available(previewInfo)) }
}

@ThemePreviews
@Composable
private fun AppUpdateRowDownloadingPreview() {
    PreviewContainer {
        AppUpdateRow(
            state = UpdateState.Downloading(previewInfo, 6_000_000L, 12_000_000L),
        )
    }
}

@ThemePreviews
@Composable
private fun AppUpdateRowVerifyingPreview() {
    PreviewContainer { AppUpdateRow(state = UpdateState.Verifying(previewInfo)) }
}

@ThemePreviews
@Composable
private fun AppUpdateRowNeedsPermissionPreview() {
    PreviewContainer { AppUpdateRow(state = UpdateState.NeedsPermission(previewInfo)) }
}

@ThemePreviews
@Composable
private fun AppUpdateRowInstallingPreview() {
    PreviewContainer { AppUpdateRow(state = UpdateState.Installing(previewInfo)) }
}

@ThemePreviews
@Composable
private fun AppUpdateRowNoCompatiblePreview() {
    PreviewContainer { AppUpdateRow(state = UpdateState.NoCompatibleUpdate) }
}

@ThemePreviews
@Composable
private fun AppUpdateRowFailedPreview() {
    PreviewContainer {
        AppUpdateRow(
            state = UpdateState.Failed(
                stage = UpdateStage.VERIFY,
                error = UpdateError.CHECKSUM_MISMATCH,
                retryable = true,
            ),
        )
    }
}

@Composable
private fun PreviewContainer(content: @Composable () -> Unit) {
    OopsTheme {
        OopsBackground {
            Column(modifier = Modifier.padding(16.dp)) { content() }
        }
    }
}
