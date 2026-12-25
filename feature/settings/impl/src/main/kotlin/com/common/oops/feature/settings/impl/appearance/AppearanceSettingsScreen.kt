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
package com.common.oops.feature.settings.impl.appearance

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.components.SettingsSectionGroup
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.SettingsSwitch
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors
import com.common.oops.feature.settings.impl.labelRes

@Composable
internal fun AppearanceSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppearanceSettingsViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    AppearanceSettingsScreen(
        slice = slice,
        onNavigateBack = onNavigateBack,
        onSelectDarkThemeConfig = viewModel::onSelectDarkThemeConfig,
        onToggleDynamicColor = viewModel::onToggleDynamicColor,
        onToggleForceDarkTheme = viewModel::onToggleForceDarkTheme,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppearanceSettingsScreen(
    slice: AppearanceSlice,
    onNavigateBack: () -> Unit,
    onSelectDarkThemeConfig: (DarkThemeConfig) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleForceDarkTheme: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_appearance_title),
        subtitle = stringResource(R.string.feature_settings_impl_root_appearance_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        val themes = DarkThemeConfig.entries
        val displayCount = if (slice.supportsDynamicColor) 2 else 1

        SettingsScrollableColumn(padding = padding) {
            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_theme_mode),
            ) {
                themes.forEachIndexed { index, config ->
                    val selected = slice.darkThemeConfig == config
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

            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_appearance_subsection_display),
            ) {
                var displayIndex = 0
                if (slice.supportsDynamicColor) {
                    SegmentedListItem(
                        onClick = { onToggleDynamicColor(!slice.useDynamicColor) },
                        shapes = ListItemDefaults.segmentedShapes(index = displayIndex, count = displayCount),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        trailingContent = {
                            SettingsSwitch(
                                checked = slice.useDynamicColor,
                                onCheckedChange = onToggleDynamicColor,
                            )
                        },
                        supportingContent = {
                            Text(text = stringResource(R.string.feature_settings_impl_dynamic_color_subtitle))
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_dynamic_color))
                    }
                    displayIndex++
                }

                SegmentedListItem(
                    onClick = { onToggleForceDarkTheme(!slice.forceDarkThemeEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = displayIndex, count = displayCount),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_global_site_settings_force_dark_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.forceDarkThemeEnabled,
                            onCheckedChange = onToggleForceDarkTheme,
                        )
                    },
                ) {
                    Text(
                        text = stringResource(
                            R.string.feature_settings_impl_global_site_settings_force_dark_title,
                        ),
                    )
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun AppearanceSettingsScreenPreview() {
    OopsTheme {
        OopsBackground {
            AppearanceSettingsScreen(
                slice = AppearanceSlice(supportsDynamicColor = true),
                onNavigateBack = {},
                onSelectDarkThemeConfig = {},
                onToggleDynamicColor = {},
            )
        }
    }
}
