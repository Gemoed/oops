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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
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
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun TrackingProtectionSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    TrackingProtectionSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectTrackingProtectionLevel = viewModel::onSelectTrackingProtectionLevel,
        onToggleGlobalPrivacyControl = viewModel::onToggleGlobalPrivacyControl,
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
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_tracking_protection),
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
                val levels = TrackingProtectionLevel.entries
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "segment-etp") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            levels.forEachIndexed { index, level ->
                                val selected = uiState.userData.trackingProtectionLevel == level
                                SegmentedListItem(
                                    selected = selected,
                                    onClick = { onSelectTrackingProtectionLevel(level) },
                                    shapes = ListItemDefaults.segmentedShapes(index = index, count = levels.size),
                                    colors = itemColors,
                                    leadingContent = {
                                        RadioButton(selected = selected, onClick = null)
                                    },
                                    supportingContent = {
                                        Text(text = stringResource(level.descRes()))
                                    },
                                ) {
                                    Text(text = stringResource(level.labelRes()))
                                }
                            }
                        }
                    }

                    item(key = "segment-gpc") {
                        SegmentedListItem(
                            onClick = {
                                onToggleGlobalPrivacyControl(!uiState.userData.globalPrivacyControlEnabled)
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = itemColors,
                            leadingContent = {
                                SettingsIconBadge(iconRes = LoreIcons.PrivacyTip)
                            },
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
