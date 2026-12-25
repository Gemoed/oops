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

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.data.CustomSearchEngine
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.telemetry.SettingsPane
import com.common.oops.feature.settings.impl.PRESET_ENGINES
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.AddSearchEngineDialog
import com.common.oops.feature.settings.impl.components.SettingsIconBadge
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors
import com.common.oops.feature.settings.impl.iconRes
import com.common.oops.feature.settings.impl.isMultiColorLogo
import com.common.oops.feature.settings.impl.presetLabelRes

@Composable
internal fun SearchEngineSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onPaneOpened(SettingsPane.SEARCH_ENGINE)
    }

    SearchEngineSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectSearchEngine = viewModel::onSelectSearchEngine,
        onOpenAddSearchEngineDialog = viewModel::onOpenAddSearchEngineDialog,
        onOpenEditCustomEngineDialog = viewModel::onOpenEditCustomEngineDialog,
        onDismissAddSearchEngineDialog = viewModel::onDismissAddSearchEngineDialog,
        onSaveCustomSearchEngine = viewModel::onSaveCustomSearchEngine,
        onDeleteCustomSearchEngine = viewModel::onDeleteCustomSearchEngine,
        onClearSearchEngineErrors = viewModel::onClearAddSearchEngineErrors,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchEngineSettingsScreen(
    uiState: SearchSettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectSearchEngine: (SearchEngineId, String?) -> Unit,
    onOpenAddSearchEngineDialog: () -> Unit,
    onDismissAddSearchEngineDialog: () -> Unit,
    onSaveCustomSearchEngine: (name: String, url: String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenEditCustomEngineDialog: (String) -> Unit = {},
    onDeleteCustomSearchEngine: (String) -> Unit = {},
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
        var menuEngineId by remember { mutableStateOf<String?>(null) }
        val editingEngine = uiState.editingCustomEngineId?.let { id ->
            slice.customSearchEngines.firstOrNull { it.id == id }
        }

        SettingsScrollableColumn(padding = padding) {
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                PRESET_ENGINES.forEachIndexed { index, engine ->
                    val selected = slice.searchEngineId == engine
                    SegmentedListItem(
                        selected = selected,
                        onClick = { onSelectSearchEngine(engine, null) },
                        shapes = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = PRESET_ENGINES.size,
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
                            RadioButton(selected = selected, onClick = null)
                        },
                    ) {
                        Text(text = stringResource(engine.presetLabelRes()))
                    }
                }
            }

            if (slice.customSearchEngines.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    slice.customSearchEngines.forEach { engine ->
                        key(engine.id) {
                            CustomSearchEngineRow(
                                engine = engine,
                                selected = slice.searchEngineId == SearchEngineId.CUSTOM &&
                                    slice.selectedCustomSearchEngineId == engine.id,
                                menuExpanded = menuEngineId == engine.id,
                                onClick = { onSelectSearchEngine(SearchEngineId.CUSTOM, engine.id) },
                                onLongClick = { menuEngineId = engine.id },
                                onDismissMenu = { menuEngineId = null },
                                onEdit = {
                                    menuEngineId = null
                                    onOpenEditCustomEngineDialog(engine.id)
                                },
                                onDelete = {
                                    menuEngineId = null
                                    onDeleteCustomSearchEngine(engine.id)
                                },
                            )
                        }
                    }
                }
            }

            SegmentedListItem(
                onClick = onOpenAddSearchEngineDialog,
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                colors = itemColors,
                contentPadding = SettingsSegmentedContentPadding,
                leadingContent = {
                    SettingsIconBadge(iconRes = OopsIcons.Add)
                },
            ) {
                Text(text = stringResource(R.string.feature_settings_impl_add_search_engine))
            }
        }

        if (uiState.isAddSearchEngineDialogOpen) {
            key(uiState.editingCustomEngineId) {
                AddSearchEngineDialog(
                    nameError = uiState.addSearchEngineNameError,
                    urlError = uiState.addSearchEngineUrlError,
                    initialName = editingEngine?.name.orEmpty(),
                    initialUrl = editingEngine?.urlTemplate.orEmpty(),
                    isEditing = uiState.isEditingCustomEngine,
                    onClearErrors = onClearSearchEngineErrors,
                    onConfirmAdd = onSaveCustomSearchEngine,
                    onDismiss = onDismissAddSearchEngineDialog,
                )
            }
        }
    }
}

