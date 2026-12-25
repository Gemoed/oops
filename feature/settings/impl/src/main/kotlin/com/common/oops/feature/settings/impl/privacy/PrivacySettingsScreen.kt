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
package com.common.oops.feature.settings.impl.privacy

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.telemetry.SettingsPane
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.components.SettingsSectionGroup
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.SettingsSwitch
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors
import com.common.oops.feature.settings.impl.labelRes

@Composable
internal fun PrivacySettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenTrackingProtection: () -> Unit,
    onOpenHttpsOnly: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PrivacySettingsViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onPaneOpened(SettingsPane.PRIVACY)
    }

    PrivacySettingsScreen(
        slice = slice,
        onNavigateBack = onNavigateBack,
        onToggleAdBlock = viewModel::onToggleAdBlock,
        onOpenTrackingProtection = onOpenTrackingProtection,
        onOpenHttpsOnly = onOpenHttpsOnly,
        onToggleCookieBanners = viewModel::onToggleCookieBanners,
        onToggleGlobalPrivacyControl = viewModel::onToggleGlobalPrivacyControl,
        onToggleBlockPrivateScreenshots = viewModel::onToggleBlockPrivateScreenshots,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PrivacySettingsScreen(
    slice: PrivacySlice,
    onNavigateBack: () -> Unit,
    onToggleAdBlock: (Boolean) -> Unit = {},
    onOpenTrackingProtection: () -> Unit = {},
    onOpenHttpsOnly: () -> Unit = {},
    onToggleCookieBanners: (Boolean) -> Unit = {},
    onToggleGlobalPrivacyControl: (Boolean) -> Unit = {},
    onToggleBlockPrivateScreenshots: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_privacy_title),
        subtitle = stringResource(R.string.feature_settings_impl_privacy_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        val trackingLabelRes = when (slice.trackingProtectionLevel) {
            TrackingProtectionLevel.OFF -> R.string.feature_settings_impl_etp_status_off
            else -> slice.trackingProtectionLevel.labelRes()
        }

        SettingsScrollableColumn(padding = padding) {
            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_privacy_subsection_tracking),
            ) {
                SegmentedListItem(
                    onClick = { onToggleAdBlock(!slice.adBlockEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_global_site_settings_block_ads_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.adBlockEnabled,
                            onCheckedChange = onToggleAdBlock,
                        )
                    },
                ) {
                    Text(
                        text = stringResource(
                            R.string.feature_settings_impl_global_site_settings_block_ads_title,
                        ),
                    )
                }

                SegmentedListItem(
                    onClick = onOpenTrackingProtection,
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(text = stringResource(trackingLabelRes))
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_tracking_protection))
                }

                SegmentedListItem(
                    onClick = onOpenHttpsOnly,
                    shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(text = stringResource(slice.httpsOnlyMode.labelRes()))
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_https_only_mode))
                }
            }

            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_privacy_subsection_preferences),
            ) {
                SegmentedListItem(
                    onClick = { onToggleCookieBanners(!slice.rejectCookieBannersEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(text = stringResource(R.string.feature_settings_impl_cookie_banner_subtitle))
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.rejectCookieBannersEnabled,
                            onCheckedChange = onToggleCookieBanners,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_cookie_banner_title))
                }

                SegmentedListItem(
                    onClick = { onToggleGlobalPrivacyControl(!slice.globalPrivacyControlEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(text = stringResource(R.string.feature_settings_impl_gpc_subtitle))
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.globalPrivacyControlEnabled,
                            onCheckedChange = onToggleGlobalPrivacyControl,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_gpc_title))
                }

                SegmentedListItem(
                    onClick = { onToggleBlockPrivateScreenshots(!slice.blockPrivateScreenshotsEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_block_private_screenshots_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.blockPrivateScreenshotsEnabled,
                            onCheckedChange = onToggleBlockPrivateScreenshots,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_block_private_screenshots))
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun PrivacySettingsScreenPreview() {
    OopsTheme {
        OopsBackground {
            PrivacySettingsScreen(
                slice = PrivacySlice(),
                onNavigateBack = {},
            )
        }
    }
}
