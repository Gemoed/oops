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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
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
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsPrimarySegmentedColors
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun TranslationSettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenNeverSites: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TranslationSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    TranslationSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onToggleOfferPopup = viewModel::onToggleOfferPopup,
        onOpenLanguages = onOpenLanguages,
        onOpenNeverSites = onOpenNeverSites,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TranslationSettingsScreen(
    uiState: TranslationSettingsUiState,
    onNavigateBack: () -> Unit,
    onToggleOfferPopup: (Boolean) -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenNeverSites: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_translations_title),
        subtitle = stringResource(R.string.feature_settings_impl_translations_subtitle),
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

        val itemColors = settingsSegmentedColors()
        val primaryColors = settingsPrimarySegmentedColors()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "section-translation-toggle") {
                SegmentedListItem(
                    checked = uiState.offerPopupEnabled,
                    onCheckedChange = onToggleOfferPopup,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    colors = primaryColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(text = stringResource(R.string.feature_settings_impl_translations_offer_popup_subtitle))
                    },
                    trailingContent = {
                        Switch(
                            checked = uiState.offerPopupEnabled,
                            onCheckedChange = null,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_translations_offer_popup))
                }
            }

            item(key = "section-translation-manage") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_translations_title),
                ) {
                    SegmentedListItem(
                        onClick = onOpenLanguages,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(text = stringResource(R.string.feature_settings_impl_translations_languages_subtitle))
                        },
                        trailingContent = {
                            Icon(
                                painter = painterResource(LoreIcons.ChevronRight),
                                contentDescription = null,
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_translations_languages_title))
                    }

                    SegmentedListItem(
                        onClick = onOpenNeverSites,
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(text = stringResource(R.string.feature_settings_impl_translations_never_sites_subtitle))
                        },
                        trailingContent = {
                            Icon(
                                painter = painterResource(LoreIcons.ChevronRight),
                                contentDescription = null,
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_translations_never_sites_title))
                    }
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun TranslationSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            TranslationSettingsScreen(
                uiState = TranslationSettingsUiState(
                    isLoading = false,
                    isSupported = true,
                    offerPopupEnabled = true,
                ),
                onNavigateBack = {},
                onToggleOfferPopup = {},
                onOpenLanguages = {},
                onOpenNeverSites = {},
            )
        }
    }
}
