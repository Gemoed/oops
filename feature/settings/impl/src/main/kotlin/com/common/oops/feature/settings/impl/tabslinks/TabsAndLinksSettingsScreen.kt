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
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.components.SettingsSectionGroup
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.SettingsSwitch
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors
import com.common.oops.feature.settings.impl.descRes
import com.common.oops.feature.settings.impl.labelRes

private val ENABLED_AUTO_ARCHIVE_DURATIONS =
    AutoArchiveDuration.entries.filter { it != AutoArchiveDuration.NEVER }

private val ENABLED_OPEN_LINKS_MODES =
    OpenLinksInAppsMode.entries.filter { it != OpenLinksInAppsMode.NEVER }

@Composable
internal fun TabsAndLinksSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TabsAndLinksViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    TabsAndLinksSettingsScreen(
        slice = slice,
        onNavigateBack = onNavigateBack,
        onSelectAutoArchiveDuration = viewModel::onSelectAutoArchiveDuration,
        onSelectOpenLinksInAppsMode = viewModel::onSelectOpenLinksInAppsMode,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TabsAndLinksSettingsScreen(
    slice: TabsAndLinksSlice,
    onNavigateBack: () -> Unit,
    onSelectAutoArchiveDuration: (AutoArchiveDuration) -> Unit = {},
    onSelectOpenLinksInAppsMode: (OpenLinksInAppsMode) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_tabs_title),
        subtitle = stringResource(R.string.feature_settings_impl_tabs_links_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()

        var lastActiveDuration by rememberSaveable {
            mutableStateOf(
                if (slice.autoArchiveDuration != AutoArchiveDuration.NEVER) {
                    slice.autoArchiveDuration
                } else {
                    AutoArchiveDuration.HOURS_24
                },
            )
        }
        SideEffect(slice.autoArchiveDuration) {
            if (slice.autoArchiveDuration != AutoArchiveDuration.NEVER &&
                lastActiveDuration != slice.autoArchiveDuration
            ) {
                lastActiveDuration = slice.autoArchiveDuration
            }
        }
        val isAutoArchiveEnabled = slice.autoArchiveDuration != AutoArchiveDuration.NEVER

        var lastActiveOpenLinksMode by rememberSaveable {
            mutableStateOf(
                if (slice.openLinksInAppsMode != OpenLinksInAppsMode.NEVER) {
                    slice.openLinksInAppsMode
                } else {
                    OpenLinksInAppsMode.ASK_BEFORE_OPENING
                },
            )
        }
        SideEffect(slice.openLinksInAppsMode) {
            if (slice.openLinksInAppsMode != OpenLinksInAppsMode.NEVER &&
                lastActiveOpenLinksMode != slice.openLinksInAppsMode
            ) {
                lastActiveOpenLinksMode = slice.openLinksInAppsMode
            }
        }
        val isOpenLinksEnabled = slice.openLinksInAppsMode != OpenLinksInAppsMode.NEVER

        val archiveRowCount = if (isAutoArchiveEnabled) 1 + ENABLED_AUTO_ARCHIVE_DURATIONS.size else 1
        val openLinksRowCount = if (isOpenLinksEnabled) 1 + ENABLED_OPEN_LINKS_MODES.size else 1

        SettingsScrollableColumn(padding = padding) {
            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_tabs_subsection_tabs),
            ) {
                SegmentedListItem(
                    onClick = {
                        onSelectAutoArchiveDuration(
                            if (isAutoArchiveEnabled) AutoArchiveDuration.NEVER else lastActiveDuration,
                        )
                    },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = archiveRowCount),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(text = stringResource(R.string.feature_settings_impl_auto_archive_subtitle))
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = isAutoArchiveEnabled,
                            onCheckedChange = { checked ->
                                onSelectAutoArchiveDuration(
                                    if (checked) lastActiveDuration else AutoArchiveDuration.NEVER,
                                )
                            },
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_auto_archive))
                }

                if (isAutoArchiveEnabled) {
                    ENABLED_AUTO_ARCHIVE_DURATIONS.forEachIndexed { index, duration ->
                        val selected = slice.autoArchiveDuration == duration
                        SegmentedListItem(
                            selected = selected,
                            onClick = {
                                lastActiveDuration = duration
                                onSelectAutoArchiveDuration(duration)
                            },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index + 1,
                                count = archiveRowCount,
                            ),
                            colors = itemColors,
                            contentPadding = SettingsSegmentedContentPadding,
                            leadingContent = {
                                RadioButton(selected = selected, onClick = null)
                            },
                        ) {
                            Text(text = stringResource(duration.labelRes()))
                        }
                    }
                }
            }

            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_tabs_subsection_open_links),
            ) {
                SegmentedListItem(
                    onClick = {
                        onSelectOpenLinksInAppsMode(
                            if (isOpenLinksEnabled) OpenLinksInAppsMode.NEVER else lastActiveOpenLinksMode,
                        )
                    },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = openLinksRowCount),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(text = stringResource(R.string.feature_settings_impl_open_links_toggle_subtitle))
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = isOpenLinksEnabled,
                            onCheckedChange = { checked ->
                                onSelectOpenLinksInAppsMode(
                                    if (checked) lastActiveOpenLinksMode else OpenLinksInAppsMode.NEVER,
                                )
                            },
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_open_links_in_apps))
                }

                if (isOpenLinksEnabled) {
                    ENABLED_OPEN_LINKS_MODES.forEachIndexed { index, mode ->
                        val selected = slice.openLinksInAppsMode == mode
                        SegmentedListItem(
                            selected = selected,
                            onClick = {
                                lastActiveOpenLinksMode = mode
                                onSelectOpenLinksInAppsMode(mode)
                            },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index + 1,
                                count = openLinksRowCount,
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
private fun TabsAndLinksSettingsScreenPreview() {
    OopsTheme {
        OopsBackground {
            TabsAndLinksSettingsScreen(
                slice = TabsAndLinksSlice(),
                onNavigateBack = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun TabsAndLinksSettingsScreenDisabledPreview() {
    OopsTheme {
        OopsBackground {
            TabsAndLinksSettingsScreen(
                slice = TabsAndLinksSlice(
                    autoArchiveDuration = AutoArchiveDuration.NEVER,
                    openLinksInAppsMode = OpenLinksInAppsMode.NEVER,
                ),
                onNavigateBack = {},
            )
        }
    }
}
