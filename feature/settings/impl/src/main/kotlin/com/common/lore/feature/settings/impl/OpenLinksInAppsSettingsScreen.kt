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
import com.common.lore.core.model.data.OpenLinksInAppsMode
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsPrimarySegmentedColors
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun OpenLinksInAppsSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    OpenLinksInAppsSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectMode = viewModel::onSelectOpenLinksInAppsMode,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OpenLinksInAppsSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectMode: (OpenLinksInAppsMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_open_links_in_apps),
        subtitle = stringResource(R.string.feature_settings_impl_open_links_subtitle),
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
                val isEnabled = uiState.userData.openLinksInAppsMode != OpenLinksInAppsMode.NEVER
                val enabledModes = OpenLinksInAppsMode.entries.filter { it != OpenLinksInAppsMode.NEVER }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "segment-open-links-toggle") {
                        SegmentedListItem(
                            onClick = {
                                onSelectMode(
                                    if (isEnabled) {
                                        OpenLinksInAppsMode.NEVER
                                    } else {
                                        OpenLinksInAppsMode.ASK_BEFORE_OPENING
                                    },
                                )
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = settingsPrimarySegmentedColors(),
                            contentPadding = SettingsSegmentedContentPadding,
                            supportingContent = {
                                Text(text = stringResource(R.string.feature_settings_impl_open_links_toggle_subtitle))
                            },
                            trailingContent = {
                                SettingsSwitch(
                                    checked = isEnabled,
                                    onCheckedChange = { checked ->
                                        onSelectMode(
                                            if (checked) {
                                                OpenLinksInAppsMode.ASK_BEFORE_OPENING
                                            } else {
                                                OpenLinksInAppsMode.NEVER
                                            },
                                        )
                                    },
                                )
                            },
                        ) {
                            Text(text = stringResource(R.string.feature_settings_impl_open_links_in_apps))
                        }
                    }

                    if (isEnabled) {
                        item(key = "group-open-links-options") {
                            SettingsSectionGroup(
                                title = stringResource(R.string.feature_settings_impl_open_links_section),
                            ) {
                                enabledModes.forEachIndexed { index, mode ->
                                    val selected = uiState.userData.openLinksInAppsMode == mode
                                    SegmentedListItem(
                                        selected = selected,
                                        onClick = { onSelectMode(mode) },
                                        shapes = ListItemDefaults.segmentedShapes(
                                            index = index,
                                            count = enabledModes.size,
                                        ),
                                        colors = itemColors,
                                        contentPadding = SettingsSegmentedContentPadding,
                                        leadingContent = {
                                            RadioButton(selected = selected, onClick = null)
                                        },
                                        supportingContent = {
                                            Text(text = stringResource(mode.descRes()))
                                        },
                                    ) {
                                        Text(text = stringResource(mode.labelRes()))
                                    }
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
private fun OpenLinksInAppsSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            OpenLinksInAppsSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectMode = {},
            )
        }
    }
}
