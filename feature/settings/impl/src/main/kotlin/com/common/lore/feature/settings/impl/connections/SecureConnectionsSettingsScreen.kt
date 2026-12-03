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
package com.common.lore.feature.settings.impl.connections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import com.common.lore.feature.settings.impl.labelRes

@Composable
internal fun SecureConnectionsSettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenHttpsOnly: () -> Unit,
    onOpenDoh: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SecureConnectionsViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    SecureConnectionsSettingsScreen(
        slice = slice,
        onNavigateBack = onNavigateBack,
        onOpenHttpsOnly = onOpenHttpsOnly,
        onOpenDoh = onOpenDoh,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SecureConnectionsSettingsScreen(
    slice: SecureConnectionsSlice,
    onNavigateBack: () -> Unit,
    onOpenHttpsOnly: () -> Unit = {},
    onOpenDoh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_connections_title),
        subtitle = stringResource(R.string.feature_settings_impl_connections_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        val dohSubtitle = if (slice.dohProtectionLevel == DohProtectionLevel.OFF) {
            stringResource(slice.dohProtectionLevel.labelRes())
        } else {
            "${stringResource(slice.dohProtectionLevel.labelRes())} · ${
                stringResource(slice.dohProviderId.labelRes())
            }"
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "segment-secure-connections") {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    SegmentedListItem(
                        onClick = onOpenHttpsOnly,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(
                                text = "${stringResource(slice.httpsOnlyMode.labelRes())} · ${
                                    stringResource(R.string.feature_settings_impl_https_only_mode_subtitle)
                                }",
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_https_only_mode))
                    }

                    SegmentedListItem(
                        onClick = onOpenDoh,
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(
                                text = "$dohSubtitle · ${
                                    stringResource(R.string.feature_settings_impl_doh_subtitle)
                                }",
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_doh))
                    }
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun SecureConnectionsSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            SecureConnectionsSettingsScreen(
                slice = SecureConnectionsSlice(),
                onNavigateBack = {},
            )
        }
    }
}
