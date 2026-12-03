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
internal fun SearchSettingsRoute(
    onNavigateToSearchEngine: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SearchSettingsScreen(
        uiState = uiState,
        onNavigateToSearchEngine = onNavigateToSearchEngine,
        onNavigateBack = onNavigateBack,
        onToggleShowSearchSuggestions = viewModel::onToggleShowSearchSuggestions,
        onToggleShowRecentSearches = viewModel::onToggleShowRecentSearches,
        onToggleSearchBrowsingHistory = viewModel::onToggleSearchBrowsingHistory,
        onToggleSearchBookmarks = viewModel::onToggleSearchBookmarks,
        onToggleAutocompleteUrls = viewModel::onToggleAutocompleteUrls,
        onToggleShowClipboardSuggestions = viewModel::onToggleShowClipboardSuggestions,
        onToggleAutoOpenKeyboardOnLaunch = viewModel::onToggleAutoOpenKeyboardOnLaunch,
        onToggleBangsEnabled = viewModel::onToggleBangsEnabled,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchSettingsScreen(
    uiState: SettingsUiState,
    onNavigateToSearchEngine: () -> Unit = {},
    onNavigateBack: () -> Unit,
    onToggleShowSearchSuggestions: (Boolean) -> Unit,
    onToggleShowRecentSearches: (Boolean) -> Unit,
    onToggleSearchBrowsingHistory: (Boolean) -> Unit,
    onToggleSearchBookmarks: (Boolean) -> Unit = {},
    onToggleAutocompleteUrls: (Boolean) -> Unit,
    onToggleShowClipboardSuggestions: (Boolean) -> Unit = {},
    onToggleAutoOpenKeyboardOnLaunch: (Boolean) -> Unit = {},
    onToggleBangsEnabled: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_section_search),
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
                    item(key = "segment-search-engines") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_search_engines),
                        ) {
                            SegmentedListItem(
                                onClick = onNavigateToSearchEngine,
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                supportingContent = {
                                    Text(text = uiState.userData.activeSearchEngineLabel())
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_default_search_engine))
                            }
                        }
                    }

                    item(key = "segment-search-engine-suggestions") {
                        SettingsSectionGroup(
                            title = stringResource(
                                R.string.feature_settings_impl_section_search_engine_suggestions,
                            ),
                        ) {
                            SegmentedListItem(
                                onClick = {
                                    onToggleShowSearchSuggestions(!uiState.userData.showSearchSuggestions)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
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
                                        checked = uiState.userData.showSearchSuggestions,
                                        onCheckedChange = onToggleShowSearchSuggestions,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_show_search_suggestions))
                            }

                            SegmentedListItem(
                                onClick = {
                                    onToggleShowRecentSearches(!uiState.userData.showRecentSearches)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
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
                                        checked = uiState.userData.showRecentSearches,
                                        onCheckedChange = onToggleShowRecentSearches,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_show_recent_searches))
                            }
                        }
                    }

                    item(key = "segment-address-bar") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_address_bar),
                        ) {
                            SegmentedListItem(
                                onClick = {
                                    onToggleSearchBrowsingHistory(!uiState.userData.searchBrowsingHistory)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 6),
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
                                        checked = uiState.userData.searchBrowsingHistory,
                                        onCheckedChange = onToggleSearchBrowsingHistory,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_search_browsing_history))
                            }

                            SegmentedListItem(
                                onClick = {
                                    onToggleSearchBookmarks(!uiState.userData.searchBookmarks)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 6),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                supportingContent = {
                                    Text(
                                        text = stringResource(
                                            R.string.feature_settings_impl_search_bookmarks_subtitle,
                                        ),
                                    )
                                },
                                trailingContent = {
                                    SettingsSwitch(
                                        checked = uiState.userData.searchBookmarks,
                                        onCheckedChange = onToggleSearchBookmarks,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_search_bookmarks))
                            }

                            SegmentedListItem(
                                onClick = {
                                    onToggleAutocompleteUrls(!uiState.userData.autocompleteUrls)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 6),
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
                                        checked = uiState.userData.autocompleteUrls,
                                        onCheckedChange = onToggleAutocompleteUrls,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_autocomplete_urls))
                            }

                            SegmentedListItem(
                                onClick = {
                                    onToggleShowClipboardSuggestions(!uiState.userData.showClipboardSuggestions)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 3, count = 6),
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
                                        checked = uiState.userData.showClipboardSuggestions,
                                        onCheckedChange = onToggleShowClipboardSuggestions,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_show_clipboard_suggestions))
                            }

                            SegmentedListItem(
                                onClick = {
                                    onToggleAutoOpenKeyboardOnLaunch(
                                        !uiState.userData.autoOpenKeyboardOnLaunch,
                                    )
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 4, count = 6),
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
                                        checked = uiState.userData.autoOpenKeyboardOnLaunch,
                                        onCheckedChange = onToggleAutoOpenKeyboardOnLaunch,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_auto_open_keyboard))
                            }

                            SegmentedListItem(
                                onClick = {
                                    onToggleBangsEnabled(!uiState.userData.bangsEnabled)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 5, count = 6),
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
                                        checked = uiState.userData.bangsEnabled,
                                        onCheckedChange = onToggleBangsEnabled,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_enable_bangs))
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
private fun SearchSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            SearchSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onToggleShowSearchSuggestions = {},
                onToggleShowRecentSearches = {},
                onToggleSearchBrowsingHistory = {},
                onToggleAutocompleteUrls = {},
                onToggleAutoOpenKeyboardOnLaunch = {},
            )
        }
    }
}
