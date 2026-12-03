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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import com.common.lore.feature.extensions.api.ExtensionsNavKey
import com.common.lore.feature.settings.api.AppIconSettingsNavKey
import com.common.lore.feature.settings.api.AppearanceSettingsNavKey
import com.common.lore.feature.settings.api.ArchiveSettingsNavKey
import com.common.lore.feature.settings.api.AutoArchiveSettingsNavKey
import com.common.lore.feature.settings.api.ClearBrowsingDataSettingsNavKey
import com.common.lore.feature.settings.api.DeveloperOptionsSettingsNavKey
import com.common.lore.feature.settings.api.DohSettingsNavKey
import com.common.lore.feature.settings.api.GesturesSettingsNavKey
import com.common.lore.feature.settings.api.HelpAndSettingsNavKey
import com.common.lore.feature.settings.api.HttpsOnlySettingsNavKey
import com.common.lore.feature.settings.api.OpenLinksInAppsSettingsNavKey
import com.common.lore.feature.settings.api.SearchSettingsNavKey
import com.common.lore.feature.settings.api.SiteSettingsNavKey
import com.common.lore.feature.settings.api.TrackingProtectionSettingsNavKey
import com.common.lore.feature.settings.api.TranslationSettingsNavKey
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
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

                    item(key = "group-search") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_search),
                        ) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(SearchSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.SearchIntelligence,
                                        seedColor = SettingsBadgeSeeds.Search,
                                    )
                                },
                                supportingContent = {
                                    Text(text = uiState.userData.activeSearchEngineLabel())
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_section_search))
                            }
                        }
                    }

                    item(key = "group-customize") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_customize),
                        ) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(AppearanceSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 5),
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
                                        text = appearanceSummary(
                                            userData = uiState.userData,
                                            supportsDynamicColor = uiState.supportsDynamicColor,
                                        ),
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_section_appearance))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(AppIconSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 5),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.FormsCircleSquareFilled,
                                        seedColor = SettingsBadgeSeeds.AppIcon,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.appIcon.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_app_icon))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(GesturesSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 5),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.PointerFilled,
                                        seedColor = SettingsBadgeSeeds.Gestures,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_gestures_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_gestures))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(ExtensionsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 3, count = 5),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.PuzzleFilled,
                                        seedColor = SettingsBadgeSeeds.Extensions,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_extensions_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_extensions))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(TranslationSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 4, count = 5),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.Translate,
                                        seedColor = SettingsBadgeSeeds.Translations,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_translations_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_translations_title))
                            }
                        }
                    }

                    item(key = "group-privacy-security") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_privacy_security),
                        ) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(TrackingProtectionSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.ShieldFilled,
                                        seedColor = SettingsBadgeSeeds.TrackingProtection,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.trackingProtectionLevel.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_tracking_protection))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(HttpsOnlySettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 4),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.ShieldCheckFilled,
                                        seedColor = SettingsBadgeSeeds.HttpsOnly,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.httpsOnlyMode.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_https_only_mode))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(DohSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 4),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.ServerFilled,
                                        seedColor = SettingsBadgeSeeds.Doh,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.dohProtectionLevel.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_doh))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(SiteSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 3, count = 4),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.SettingsSliderHorFilled,
                                        seedColor = SettingsBadgeSeeds.SiteSettings,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_site_settings_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_site_settings))
                            }
                        }
                    }

                    item(key = "group-tabs") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_tabs),
                        ) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(ArchiveSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.ArchiveFilled,
                                        seedColor = SettingsBadgeSeeds.Archive,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_archive_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_archive))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(AutoArchiveSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.BroomSparkleFilled,
                                        seedColor = SettingsBadgeSeeds.AutoArchive,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.autoArchiveDuration.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_auto_archive))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(ClearBrowsingDataSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.BroomFilled,
                                        seedColor = SettingsBadgeSeeds.ClearBrowsingData,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_clear_browsing_data_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_clear_browsing_data))
                            }
                        }
                    }

                    item(key = "group-system") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_system),
                        ) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(OpenLinksInAppsSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.SquareArrowTopRight,
                                        seedColor = SettingsBadgeSeeds.OpenLinksInApps,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.openLinksInAppsMode.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_open_links_in_apps))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(DeveloperOptionsSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.SettingsGearFilled,
                                        seedColor = SettingsBadgeSeeds.DeveloperOptions,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = stringResource(
                                            R.string.feature_settings_impl_developer_options_subtitle,
                                        ),
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_developer_options))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(HelpAndSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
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
