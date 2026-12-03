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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun PrivacySecuritySettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenTrackingProtection: () -> Unit,
    onOpenCookieBannerSettings: () -> Unit,
    onOpenHttpsOnly: () -> Unit,
    onOpenDoh: () -> Unit,
    onOpenClearBrowsingData: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PrivacySecuritySettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onOpenTrackingProtection = onOpenTrackingProtection,
        onToggleGlobalPrivacyControl = viewModel::onToggleGlobalPrivacyControl,
        onOpenCookieBannerSettings = onOpenCookieBannerSettings,
        onOpenHttpsOnly = onOpenHttpsOnly,
        onOpenDoh = onOpenDoh,
        onToggleBlockPrivateScreenshots = viewModel::onToggleBlockPrivateScreenshots,
        onOpenClearBrowsingData = onOpenClearBrowsingData,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PrivacySecuritySettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onOpenTrackingProtection: () -> Unit = {},
    onToggleGlobalPrivacyControl: (Boolean) -> Unit = {},
    onOpenCookieBannerSettings: () -> Unit = {},
    onOpenHttpsOnly: () -> Unit = {},
    onOpenDoh: () -> Unit = {},
    onToggleBlockPrivateScreenshots: (Boolean) -> Unit = {},
    onOpenClearBrowsingData: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_privacy_title),
        subtitle = stringResource(R.string.feature_settings_impl_root_privacy_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        when (uiState) {
            SettingsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is SettingsUiState.Success -> {
                val itemColors = settingsSegmentedColors()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "segment-tracking-cookies") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_privacy_subsection_tracking),
                        ) {
                            SegmentedListItem(
                                onClick = onOpenTrackingProtection,
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.trackingProtectionLevel.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_tracking_protection))
                            }

                            SegmentedListItem(
                                onClick = {
                                    onToggleGlobalPrivacyControl(!uiState.userData.globalPrivacyControlEnabled)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_gpc_subtitle))
                                },
                                trailingContent = {
                                    SettingsSwitch(
                                        checked = uiState.userData.globalPrivacyControlEnabled,
                                        onCheckedChange = onToggleGlobalPrivacyControl,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_gpc_title))
                            }

                            SegmentedListItem(
                                onClick = onOpenCookieBannerSettings,
                                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.cookieBannerModeNormal.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_cookie_banner_title))
                            }
                        }
                    }

                    item(key = "segment-secure-connections") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_privacy_subsection_connections),
                        ) {
                            SegmentedListItem(
                                onClick = onOpenHttpsOnly,
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.httpsOnlyMode.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_https_only_mode))
                            }

                            SegmentedListItem(
                                onClick = onOpenDoh,
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.dohProtectionLevel.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_doh))
                            }
                        }
                    }

                    item(key = "segment-private-browsing") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_privacy_subsection_private_browsing),
                        ) {
                            SegmentedListItem(
                                onClick = {
                                    onToggleBlockPrivateScreenshots(!uiState.userData.blockPrivateScreenshotsEnabled)
                                },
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
                                    SettingsSwitch(
                                        checked = uiState.userData.blockPrivateScreenshotsEnabled,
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
    }
}

@ThemePreviews
@Composable
private fun PrivacySecuritySettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            PrivacySecuritySettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
            )
        }
    }
}
