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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.UserData
import com.common.lore.core.ui.DevicePreviews
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.api.AppearanceSettingsNavKey
import com.common.lore.feature.settings.api.DeveloperOptionsSettingsNavKey
import com.common.lore.feature.settings.api.HelpAndSettingsNavKey
import com.common.lore.feature.settings.api.PrivacySecuritySettingsNavKey
import com.common.lore.feature.settings.api.SearchSettingsNavKey
import com.common.lore.feature.settings.api.TabsAndBrowsingSettingsNavKey
import com.common.lore.feature.settings.api.WebsitesSettingsNavKey
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsPrimarySegmentedColors
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun SettingsRoute(
    onNavigateTo: (NavKey) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.onRefreshDefaultBrowserStatus()
    }

    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.onRefreshDefaultBrowserStatus()
    }

    SettingsScreen(
        uiState = uiState,
        onNavigateTo = onNavigateTo,
        onNavigateBack = onNavigateBack,
        onRequestDefaultBrowser = {
            defaultBrowserLauncher.launch(viewModel.createDefaultBrowserIntent())
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsScreen(
    uiState: SettingsUiState,
    onNavigateTo: (NavKey) -> Unit,
    onNavigateBack: () -> Unit,
    onRequestDefaultBrowser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_title),
        onNavigateBack = onNavigateBack,
        isRoot = true,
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
                    item(key = "item-default-browser") {
                        SegmentedListItem(
                            onClick = onRequestDefaultBrowser,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = settingsPrimarySegmentedColors(),
                            contentPadding = SettingsSegmentedContentPadding,
                            leadingContent = {
                                SettingsIconBadge(
                                    iconRes = LoreIcons.Window,
                                    seedColor = SettingsBadgeSeeds.DefaultBrowser,
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = stringResource(
                                        if (uiState.isDefaultBrowser) {
                                            R.string.feature_settings_impl_default_browser_is_default
                                        } else {
                                            R.string.feature_settings_impl_default_browser_not_default
                                        },
                                    ),
                                )
                            },
                            trailingContent = if (uiState.isDefaultBrowser) {
                                {
                                    Icon(
                                        painter = painterResource(LoreIcons.Checkmark),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else {
                                null
                            },
                        ) {
                            Text(text = stringResource(R.string.feature_settings_impl_default_browser))
                        }
                    }

                    item(key = "group-everyday-settings") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(SearchSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 5),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.SearchIntelligence,
                                        seedColor = SettingsBadgeSeeds.Search,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_root_search_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_root_search_title))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(AppearanceSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 5),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.PaintBrushFilled,
                                        seedColor = SettingsBadgeSeeds.Appearance,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = stringResource(
                                            R.string.feature_settings_impl_root_appearance_subtitle,
                                        ),
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_root_appearance_title))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(PrivacySecuritySettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 5),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.ShieldFilled,
                                        seedColor = SettingsBadgeSeeds.TrackingProtection,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_root_privacy_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_root_privacy_title))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(WebsitesSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 3, count = 5),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.SettingsSliderHorFilled,
                                        seedColor = SettingsBadgeSeeds.SiteSettings,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_root_websites_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_root_websites_title))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(TabsAndBrowsingSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 4, count = 5),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.ArchiveFilled,
                                        seedColor = SettingsBadgeSeeds.AutoArchive,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_root_tabs_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_root_tabs_title))
                            }
                        }
                    }

                    item(key = "group-advanced-about") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(DeveloperOptionsSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.SettingsGearFilled,
                                        seedColor = SettingsBadgeSeeds.DeveloperOptions,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_root_advanced_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_root_advanced_title))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(HelpAndSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.QuestionmarkCircleFilled,
                                        seedColor = SettingsBadgeSeeds.HelpAndSettings,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = stringResource(
                                            R.string.feature_settings_impl_help_and_settings_subtitle,
                                        ),
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_help_and_settings))
                            }
                        }
                    }
                }
            }
        }
    }
}
