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
package com.common.lore.feature.settings.impl.root

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberContainedSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsSearchBarWithOverlay(
    supportsDynamicColor: Boolean,
    onSearchAction: (SettingsSearchAction) -> Unit,
    modifier: Modifier = Modifier,
    searchBarState: SearchBarState = rememberContainedSearchBarState(),
    textFieldState: TextFieldState = rememberTextFieldState(),
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val searchBarColors = SearchBarDefaults.containedColors(state = searchBarState)
    val availability = remember(supportsDynamicColor) {
        SettingsAvailabilityContext(supportsDynamicColor = supportsDynamicColor)
    }
    val hasQuery by remember(textFieldState) {
        derivedStateOf { textFieldState.text.isNotEmpty() }
    }
    val searchUiState by remember(textFieldState, availability, context) {
        derivedStateOf {
            SettingsSearchIndex.search(
                query = textFieldState.text.toString(),
                availability = availability,
                resolveString = context::getString,
            )
        }
    }

    val inputField: @Composable () -> Unit = {
        SearchBarDefaults.InputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            onSearch = {
                val firstResult = (searchUiState as? SettingsSearchUiState.Results)
                    ?.groups
                    ?.firstOrNull()
                    ?.items
                    ?.firstOrNull()
                if (firstResult != null) {
                    coroutineScope.launch {
                        searchBarState.animateToCollapsed()
                        textFieldState.clearText()
                        onSearchAction(firstResult.action)
                    }
                }
            },
            placeholder = {
                Text(
                    text = stringResource(
                        if (searchBarState.currentValue == SearchBarValue.Expanded) {
                            R.string.feature_settings_impl_search_empty_prompt
                        } else {
                            R.string.feature_settings_impl_search_bar_placeholder
                        },
                    ),
                )
            },
            leadingIcon = {
                if (searchBarState.currentValue == SearchBarValue.Expanded) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                searchBarState.animateToCollapsed()
                                textFieldState.clearText()
                            }
                        },
                    ) {
                        Icon(
                            painter = painterResource(LoreIcons.ChevronLeft),
                            contentDescription = stringResource(R.string.feature_settings_impl_navigate_back),
                        )
                    }
                } else {
                    Icon(
                        painter = painterResource(LoreIcons.MagnifyingGlass),
                        contentDescription = null,
                    )
                }
            },
            trailingIcon = if (searchBarState.currentValue == SearchBarValue.Expanded && hasQuery) {
                {
                    IconButton(onClick = { textFieldState.clearText() }) {
                        Icon(
                            painter = painterResource(LoreIcons.Cross),
                            contentDescription = stringResource(R.string.feature_settings_impl_clear_text_field),
                        )
                    }
                }
            } else {
                null
            },
            colors = searchBarColors.inputFieldColors,
        )
    }

    SearchBar(
        state = searchBarState,
        inputField = inputField,
        colors = searchBarColors,
        modifier = modifier.fillMaxWidth(),
    )

    ExpandedFullScreenContainedSearchBar(
        state = searchBarState,
        inputField = inputField,
        colors = searchBarColors,
    ) {
        SettingsSearchResultsContent(
            searchUiState = searchUiState,
            onSelectEntry = { entry ->
                coroutineScope.launch {
                    searchBarState.animateToCollapsed()
                    textFieldState.clearText()
                    onSearchAction(entry.action)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsSearchResultsContent(
    searchUiState: SettingsSearchUiState,
    onSelectEntry: (SettingsSearchEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (searchUiState) {
        SettingsSearchUiState.EmptyPrompt -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painter = painterResource(LoreIcons.MagnifyingGlass),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = stringResource(R.string.feature_settings_impl_search_empty_prompt),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        SettingsSearchUiState.NoResults -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.feature_settings_impl_search_no_results),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.feature_settings_impl_search_no_results_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        is SettingsSearchUiState.Results -> {
            val itemColors = settingsSegmentedColors()
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = settingsLazyListContentPadding(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                items(
                    items = searchUiState.groups,
                    key = { it.section.name },
                ) { group ->
                    SettingsSectionGroup(
                        title = stringResource(group.sectionTitleRes),
                    ) {
                        group.items.forEachIndexed { index, entry ->
                            SegmentedListItem(
                                onClick = { onSelectEntry(entry) },
                                shapes = ListItemDefaults.segmentedShapes(
                                    index = index,
                                    count = group.items.size,
                                ),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                supportingContent = entry.subtitleRes?.let { subtitleId ->
                                    { Text(text = stringResource(subtitleId)) }
                                },
                            ) {
                                Text(text = stringResource(entry.titleRes))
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
private fun SettingsSearchEmptyPromptPreview() {
    LoreTheme {
        LoreBackground {
            SettingsSearchResultsContent(
                searchUiState = SettingsSearchUiState.EmptyPrompt,
                onSelectEntry = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SettingsSearchNoResultsPreview() {
    LoreTheme {
        LoreBackground {
            SettingsSearchResultsContent(
                searchUiState = SettingsSearchUiState.NoResults,
                onSelectEntry = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SettingsSearchResultsPreview() {
    LoreTheme {
        LoreBackground {
            val sampleGroup = SettingsSearchResultGroup(
                section = SettingsRootSection.WEBSITES,
                sectionTitleRes = SettingsRootSection.WEBSITES.titleRes,
                items = SettingsSearchIndex.entries.filter {
                    it.section == SettingsRootSection.WEBSITES
                }.take(3),
            )
            SettingsSearchResultsContent(
                searchUiState = SettingsSearchUiState.Results(groups = listOf(sampleGroup)),
                onSelectEntry = {},
            )
        }
    }
}
