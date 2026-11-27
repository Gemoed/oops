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
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun GesturesSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    GesturesSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onTogglePullToRefresh = viewModel::onTogglePullToRefresh,
        onToggleScrollToHideToolbar = viewModel::onToggleScrollToHideToolbar,
        onToggleSwipeAddressBarToSwitchTabs = viewModel::onToggleSwipeAddressBarToSwitchTabs,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GesturesSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onTogglePullToRefresh: (Boolean) -> Unit = {},
    onToggleScrollToHideToolbar: (Boolean) -> Unit = {},
    onToggleSwipeAddressBarToSwitchTabs: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_gestures),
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
                    item(key = "segment-gestures") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            SegmentedListItem(
                                onClick = { onTogglePullToRefresh(!uiState.userData.pullToRefreshEnabled) },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.Refresh)
                                },
                                supportingContent = {
                                    Text(text = stringResource(R.string.feature_settings_impl_pull_to_refresh_subtitle))
                                },
                                trailingContent = {
                                    SettingsSwitch(
                                        checked = uiState.userData.pullToRefreshEnabled,
                                        onCheckedChange = onTogglePullToRefresh,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_pull_to_refresh))
                            }

                            SegmentedListItem(
                                onClick = {
                                    onToggleScrollToHideToolbar(!uiState.userData.scrollToHideToolbarEnabled)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.SwipeVertical)
                                },
                                supportingContent = {
                                    Text(
                                        text = stringResource(
                                            R.string.feature_settings_impl_scroll_to_hide_toolbar_subtitle,
                                        ),
                                    )
                                },
                                trailingContent = {
                                    SettingsSwitch(
                                        checked = uiState.userData.scrollToHideToolbarEnabled,
                                        onCheckedChange = onToggleScrollToHideToolbar,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_scroll_to_hide_toolbar))
                            }

                            SegmentedListItem(
                                onClick = {
                                    onToggleSwipeAddressBarToSwitchTabs(
                                        !uiState.userData.swipeAddressBarToSwitchTabsEnabled,
                                    )
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.SwapHoriz)
                                },
                                supportingContent = {
                                    Text(
                                        text = stringResource(R.string.feature_settings_impl_swipe_address_bar_subtitle),
                                    )
                                },
                                trailingContent = {
                                    SettingsSwitch(
                                        checked = uiState.userData.swipeAddressBarToSwitchTabsEnabled,
                                        onCheckedChange = onToggleSwipeAddressBarToSwitchTabs,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_swipe_address_bar))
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
private fun GesturesSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            GesturesSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
            )
        }
    }
}
