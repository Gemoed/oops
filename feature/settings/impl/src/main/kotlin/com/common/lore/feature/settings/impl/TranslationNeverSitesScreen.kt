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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun TranslationNeverSitesRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TranslationSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    TranslationNeverSitesScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onRemoveNeverTranslateSite = viewModel::onRemoveNeverTranslateSite,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TranslationNeverSitesScreen(
    uiState: TranslationSettingsUiState,
    onNavigateBack: () -> Unit,
    onRemoveNeverTranslateSite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_translations_never_sites_title),
        subtitle = stringResource(R.string.feature_settings_impl_translations_never_sites_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@SettingsSubPageScaffold
        }

        val sites = uiState.neverTranslateSites
        if (sites.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.feature_settings_impl_translations_never_sites_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@SettingsSubPageScaffold
        }

        val itemColors = settingsSegmentedColors()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(
                items = sites,
                key = { _, origin -> origin },
            ) { index, origin ->
                SegmentedListItem(
                    onClick = { onRemoveNeverTranslateSite(origin) },
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = sites.size),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    trailingContent = {
                        IconButton(onClick = { onRemoveNeverTranslateSite(origin) }) {
                            Icon(
                                painter = painterResource(LoreIcons.TrashCan),
                                contentDescription = stringResource(R.string.feature_settings_impl_translations_remove_site),
                            )
                        }
                    },
                ) {
                    Text(text = origin)
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun TranslationNeverSitesScreenPreview() {
    LoreTheme {
        LoreBackground {
            TranslationNeverSitesScreen(
                uiState = TranslationSettingsUiState(
                    isLoading = false,
                    neverTranslateSites = listOf("https://example.org", "https://news.ycombinator.com"),
                ),
                onNavigateBack = {},
                onRemoveNeverTranslateSite = {},
            )
        }
    }
}
