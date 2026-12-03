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
package com.common.lore.feature.settings.impl.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.feature.settings.impl.PRESET_ENGINES
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.AddSearchEngineDialog
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import com.common.lore.feature.settings.impl.iconRes
import com.common.lore.feature.settings.impl.isMultiColorLogo
import com.common.lore.feature.settings.impl.presetLabelRes

@Composable
internal fun SearchEngineSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SearchEngineSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectSearchEngine = viewModel::onSelectSearchEngine,
        onOpenAddSearchEngineDialog = viewModel::onOpenAddSearchEngineDialog,
        onDismissAddSearchEngineDialog = viewModel::onDismissAddSearchEngineDialog,
        onAddCustomSearchEngine = viewModel::onAddCustomSearchEngine,
        onClearSearchEngineErrors = viewModel::onClearAddSearchEngineErrors,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchEngineSettingsScreen(
    uiState: SearchSettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectSearchEngine: (SearchEngineId) -> Unit,
    onOpenAddSearchEngineDialog: () -> Unit,
    onDismissAddSearchEngineDialog: () -> Unit,
    onAddCustomSearchEngine: (name: String, url: String) -> Unit,
    modifier: Modifier = Modifier,
    onClearSearchEngineErrors: () -> Unit = {},
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_search_engine),
        subtitle = stringResource(R.string.feature_settings_impl_default_search_engine),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        val slice = uiState.slice
        var editingCustomEngine by remember { mutableStateOf(false) }
        val hasCustomEngine = slice.customSearchEngineUrl.isNotBlank()
        val displayedEngines = if (hasCustomEngine) {
            PRESET_ENGINES + SearchEngineId.CUSTOM
        } else {
            PRESET_ENGINES
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "segment-engines") {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    displayedEngines.forEachIndexed { index, engine ->
                        val selected = slice.searchEngineId == engine
                        val label = if (engine == SearchEngineId.CUSTOM) {
                            slice.customSearchEngineName.ifBlank {
                                stringResource(R.string.feature_settings_impl_search_custom)
                            }
                        } else {
                            stringResource(engine.presetLabelRes())
                        }

                        SegmentedListItem(
                            selected = selected,
                            onClick = { onSelectSearchEngine(engine) },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = displayedEngines.size,
                            ),
                            colors = itemColors,
                            contentPadding = SettingsSegmentedContentPadding,
                            leadingContent = {
                                SettingsIconBadge(
                                    iconRes = engine.iconRes(),
                                    tint = if (engine.isMultiColorLogo()) {
                                        Color.Unspecified
                                    } else {
                                        LocalContentColor.current
                                    },
                                )
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (engine == SearchEngineId.CUSTOM) {
                                        IconButton(
                                            onClick = {
                                                editingCustomEngine = true
                                                onOpenAddSearchEngineDialog()
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(LoreIcons.SettingsSliderHorFilled),
                                                contentDescription = stringResource(
                                                    R.string.feature_settings_impl_search_engine_edit_title,
                                                ),
                                            )
                                        }
                                    }
                                    RadioButton(selected = selected, onClick = null)
                                }
                            },
                            supportingContent = if (engine == SearchEngineId.CUSTOM) {
                                {
                                    Text(
                                        text = slice.customSearchEngineUrl,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                null
                            },
                        ) {
                            Text(text = label)
                        }
                    }
                }
            }

            item(key = "segment-add-engine") {
                SegmentedListItem(
                    onClick = {
                        editingCustomEngine = false
                        onOpenAddSearchEngineDialog()
                    },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    leadingContent = {
                        SettingsIconBadge(iconRes = LoreIcons.Plus)
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_add_search_engine))
                }
            }
        }

        if (uiState.isAddSearchEngineDialogOpen) {
            AddSearchEngineDialog(
                nameError = uiState.addSearchEngineNameError,
                urlError = uiState.addSearchEngineUrlError,
                initialName = if (editingCustomEngine) slice.customSearchEngineName else "",
                initialUrl = if (editingCustomEngine) slice.customSearchEngineUrl else "",
                isEditing = editingCustomEngine,
                onClearErrors = onClearSearchEngineErrors,
                onConfirmAdd = onAddCustomSearchEngine,
                onDismiss = onDismissAddSearchEngineDialog,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SearchEngineSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            SearchEngineSettingsScreen(
                uiState = SearchSettingsUiState(
                    slice = SearchSettingsSlice(
                        searchEngineId = SearchEngineId.CUSTOM,
                        customSearchEngineName = "Startpage",
                        customSearchEngineUrl = "https://www.startpage.com/sp/search?q=%s",
                    ),
                ),
                onNavigateBack = {},
                onSelectSearchEngine = {},
                onOpenAddSearchEngineDialog = {},
                onDismissAddSearchEngineDialog = {},
                onAddCustomSearchEngine = { _, _ -> },
            )
        }
    }
}
