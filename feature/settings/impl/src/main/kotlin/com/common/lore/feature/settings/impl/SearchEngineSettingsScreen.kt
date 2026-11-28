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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.graphics.Color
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
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.AddSearchEngineDialog
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

private val PRESET_ENGINES = listOf(
    SearchEngineId.GOOGLE,
    SearchEngineId.DUCKDUCKGO,
    SearchEngineId.KAGI,
    SearchEngineId.BRAVE,
    SearchEngineId.PERPLEXITY,
)

@Composable
internal fun SearchEngineSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SearchEngineSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectSearchEngine = viewModel::onSelectSearchEngine,
        onOpenAddSearchEngineDialog = viewModel::onOpenAddSearchEngineDialog,
        onDismissAddSearchEngineDialog = viewModel::onDismissAddSearchEngineDialog,
        onAddCustomSearchEngine = viewModel::onAddCustomSearchEngine,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchEngineSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectSearchEngine: (SearchEngineId) -> Unit,
    onOpenAddSearchEngineDialog: () -> Unit,
    onDismissAddSearchEngineDialog: () -> Unit,
    onAddCustomSearchEngine: (name: String, url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_search_engine),
        subtitle = stringResource(R.string.feature_settings_impl_default_search_engine),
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
                val hasCustomEngine = uiState.userData.customSearchEngineUrl.isNotBlank()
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
                                val selected = uiState.userData.searchEngineId == engine
                                val label = if (engine == SearchEngineId.CUSTOM) {
                                    uiState.userData.customSearchEngineName.ifBlank {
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
                                                androidx.compose.material3.LocalContentColor.current
                                            },
                                        )
                                    },
                                    trailingContent = {
                                        RadioButton(selected = selected, onClick = null)
                                    },
                                    supportingContent = if (engine == SearchEngineId.CUSTOM) {
                                        {
                                            Text(
                                                text = uiState.userData.customSearchEngineUrl,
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
                            onClick = onOpenAddSearchEngineDialog,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = itemColors,

                            contentPadding = SettingsSegmentedContentPadding,
                            leadingContent = {
                                SettingsIconBadge(iconRes = LoreIcons.Add)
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
                        onConfirmAdd = onAddCustomSearchEngine,
                        onDismiss = onDismissAddSearchEngineDialog,
                    )
                }
            }
        }
    }
}

private fun SearchEngineId.iconRes(): Int = when (this) {
    SearchEngineId.GOOGLE -> LoreIcons.LogoGoogle
    SearchEngineId.DUCKDUCKGO -> LoreIcons.LogoDuckDuckGo
    SearchEngineId.KAGI -> LoreIcons.LogoKagi
    SearchEngineId.BRAVE -> LoreIcons.LogoBrave
    SearchEngineId.PERPLEXITY -> LoreIcons.LogoPerplexity
    SearchEngineId.CUSTOM -> LoreIcons.Search
}

private fun SearchEngineId.isMultiColorLogo(): Boolean = when (this) {
    SearchEngineId.GOOGLE,
    SearchEngineId.DUCKDUCKGO,
    SearchEngineId.BRAVE,
    SearchEngineId.PERPLEXITY,
    -> true

    SearchEngineId.KAGI,
    SearchEngineId.CUSTOM,
    -> false
}

@ThemePreviews
@Composable
private fun SearchEngineSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            SearchEngineSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData.copy(
                        searchEngineId = SearchEngineId.CUSTOM,
                        customSearchEngineName = "Startpage",
                        customSearchEngineUrl = "https://www.startpage.com/sp/search?q=%s",
                    ),
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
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
