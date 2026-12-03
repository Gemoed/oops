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
package com.common.lore.feature.settings.impl.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import com.common.lore.feature.settings.impl.labelRes

@Composable
internal fun PrivacySettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenTrackingProtection: () -> Unit,
    onOpenCookieBannerSettings: () -> Unit,
    onOpenClearBrowsingData: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PrivacySettingsViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    PrivacySettingsScreen(
        slice = slice,
        onNavigateBack = onNavigateBack,
        onOpenTrackingProtection = onOpenTrackingProtection,
        onToggleGlobalPrivacyControl = viewModel::onToggleGlobalPrivacyControl,
        onOpenCookieBannerSettings = onOpenCookieBannerSettings,
        onToggleBlockPrivateScreenshots = viewModel::onToggleBlockPrivateScreenshots,
        onOpenClearBrowsingData = onOpenClearBrowsingData,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PrivacySettingsScreen(
    slice: PrivacySlice,
    onNavigateBack: () -> Unit,
    onOpenTrackingProtection: () -> Unit = {},
    onToggleGlobalPrivacyControl: (Boolean) -> Unit = {},
    onOpenCookieBannerSettings: () -> Unit = {},
    onToggleBlockPrivateScreenshots: (Boolean) -> Unit = {},
    onOpenClearBrowsingData: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_privacy_title),
        subtitle = stringResource(R.string.feature_settings_impl_privacy_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "segment-tracking-protection") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_privacy_subsection_tracking),
                ) {
                    val trackingLabelRes = when (slice.trackingProtectionLevel) {
                        TrackingProtectionLevel.OFF -> R.string.feature_settings_impl_etp_status_off
                        else -> slice.trackingProtectionLevel.labelRes()
                    }
                    SegmentedListItem(
                        onClick = onOpenTrackingProtection,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(text = stringResource(trackingLabelRes))
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_tracking_protection))
                    }
                }
            }

            item(key = "segment-privacy-preferences") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_privacy_subsection_preferences),
                ) {
                    SegmentedListItem(
                        onClick = { onToggleGlobalPrivacyControl(!slice.globalPrivacyControlEnabled) },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(text = stringResource(R.string.feature_settings_impl_gpc_subtitle))
                        },
                        trailingContent = {
                            com.common.lore.feature.settings.impl.components.SettingsSwitch(
                                checked = slice.globalPrivacyControlEnabled,
                                onCheckedChange = onToggleGlobalPrivacyControl,
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_gpc_title))
                    }

                    SegmentedListItem(
                        onClick = onOpenCookieBannerSettings,
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(text = stringResource(slice.cookieBannerModeNormal.labelRes()))
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_cookie_banner_title))
                    }
                }
            }

            item(key = "segment-private-browsing") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_privacy_subsection_private_browsing),
                ) {
                    SegmentedListItem(
                        onClick = { onToggleBlockPrivateScreenshots(!slice.blockPrivateScreenshotsEnabled) },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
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
                            com.common.lore.feature.settings.impl.components.SettingsSwitch(
                                checked = slice.blockPrivateScreenshotsEnabled,
                                onCheckedChange = onToggleBlockPrivateScreenshots,
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_block_private_screenshots))
                    }
                }
            }

            item(key = "segment-browsing-data") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_privacy_subsection_data),
                ) {
                    SegmentedListItem(
                        onClick = onOpenClearBrowsingData,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(
                                text = stringResource(
                                    R.string.feature_settings_impl_clear_browsing_data_subtitle,
                                ),
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_clear_browsing_data))
                    }
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun PrivacySettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            PrivacySettingsScreen(
                slice = PrivacySlice(),
                onNavigateBack = {},
            )
        }
    }
}
