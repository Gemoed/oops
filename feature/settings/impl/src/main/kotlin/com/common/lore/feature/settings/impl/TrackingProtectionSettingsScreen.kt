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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsPrimarySegmentedColors
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun TrackingProtectionSettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenLevelInfo: (TrackingProtectionLevel) -> Unit,
    onOpenCookieBannerSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    TrackingProtectionSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectTrackingProtectionLevel = viewModel::onSelectTrackingProtectionLevel,
        onToggleGlobalPrivacyControl = viewModel::onToggleGlobalPrivacyControl,
        onToggleBlockPrivateScreenshots = viewModel::onToggleBlockPrivateScreenshots,
        onOpenCookieBannerSettings = onOpenCookieBannerSettings,
        onOpenLevelInfo = onOpenLevelInfo,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TrackingProtectionSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectTrackingProtectionLevel: (TrackingProtectionLevel) -> Unit,
    onToggleGlobalPrivacyControl: (Boolean) -> Unit = {},
    onToggleBlockPrivateScreenshots: (Boolean) -> Unit = {},
    onOpenCookieBannerSettings: () -> Unit = {},
    onOpenLevelInfo: (TrackingProtectionLevel) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_tracking_protection),
        subtitle = stringResource(R.string.feature_settings_impl_tracking_protection_subtitle),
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
                val isEnabled = uiState.userData.trackingProtectionLevel != TrackingProtectionLevel.OFF
                val levels = TrackingProtectionLevel.entries.filter { it != TrackingProtectionLevel.OFF }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "segment-etp-toggle") {
                        SegmentedListItem(
                            onClick = {
                                onSelectTrackingProtectionLevel(
                                    if (isEnabled) TrackingProtectionLevel.OFF else TrackingProtectionLevel.STANDARD,
                                )
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = settingsPrimarySegmentedColors(),
                            contentPadding = SettingsSegmentedContentPadding,
                            supportingContent = {
                                Text(text = stringResource(R.string.feature_settings_impl_tracking_protection_toggle_subtitle))
                            },
                            trailingContent = {
                                SettingsSwitch(
                                    checked = isEnabled,
                                    onCheckedChange = { checked ->
                                        onSelectTrackingProtectionLevel(
                                            if (checked) {
                                                TrackingProtectionLevel.STANDARD
                                            } else {
                                                TrackingProtectionLevel.OFF
                                            },
                                        )
                                    },
                                )
                            },
                        ) {
                            Text(text = stringResource(R.string.feature_settings_impl_tracking_protection))
                        }
                    }

                    item(key = "segment-etp") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_etp_protection_section),
                        ) {
                            levels.forEachIndexed { index, level ->
                                val selected = uiState.userData.trackingProtectionLevel == level
                                SegmentedListItem(
                                    selected = selected,
                                    onClick = { onSelectTrackingProtectionLevel(level) },
                                    enabled = isEnabled,
                                    shapes = ListItemDefaults.segmentedShapes(index = index, count = levels.size),
                                    colors = itemColors,
                                    contentPadding = SettingsSegmentedContentPadding,
                                    leadingContent = {
                                        RadioButton(
                                            selected = selected,
                                            onClick = null,
                                            enabled = isEnabled,
                                        )
                                    },
                                    supportingContent = {
                                        Text(text = stringResource(level.descRes()))
                                    },
                                    trailingContent = {
                                        IconButton(
                                            onClick = { onOpenLevelInfo(level) },
                                            enabled = isEnabled,
                                        ) {
                                            Icon(
                                                painter = painterResource(LoreIcons.CircleInfo),
                                                contentDescription = stringResource(
                                                    R.string.feature_settings_impl_etp_details_action,
                                                ),
                                            )
                                        }
                                    },
                                ) {
                                    Text(text = stringResource(level.labelRes()))
                                }
                            }
                        }
                    }

                    item(key = "segment-gpc") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_gpc_section),
                        ) {
                            SegmentedListItem(
                                onClick = {
                                    onToggleGlobalPrivacyControl(!uiState.userData.globalPrivacyControlEnabled)
                                },
                                enabled = isEnabled,
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_gpc_subtitle))
                                },
                                trailingContent = {
                                    SettingsSwitch(
                                        checked = uiState.userData.globalPrivacyControlEnabled,
                                        onCheckedChange = onToggleGlobalPrivacyControl,
                                        enabled = isEnabled,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_gpc_title))
                            }
                        }
                    }

                    item(key = "segment-cookie-banner") {
                        SegmentedListItem(
                            onClick = onOpenCookieBannerSettings,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = itemColors,
                            contentPadding = SettingsSegmentedContentPadding,
                            supportingContent = {
                                Text(text = stringResource(uiState.userData.cookieBannerModeNormal.labelRes()))
                            },
                        ) {
                            Text(text = stringResource(R.string.feature_settings_impl_cookie_banner_title))
                        }
                    }

                    item(key = "segment-private-screenshots") {
                        SegmentedListItem(
                            onClick = {
                                onToggleBlockPrivateScreenshots(!uiState.userData.blockPrivateScreenshotsEnabled)
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = itemColors,
                            contentPadding = SettingsSegmentedContentPadding,
                            supportingContent = {
                                Text(text = stringResource(R.string.feature_settings_impl_block_private_screenshots_subtitle))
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
            }
        }
    }
}

@ThemePreviews
@Composable
private fun TrackingProtectionSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            TrackingProtectionSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectTrackingProtectionLevel = {},
            )
        }
    }
}