@Composable
private fun CustomSearchEngineRow(
    engine: CustomSearchEngine,
    selected: Boolean,
    menuExpanded: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDismissMenu: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val engineLabel = engine.name.ifBlank {
        stringResource(R.string.feature_settings_impl_search_custom)
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    role = Role.RadioButton,
                )
                .semantics { this.selected = selected },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SettingsSegmentedContentPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsIconBadge(
                    iconRes = OopsIcons.Globe,
                    tint = LocalContentColor.current,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = engineLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = engine.urlTemplate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        painter = painterResource(OopsIcons.Edit),
                        contentDescription = stringResource(
                            R.string.feature_settings_impl_search_engine_edit_for,
                            engineLabel,
                        ),
                        modifier = Modifier.size(24.dp),
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        painter = painterResource(OopsIcons.Delete),
                        contentDescription = stringResource(
                            R.string.feature_settings_impl_search_engine_delete_for,
                            engineLabel,
                        ),
                        modifier = Modifier.size(24.dp),
                    )
                }
                RadioButton(selected = selected, onClick = null)
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = onDismissMenu,
        ) {
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.feature_settings_impl_search_engine_edit)) },
                onClick = onEdit,
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.feature_settings_impl_search_engine_delete)) },
                onClick = onDelete,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SearchEngineSettingsScreenPreview() {
    OopsTheme {
        OopsBackground {
            SearchEngineSettingsScreen(
                uiState = SearchSettingsUiState(
                    slice = SearchSettingsSlice(
                        searchEngineId = SearchEngineId.CUSTOM,
                        customSearchEngines = listOf(
                            CustomSearchEngine(
                                id = "engine-1",
                                name = "Startpage",
                                urlTemplate = "https://www.startpage.com/sp/search?q=%s",
                            ),
                            CustomSearchEngine(
                                id = "engine-2",
                                name = "Ecosia",
                                urlTemplate = "https://www.ecosia.org/search?q=%s",
                            ),
                        ),
                        selectedCustomSearchEngineId = "engine-1",
                    ),
                ),
                onNavigateBack = {},
                onSelectSearchEngine = { _, _ -> },
                onOpenAddSearchEngineDialog = {},
                onDismissAddSearchEngineDialog = {},
                onSaveCustomSearchEngine = { _, _ -> },
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SearchEngineSettingsScreenEditDialogPreview() {
    OopsTheme {
        OopsBackground {
            SearchEngineSettingsScreen(
                uiState = SearchSettingsUiState(
                    slice = SearchSettingsSlice(
                        searchEngineId = SearchEngineId.CUSTOM,
                        customSearchEngines = listOf(
                            CustomSearchEngine(
                                id = "engine-1",
                                name = "Startpage",
                                urlTemplate = "https://www.startpage.com/sp/search?q=%s",
                            ),
                        ),
                        selectedCustomSearchEngineId = "engine-1",
                    ),
                    isAddSearchEngineDialogOpen = true,
                    editingCustomEngineId = "engine-1",
                    addSearchEngineNameError = true,
                    addSearchEngineUrlError = CustomSearchUrlError.MISSING_PLACEHOLDER,
                ),
                onNavigateBack = {},
                onSelectSearchEngine = { _, _ -> },
                onOpenAddSearchEngineDialog = {},
                onDismissAddSearchEngineDialog = {},
                onSaveCustomSearchEngine = { _, _ -> },
            )
        }
    }
}
