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
package com.common.oops.feature.settings.impl.sitesettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.SettingsSwitch
import com.common.oops.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun GlobalSiteSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GlobalSiteSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    GlobalSiteSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onToggleAdBlock = viewModel::onToggleAdBlock,
        onToggleForceDarkTheme = viewModel::onToggleForceDarkTheme,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GlobalSiteSettingsScreen(
    uiState: GlobalSiteSettingsUiState,
    onNavigateBack: () -> Unit,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleForceDarkTheme: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_global_site_settings_title),
        subtitle = stringResource(R.string.feature_settings_impl_global_site_settings_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item(key = "item-global-ad-block", contentType = "toggle_row") {
                SegmentedListItem(
                    onClick = { onToggleAdBlock(!uiState.adBlockEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    leadingContent = {
                        Icon(
                            painter = painterResource(OopsIcons.Block),
                            contentDescription = null,
                        )
                    },
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_global_site_settings_block_ads_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = uiState.adBlockEnabled,
                            onCheckedChange = onToggleAdBlock,
                        )
                    },
                ) {
                    Text(
                        text = stringResource(
                            R.string.feature_settings_impl_global_site_settings_block_ads_title,
                        ),
                    )
                }
            }

            item(key = "item-global-force-dark", contentType = "toggle_row") {
                SegmentedListItem(
                    onClick = { onToggleForceDarkTheme(!uiState.forceDarkThemeEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    leadingContent = {
                        Icon(
                            painter = painterResource(OopsIcons.DarkMode),
                            contentDescription = null,
                        )
                    },
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_global_site_settings_force_dark_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = uiState.forceDarkThemeEnabled,
                            onCheckedChange = onToggleForceDarkTheme,
                        )
                    },
                ) {
                    Text(
                        text = stringResource(
                            R.string.feature_settings_impl_global_site_settings_force_dark_title,
                        ),
                    )
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun GlobalSiteSettingsScreenDefaultPreview() {
    OopsTheme {
        OopsBackground {
            GlobalSiteSettingsScreen(
                uiState = GlobalSiteSettingsUiState(
                    adBlockEnabled = true,
                    forceDarkThemeEnabled = false,
                ),
                onNavigateBack = {},
                onToggleAdBlock = {},
                onToggleForceDarkTheme = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun GlobalSiteSettingsScreenPausedAdsForceDarkPreview() {
    OopsTheme {
        OopsBackground {
            GlobalSiteSettingsScreen(
                uiState = GlobalSiteSettingsUiState(
                    adBlockEnabled = false,
                    forceDarkThemeEnabled = true,
                ),
                onNavigateBack = {},
                onToggleAdBlock = {},
                onToggleForceDarkTheme = {},
            )
        }
    }
}
