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
package com.common.lore.feature.settings.impl.addressbar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun AddressBarSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddressBarSettingsViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    AddressBarSettingsScreen(
        slice = slice,
        onNavigateBack = onNavigateBack,
        onToggleSearchBrowsingHistory = viewModel::onToggleSearchBrowsingHistory,
        onToggleSearchBookmarks = viewModel::onToggleSearchBookmarks,
        onToggleShowClipboardSuggestions = viewModel::onToggleShowClipboardSuggestions,
        onToggleAutocompleteUrls = viewModel::onToggleAutocompleteUrls,
        onToggleAutoOpenKeyboardOnLaunch = viewModel::onToggleAutoOpenKeyboardOnLaunch,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AddressBarSettingsScreen(
    slice: AddressBarSlice,
    onNavigateBack: () -> Unit,
    onToggleSearchBrowsingHistory: (Boolean) -> Unit,
    onToggleSearchBookmarks: (Boolean) -> Unit,
    onToggleShowClipboardSuggestions: (Boolean) -> Unit,
    onToggleAutocompleteUrls: (Boolean) -> Unit,
    onToggleAutoOpenKeyboardOnLaunch: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_address_bar_title),
        subtitle = stringResource(R.string.feature_settings_impl_address_bar_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "segment-address-bar-suggestions") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_address_bar_subsection_suggestions),
                ) {
                    SegmentedListItem(
                        onClick = { onToggleSearchBrowsingHistory(!slice.searchBrowsingHistory) },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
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
                        onClick = { onToggleSearchBookmarks(!slice.searchBookmarks) },
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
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
                                checked = slice.searchBookmarks,
                                onCheckedChange = onToggleSearchBookmarks,
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_search_bookmarks))
                    }

                    SegmentedListItem(
                        onClick = { onToggleShowClipboardSuggestions(!slice.showClipboardSuggestions) },
                        shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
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
            }

            item(key = "segment-address-bar-typing") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_address_bar_subsection_typing),
                ) {
                    SegmentedListItem(
                        onClick = { onToggleAutocompleteUrls(!slice.autocompleteUrls) },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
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
                }
            }

            item(key = "segment-address-bar-startup") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_address_bar_subsection_startup),
                ) {
                    SegmentedListItem(
                        onClick = { onToggleAutoOpenKeyboardOnLaunch(!slice.autoOpenKeyboardOnLaunch) },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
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
}

@ThemePreviews
@Composable
private fun AddressBarSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            AddressBarSettingsScreen(
                slice = AddressBarSlice(),
                onNavigateBack = {},
                onToggleSearchBrowsingHistory = {},
                onToggleSearchBookmarks = {},
                onToggleShowClipboardSuggestions = {},
                onToggleAutocompleteUrls = {},
                onToggleAutoOpenKeyboardOnLaunch = {},
            )
        }
    }
}
