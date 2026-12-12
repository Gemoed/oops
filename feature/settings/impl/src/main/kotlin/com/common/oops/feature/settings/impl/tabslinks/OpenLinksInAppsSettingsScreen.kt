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
package com.common.oops.feature.settings.impl.tabslinks

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.components.SettingsSectionGroup
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.SettingsSwitch
import com.common.oops.feature.settings.impl.components.settingsPrimarySegmentedColors
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors
import com.common.oops.feature.settings.impl.descRes
import com.common.oops.feature.settings.impl.labelRes

private val ENABLED_OPEN_LINKS_MODES =
    OpenLinksInAppsMode.entries.filter { it != OpenLinksInAppsMode.NEVER }

@Composable
internal fun OpenLinksInAppsSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TabsAndLinksViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    OpenLinksInAppsSettingsScreen(
        currentMode = slice.openLinksInAppsMode,
        onNavigateBack = onNavigateBack,
        onSelectMode = viewModel::onSelectOpenLinksInAppsMode,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OpenLinksInAppsSettingsScreen(
    currentMode: OpenLinksInAppsMode,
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
        val itemColors = settingsSegmentedColors()
        var lastActiveMode by rememberSaveable {
            mutableStateOf(
                if (currentMode != OpenLinksInAppsMode.NEVER) {
                    currentMode
                } else {
                    OpenLinksInAppsMode.ASK_BEFORE_OPENING
                },
            )
        }
        SideEffect(currentMode) {
            if (currentMode != OpenLinksInAppsMode.NEVER && lastActiveMode != currentMode) {
                lastActiveMode = currentMode
            }
        }
        val isEnabled = currentMode != OpenLinksInAppsMode.NEVER
        SettingsScrollableColumn(padding = padding) {
            SegmentedListItem(
                onClick = {
                    onSelectMode(
                        if (isEnabled) {
                            OpenLinksInAppsMode.NEVER
                        } else {
                            lastActiveMode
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
                                    lastActiveMode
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

            if (isEnabled) {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_open_links_section),
                ) {
                    ENABLED_OPEN_LINKS_MODES.forEachIndexed { index, mode ->
                        val selected = currentMode == mode
                        SegmentedListItem(
                            selected = selected,
                            onClick = {
                                lastActiveMode = mode
                                onSelectMode(mode)
                            },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = ENABLED_OPEN_LINKS_MODES.size,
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

@ThemePreviews
@Composable
private fun OpenLinksInAppsSettingsScreenPreview() {
    OopsTheme {
        OopsBackground {
            OpenLinksInAppsSettingsScreen(
                currentMode = OpenLinksInAppsMode.ASK_BEFORE_OPENING,
                onNavigateBack = {},
                onSelectMode = {},
            )
        }
    }
}
