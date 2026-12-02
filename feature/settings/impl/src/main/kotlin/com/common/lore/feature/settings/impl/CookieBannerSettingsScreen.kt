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
import com.common.lore.core.model.data.CookieBannerMode
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun CookieBannerSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CookieBannerSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectCookieBannerModes = viewModel::onSelectCookieBannerModes,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CookieBannerSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectCookieBannerModes: (CookieBannerMode, CookieBannerMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_cookie_banner_title),
        subtitle = stringResource(R.string.feature_settings_impl_cookie_banner_subtitle),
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
                val modes = listOf(
                    CookieBannerMode.REJECT_ALL,
                    CookieBannerMode.REJECT_OR_ACCEPT,
                    CookieBannerMode.DISABLED,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "section-normal-cookie-banner") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_cookie_banner_normal_section),
                        ) {
                            modes.forEachIndexed { index, mode ->
                                val selected = uiState.userData.cookieBannerModeNormal == mode
                                SegmentedListItem(
                                    selected = selected,
                                    onClick = {
                                        onSelectCookieBannerModes(mode, uiState.userData.cookieBannerModePrivate)
                                    },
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

                    item(key = "section-private-cookie-banner") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_cookie_banner_private_section),
                        ) {
                            modes.forEachIndexed { index, mode ->
                                val selected = uiState.userData.cookieBannerModePrivate == mode
                                SegmentedListItem(
                                    selected = selected,
                                    onClick = {
                                        onSelectCookieBannerModes(uiState.userData.cookieBannerModeNormal, mode)
                                    },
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

internal fun CookieBannerMode.labelRes(): Int = when (this) {
    CookieBannerMode.DISABLED -> R.string.feature_settings_impl_cookie_banner_mode_disabled
    CookieBannerMode.REJECT_ALL -> R.string.feature_settings_impl_cookie_banner_mode_reject_all
    CookieBannerMode.REJECT_OR_ACCEPT -> R.string.feature_settings_impl_cookie_banner_mode_reject_or_accept
}

private fun CookieBannerMode.descRes(): Int = when (this) {
    CookieBannerMode.DISABLED -> R.string.feature_settings_impl_cookie_banner_mode_disabled_desc
    CookieBannerMode.REJECT_ALL -> R.string.feature_settings_impl_cookie_banner_mode_reject_all_desc
    CookieBannerMode.REJECT_OR_ACCEPT -> R.string.feature_settings_impl_cookie_banner_mode_reject_or_accept_desc
}

@ThemePreviews
@Composable
private fun CookieBannerSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            CookieBannerSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectCookieBannerModes = { _, _ -> },
            )
        }
    }
}
