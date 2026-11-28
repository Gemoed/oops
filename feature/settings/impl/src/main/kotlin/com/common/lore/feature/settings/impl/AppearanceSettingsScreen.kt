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
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun AppearanceSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AppearanceSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectDarkThemeConfig = viewModel::onSelectDarkThemeConfig,
        onToggleDynamicColor = viewModel::onToggleDynamicColor,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppearanceSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectDarkThemeConfig: (DarkThemeConfig) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_section_appearance),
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
                val themes = DarkThemeConfig.entries
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "segment-theme") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_theme_mode),
                        ) {
                            themes.forEachIndexed { index, config ->
                                val selected = uiState.userData.darkThemeConfig == config
                                SegmentedListItem(
                                    selected = selected,
                                    onClick = { onSelectDarkThemeConfig(config) },
                                    shapes = ListItemDefaults.segmentedShapes(index = index, count = themes.size),
                                    colors = itemColors,

                                    contentPadding = SettingsSegmentedContentPadding,
                                    leadingContent = {
                                        RadioButton(selected = selected, onClick = null)
                                    },
                                    supportingContent = if (config == DarkThemeConfig.FOLLOW_SYSTEM) {
                                        {
                                            Text(
                                                text = stringResource(
                                                    R.string.feature_settings_impl_theme_system_subtitle,
                                                ),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                ) {
                                    Text(text = stringResource(config.labelRes()))
                                }
                            }
                        }
                    }

                    if (uiState.supportsDynamicColor) {
                        item(key = "segment-dynamic-color") {
                            SettingsSectionGroup(
                                title = stringResource(R.string.feature_settings_impl_dynamic_color),
                            ) {
                                SegmentedListItem(
                                    onClick = { onToggleDynamicColor(!uiState.userData.useDynamicColor) },
                                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                    colors = itemColors,

                                    contentPadding = SettingsSegmentedContentPadding,
                                    trailingContent = {
                                        SettingsSwitch(
                                            checked = uiState.userData.useDynamicColor,
                                            onCheckedChange = onToggleDynamicColor,
                                        )
                                    },
                                    supportingContent = {
                                        Text(text = stringResource(R.string.feature_settings_impl_dynamic_color_subtitle))
                                    },
                                ) {
                                    Text(text = stringResource(R.string.feature_settings_impl_dynamic_color))
                                }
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
private fun AppearanceSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            AppearanceSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData.copy(useDynamicColor = true),
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectDarkThemeConfig = {},
                onToggleDynamicColor = {},
            )
        }
    }
}
