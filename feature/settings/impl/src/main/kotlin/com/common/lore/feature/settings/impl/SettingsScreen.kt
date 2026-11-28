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
import com.common.lore.feature.settings.api.AppIconSettingsNavKey
import com.common.lore.feature.settings.api.AppearanceSettingsNavKey
import com.common.lore.feature.settings.api.AutoArchiveSettingsNavKey
import com.common.lore.feature.settings.api.ClearBrowsingDataSettingsNavKey
import com.common.lore.feature.settings.api.DohSettingsNavKey
import com.common.lore.feature.settings.api.GesturesSettingsNavKey
import com.common.lore.feature.settings.api.HttpsOnlySettingsNavKey
import com.common.lore.feature.settings.api.OpenLinksInAppsSettingsNavKey
import com.common.lore.feature.settings.api.SearchSettingsNavKey
import com.common.lore.feature.settings.api.SiteSettingsNavKey
import com.common.lore.feature.settings.api.TrackingProtectionSettingsNavKey
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun SettingsRoute(
    onNavigateTo: (NavKey) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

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
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "item-default-browser") {
                        SegmentedListItem(
                            onClick = onRequestDefaultBrowser,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                supportingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                leadingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                trailingContentColor = MaterialTheme.colorScheme.secondary,
                            ),
                            contentPadding = SettingsSegmentedContentPadding,
                            leadingContent = {
                                SettingsIconBadge(
                                    iconRes = LoreIcons.WindowFilled,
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
                                        painter = painterResource(LoreIcons.Check),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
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
                                        iconRes = LoreIcons.SearchFilled,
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
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.ColorFilled,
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
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.ShapesFilled,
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
                                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                                colors = itemColors,

                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.GestureFilled,
                                        seedColor = SettingsBadgeSeeds.Gestures,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_gestures_subtitle))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_gestures))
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
                                        iconRes = LoreIcons.ShieldLockFilled,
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
                                        iconRes = LoreIcons.ContentSettingsFilled,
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
                                onClick = {},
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
                                        iconRes = LoreIcons.ArchiveSettingsFilled,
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
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(
                                        iconRes = LoreIcons.OpenFilled,
                                        seedColor = SettingsBadgeSeeds.OpenLinksInApps,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.openLinksInAppsMode.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_open_links_in_apps))
                            }
                        }
                    }
                }
            }
        }
    }
}

private object SettingsBadgeSeeds {
    val DefaultBrowser = Color(0xFF2E7D32)
    val Search = Color(0xFF1976D2)
    val Appearance = Color(0xFF7B1FA2)
    val AppIcon = Color(0xFF5E35B1)
    val Gestures = Color(0xFFC2185B)
    val TrackingProtection = Color(0xFF3949AB)
    val HttpsOnly = Color(0xFF1E88E5)
    val Doh = Color(0xFF00838F)
    val SiteSettings = Color(0xFF00695C)
    val Archive = Color(0xFFEF6C00)
    val AutoArchive = Color(0xFFE65100)
    val ClearBrowsingData = Color(0xFFC62828)
    val OpenLinksInApps = Color(0xFF455A64)
}

@Composable
private fun appearanceSummary(
    userData: UserData,
    supportsDynamicColor: Boolean,
): String {
    val themeLabel = stringResource(userData.darkThemeConfig.labelRes())
    return if (supportsDynamicColor && userData.useDynamicColor) {
        "$themeLabel · ${stringResource(R.string.feature_settings_impl_dynamic_color)}"
    } else {
        themeLabel
    }
}

internal class SettingsUiStatePreviewParameterProvider : PreviewParameterProvider<SettingsUiState> {
    override val values: Sequence<SettingsUiState> = sequenceOf(
        SettingsUiState.Loading,
        SettingsUiState.Success(
            userData = LorePreviewParameterData.sampleUserData,
            isDefaultBrowser = false,
            supportsDynamicColor = true,
        ),
        SettingsUiState.Success(
            userData = LorePreviewParameterData.sampleUserData.copy(
                searchEngineId = SearchEngineId.CUSTOM,
                customSearchEngineName = "Startpage",
                customSearchEngineUrl = "https://www.startpage.com/sp/search?q=%s",
                useDynamicColor = true,
            ),
            isDefaultBrowser = true,
            supportsDynamicColor = true,
        ),
    )
}

@ThemePreviews
@Composable
private fun SettingsScreenPreview(
    @PreviewParameter(SettingsUiStatePreviewParameterProvider::class)
    uiState: SettingsUiState,
) {
    LoreTheme {
        LoreBackground {
            SettingsScreen(
                uiState = uiState,
                onNavigateTo = {},
                onNavigateBack = {},
                onRequestDefaultBrowser = {},
            )
        }
    }
}

@DevicePreviews
@Composable
private fun SettingsScreenDevicePreview() {
    LoreTheme {
        LoreBackground {
            SettingsScreen(
                uiState = SettingsUiStatePreviewParameterProvider().values.drop(1).first(),
                onNavigateTo = {},
                onNavigateBack = {},
                onRequestDefaultBrowser = {},
            )
        }
    }
}
