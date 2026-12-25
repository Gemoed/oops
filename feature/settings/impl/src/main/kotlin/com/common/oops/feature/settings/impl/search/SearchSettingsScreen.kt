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
package com.common.oops.feature.settings.impl.search

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.telemetry.SettingsPane
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.components.SettingsSectionGroup
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.SettingsSwitch
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors
import com.common.oops.feature.settings.impl.presetLabelRes

@Composable
internal fun SearchSettingsRoute(
    onNavigateToSearchEngine: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onPaneOpened(SettingsPane.SEARCH)
    }

    SearchSettingsScreen(
        slice = uiState.slice,
        onNavigateToSearchEngine = onNavigateToSearchEngine,
        onNavigateBack = onNavigateBack,
        onToggleShowSearchSuggestions = viewModel::onToggleShowSearchSuggestions,
        onToggleShowRecentSearches = viewModel::onToggleShowRecentSearches,
        onToggleBangsEnabled = viewModel::onToggleBangsEnabled,
        onToggleSearchBrowsingHistory = viewModel::onToggleSearchBrowsingHistory,
        onToggleShowClipboardSuggestions = viewModel::onToggleShowClipboardSuggestions,
        onToggleAutocompleteUrls = viewModel::onToggleAutocompleteUrls,
        onToggleAutoOpenKeyboardOnLaunch = viewModel::onToggleAutoOpenKeyboardOnLaunch,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchSettingsScreen(
    slice: SearchSettingsSlice,
    onNavigateToSearchEngine: () -> Unit = {},
    onNavigateBack: () -> Unit,
    onToggleShowSearchSuggestions: (Boolean) -> Unit,
    onToggleShowRecentSearches: (Boolean) -> Unit,
    onToggleBangsEnabled: (Boolean) -> Unit = {},
    onToggleSearchBrowsingHistory: (Boolean) -> Unit = {},
    onToggleShowClipboardSuggestions: (Boolean) -> Unit = {},
    onToggleAutocompleteUrls: (Boolean) -> Unit = {},
    onToggleAutoOpenKeyboardOnLaunch: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_search_title),
        subtitle = stringResource(R.string.feature_settings_impl_root_search_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        val activeEngineLabel = if (slice.searchEngineId == SearchEngineId.CUSTOM) {
            slice.customSearchEngineName.ifBlank {
                stringResource(R.string.feature_settings_impl_search_custom)
            }
        } else {
            stringResource(slice.searchEngineId.presetLabelRes())
        }

        SettingsScrollableColumn(padding = padding) {
            SegmentedListItem(
                onClick = onNavigateToSearchEngine,
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                colors = itemColors,
                contentPadding = SettingsSegmentedContentPadding,
                supportingContent = {
                    Text(text = activeEngineLabel)
                },
            ) {
                Text(text = stringResource(R.string.feature_settings_impl_default_search_engine))
            }

            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_search_subsection_suggestions),
            ) {
                SegmentedListItem(
                    onClick = { onToggleShowSearchSuggestions(!slice.showSearchSuggestions) },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_show_search_suggestions_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.showSearchSuggestions,
                            onCheckedChange = onToggleShowSearchSuggestions,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_show_search_suggestions))
                }

                SegmentedListItem(
                    onClick = { onToggleShowRecentSearches(!slice.showRecentSearches) },
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 4),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_show_recent_searches_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.showRecentSearches,
                            onCheckedChange = onToggleShowRecentSearches,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_show_recent_searches))
                }

                SegmentedListItem(
                    onClick = { onToggleSearchBrowsingHistory(!slice.searchBrowsingHistory) },
                    shapes = ListItemDefaults.segmentedShapes(index = 2, count = 4),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_search_browsing_history_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.searchBrowsingHistory,
                            onCheckedChange = onToggleSearchBrowsingHistory,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_search_browsing_history))
                }

                SegmentedListItem(
                    onClick = { onToggleShowClipboardSuggestions(!slice.showClipboardSuggestions) },
                    shapes = ListItemDefaults.segmentedShapes(index = 3, count = 4),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_show_clipboard_suggestions_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.showClipboardSuggestions,
                            onCheckedChange = onToggleShowClipboardSuggestions,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_show_clipboard_suggestions))
                }
            }

            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_search_subsection_shortcuts),
            ) {
                SegmentedListItem(
                    onClick = { onToggleBangsEnabled(!slice.bangsEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_enable_bangs_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.bangsEnabled,
                            onCheckedChange = onToggleBangsEnabled,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_enable_bangs))
                }

                SegmentedListItem(
                    onClick = { onToggleAutocompleteUrls(!slice.autocompleteUrls) },
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_autocomplete_urls_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.autocompleteUrls,
                            onCheckedChange = onToggleAutocompleteUrls,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_autocomplete_urls))
                }

                SegmentedListItem(
                    onClick = { onToggleAutoOpenKeyboardOnLaunch(!slice.autoOpenKeyboardOnLaunch) },
                    shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_auto_open_keyboard_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.autoOpenKeyboardOnLaunch,
                            onCheckedChange = onToggleAutoOpenKeyboardOnLaunch,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_auto_open_keyboard))
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun SearchSettingsScreenPreview() {
    OopsTheme {
        OopsBackground {
            SearchSettingsScreen(
                slice = SearchSettingsSlice(),
                onNavigateBack = {},
                onToggleShowSearchSuggestions = {},
                onToggleShowRecentSearches = {},
            )
        }
    }
}
