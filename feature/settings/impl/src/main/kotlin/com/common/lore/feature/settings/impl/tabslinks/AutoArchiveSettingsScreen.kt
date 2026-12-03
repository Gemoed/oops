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
package com.common.lore.feature.settings.impl.tabslinks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsPrimarySegmentedColors
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import com.common.lore.feature.settings.impl.labelRes

@Composable
internal fun AutoArchiveSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TabsAndLinksViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    AutoArchiveSettingsScreen(
        currentDuration = slice.autoArchiveDuration,
        onNavigateBack = onNavigateBack,
        onSelectAutoArchiveDuration = viewModel::onSelectAutoArchiveDuration,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AutoArchiveSettingsScreen(
    currentDuration: AutoArchiveDuration,
    onNavigateBack: () -> Unit,
    onSelectAutoArchiveDuration: (AutoArchiveDuration) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_auto_archive),
        subtitle = stringResource(R.string.feature_settings_impl_auto_archive_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        var lastActiveDuration by rememberSaveable {
            mutableStateOf(
                if (currentDuration != AutoArchiveDuration.NEVER) {
                    currentDuration
                } else {
                    AutoArchiveDuration.HOURS_24
                },
            )
        }
        if (currentDuration != AutoArchiveDuration.NEVER && lastActiveDuration != currentDuration) {
            lastActiveDuration = currentDuration
        }
        val isEnabled = currentDuration != AutoArchiveDuration.NEVER
        val enabledDurations = AutoArchiveDuration.entries.filter { it != AutoArchiveDuration.NEVER }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "segment-auto-archive-toggle") {
                SegmentedListItem(
                    onClick = {
                        onSelectAutoArchiveDuration(
                            if (isEnabled) AutoArchiveDuration.NEVER else lastActiveDuration,
                        )
                    },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    colors = settingsPrimarySegmentedColors(),
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(text = stringResource(R.string.feature_settings_impl_auto_archive_toggle_subtitle))
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = isEnabled,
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
            }

            if (isEnabled) {
                item(key = "group-auto-archive-durations") {
                    SettingsSectionGroup(
                        title = stringResource(R.string.feature_settings_impl_auto_archive_section),
                    ) {
                        enabledDurations.forEachIndexed { index, duration ->
                            val selected = currentDuration == duration
                            SegmentedListItem(
                                selected = selected,
                                onClick = {
                                    lastActiveDuration = duration
                                    onSelectAutoArchiveDuration(duration)
                                },
                                shapes = ListItemDefaults.segmentedShapes(
                                    index = index,
                                    count = enabledDurations.size,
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
            }
        }
    }
}

@ThemePreviews
@Composable
private fun AutoArchiveSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            AutoArchiveSettingsScreen(
                currentDuration = AutoArchiveDuration.DAYS_30,
                onNavigateBack = {},
                onSelectAutoArchiveDuration = {},
            )
        }
    }
}
