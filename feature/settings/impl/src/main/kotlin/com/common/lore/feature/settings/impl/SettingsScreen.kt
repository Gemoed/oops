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
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.common.lore.feature.settings.api.AutoArchiveSettingsNavKey
import com.common.lore.feature.settings.api.ClearBrowsingDataSettingsNavKey
import com.common.lore.feature.settings.api.SearchEngineSettingsNavKey
import com.common.lore.feature.settings.api.TrackingProtectionSettingsNavKey
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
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
                    item(key = "group-search") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_search),
                        ) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(SearchEngineSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = itemColors,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.IconSearchIntelligence)
                                },
                                supportingContent = {
                                    Text(text = uiState.userData.activeSearchEngineLabel())
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_search_engine))
                            }
                        }
                    }

                    item(key = "group-appearance") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_appearance),
                        ) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(AppearanceSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = itemColors,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.IconColorPalette3)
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
                        }
                    }

                    item(key = "group-privacy-tabs") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_section_privacy),
                        ) {
                            SegmentedListItem(
                                onClick = { onNavigateTo(TrackingProtectionSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                                colors = itemColors,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.IconShieldCheck3)
                                },
                                supportingContent = {
                                    Text(text = stringResource(uiState.userData.trackingProtectionLevel.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_tracking_protection))
                            }

                            SegmentedListItem(
                                onClick = { onNavigateTo(AutoArchiveSettingsNavKey) },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                                colors = itemColors,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.IconArchive1Filled)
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
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.IconBroomFilled)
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
                                onClick = onRequestDefaultBrowser,
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = itemColors,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.IconStudioDisplay)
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
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_default_browser))
                            }
                        }
                    }
                }
            }
        }
    }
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
