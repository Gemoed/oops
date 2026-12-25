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
package com.common.oops.feature.settings.impl.gestures

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.SettingsSwitch
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun GesturesSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GesturesSettingsViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    GesturesSettingsScreen(
        slice = slice,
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
    slice: GesturesSlice,
    onNavigateBack: () -> Unit,
    onTogglePullToRefresh: (Boolean) -> Unit = {},
    onToggleScrollToHideToolbar: (Boolean) -> Unit = {},
    onToggleSwipeAddressBarToSwitchTabs: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_gestures_title),
        subtitle = stringResource(R.string.feature_settings_impl_gestures_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()

        SettingsScrollableColumn(padding = padding) {
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                SegmentedListItem(
                    onClick = { onTogglePullToRefresh(!slice.pullToRefreshEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(text = stringResource(R.string.feature_settings_impl_pull_to_refresh_subtitle))
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.pullToRefreshEnabled,
                            onCheckedChange = onTogglePullToRefresh,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_pull_to_refresh))
                }

                SegmentedListItem(
                    onClick = { onToggleScrollToHideToolbar(!slice.scrollToHideToolbarEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_scroll_to_hide_toolbar_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.scrollToHideToolbarEnabled,
                            onCheckedChange = onToggleScrollToHideToolbar,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_scroll_to_hide_toolbar))
                }

                SegmentedListItem(
                    onClick = {
                        onToggleSwipeAddressBarToSwitchTabs(!slice.swipeAddressBarToSwitchTabsEnabled)
                    },
                    shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(R.string.feature_settings_impl_swipe_address_bar_subtitle),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.swipeAddressBarToSwitchTabsEnabled,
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

@ThemePreviews
@Composable
private fun GesturesSettingsScreenPreview() {
    OopsTheme {
        OopsBackground {
            GesturesSettingsScreen(
                slice = GesturesSlice(),
                onNavigateBack = {},
            )
        }
    }
}
