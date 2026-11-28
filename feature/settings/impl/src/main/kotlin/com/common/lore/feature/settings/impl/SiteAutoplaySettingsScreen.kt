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
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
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
import com.common.lore.core.model.data.AutoplayPolicy
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun SiteAutoplaySettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SiteAutoplaySettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectAutoplayPolicy = viewModel::onSelectAutoplayPolicy,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SiteAutoplaySettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectAutoplayPolicy: (AutoplayPolicy) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_site_autoplay),
        subtitle = stringResource(R.string.feature_settings_impl_site_autoplay_subtitle),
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
                val policies = listOf(
                    AutoplayPolicy.ALLOW_AUDIO_AND_VIDEO,
                    AutoplayPolicy.BLOCK_ON_CELLULAR,
                    AutoplayPolicy.ALLOW_AUDIO_ONLY,
                    AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO,
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                ) {
                    item(key = "segment-autoplay-policies") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            policies.forEachIndexed { index, policy ->
                                val selected = uiState.userData.sitePermissions.autoplay == policy
                                val iconRes = when (policy) {
                                    AutoplayPolicy.ALLOW_AUDIO_AND_VIDEO -> LoreIcons.PlayCircleFilled
                                    AutoplayPolicy.BLOCK_ON_CELLULAR -> LoreIcons.PlayCircleHintHalfFilled
                                    AutoplayPolicy.ALLOW_AUDIO_ONLY -> LoreIcons.Speaker2Filled
                                    AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO -> LoreIcons.SpeakerOffFilled
                                }
                                val supportingRes = policy.supportingDescRes()
                                SegmentedListItem(
                                    selected = selected,
                                    onClick = { onSelectAutoplayPolicy(policy) },
                                    shapes = ListItemDefaults.segmentedShapes(
                                        index = index,
                                        count = policies.size,
                                    ),
                                    colors = itemColors,
                                    contentPadding = SettingsSegmentedContentPadding,
                                    leadingContent = {
                                        Icon(
                                            painter = painterResource(iconRes),
                                            contentDescription = null,
                                        )
                                    },
                                    supportingContent = supportingRes?.let { resId ->
                                        { Text(text = stringResource(resId)) }
                                    },
                                    trailingContent = {
                                        RadioButton(selected = selected, onClick = null)
                                    },
                                ) {
                                    Text(text = stringResource(policy.labelRes()))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun AutoplayPolicy.supportingDescRes(): Int? = when (this) {
    AutoplayPolicy.BLOCK_ON_CELLULAR -> R.string.feature_settings_impl_site_autoplay_wifi_subtext

    AutoplayPolicy.ALLOW_AUDIO_ONLY -> R.string.feature_settings_impl_site_recommended

    AutoplayPolicy.ALLOW_AUDIO_AND_VIDEO,
    AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO,
    -> null
}

@ThemePreviews
@Composable
private fun SiteAutoplaySettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            SiteAutoplaySettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectAutoplayPolicy = {},
            )
        }
    }
}
