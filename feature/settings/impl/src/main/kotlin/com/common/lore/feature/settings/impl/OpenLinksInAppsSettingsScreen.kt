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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.OpenLinksInAppsMode
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun OpenLinksInAppsSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    OpenLinksInAppsSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectMode = viewModel::onSelectOpenLinksInAppsMode,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OpenLinksInAppsSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectMode: (OpenLinksInAppsMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_open_links_in_apps),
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
                val modes = OpenLinksInAppsMode.entries
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    item(key = "segment-open-links") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            modes.forEachIndexed { index, mode ->
                                val selected = uiState.userData.openLinksInAppsMode == mode
                                SegmentedListItem(
                                    selected = selected,
                                    onClick = { onSelectMode(mode) },
                                    shapes = ListItemDefaults.segmentedShapes(index = index, count = modes.size),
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
    }
}

@ThemePreviews
@Composable
private fun OpenLinksInAppsSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            OpenLinksInAppsSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectMode = {},
            )
        }
    }
}
