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
package com.common.oops.feature.settings.impl.privacy

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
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
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.components.SettingsSectionGroup
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors

private val COOKIE_BANNER_MODES = listOf(
    CookieBannerMode.REJECT_ALL,
    CookieBannerMode.REJECT_OR_ACCEPT,
    CookieBannerMode.DISABLED,
)

@Composable
internal fun CookieBannerSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PrivacySettingsViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    CookieBannerSettingsScreen(
        normalMode = slice.cookieBannerModeNormal,
        privateMode = slice.cookieBannerModePrivate,
        onNavigateBack = onNavigateBack,
        onSelectCookieBannerModes = viewModel::onSelectCookieBannerModes,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CookieBannerSettingsScreen(
    normalMode: CookieBannerMode,
    privateMode: CookieBannerMode,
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
        val itemColors = settingsSegmentedColors()
        SettingsScrollableColumn(padding = padding) {
            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_cookie_banner_normal_section),
            ) {
                COOKIE_BANNER_MODES.forEachIndexed { index, mode ->
                    val selected = normalMode == mode
                    SegmentedListItem(
                        selected = selected,
                        onClick = { onSelectCookieBannerModes(mode, privateMode) },
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = COOKIE_BANNER_MODES.size),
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

            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_cookie_banner_private_section),
            ) {
                COOKIE_BANNER_MODES.forEachIndexed { index, mode ->
                    val selected = privateMode == mode
                    SegmentedListItem(
                        selected = selected,
                        onClick = { onSelectCookieBannerModes(normalMode, mode) },
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = COOKIE_BANNER_MODES.size),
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
    OopsTheme {
        OopsBackground {
            CookieBannerSettingsScreen(
                normalMode = CookieBannerMode.REJECT_ALL,
                privateMode = CookieBannerMode.REJECT_ALL,
                onNavigateBack = {},
                onSelectCookieBannerModes = { _, _ -> },
            )
        }
    }
}
