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
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.model.data.SitePermissionSettings
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun SiteSettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenAutoplay: () -> Unit,
    onOpenPermission: (ConfigurableSitePermission) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SiteSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onOpenAutoplay = onOpenAutoplay,
        onOpenPermission = onOpenPermission,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SiteSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onOpenAutoplay: () -> Unit,
    onOpenPermission: (ConfigurableSitePermission) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_site_settings),
        subtitle = stringResource(R.string.feature_settings_impl_site_settings_subtitle),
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
                val permissions = uiState.userData.sitePermissions
                val configurablePermissions = ConfigurableSitePermission.entries
                val totalCount = 1 + configurablePermissions.size

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                ) {
                    item(key = "segment-site-permissions") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            SegmentedListItem(
                                onClick = onOpenAutoplay,
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = totalCount),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.PlayCircleFilled)
                                },
                                supportingContent = {
                                    Text(text = stringResource(permissions.autoplay.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_site_autoplay))
                            }

                            configurablePermissions.forEachIndexed { idx, permission ->
                                val policy = permissions.policyFor(permission)
                                SegmentedListItem(
                                    onClick = { onOpenPermission(permission) },
                                    shapes = ListItemDefaults.segmentedShapes(
                                        index = idx + 1,
                                        count = totalCount,
                                    ),
                                    colors = itemColors,
                                    contentPadding = SettingsSegmentedContentPadding,
                                    leadingContent = {
                                        SettingsIconBadge(iconRes = permission.iconRes())
                                    },
                                    supportingContent = {
                                        Text(text = stringResource(policy.labelRes()))
                                    },
                                ) {
                                    Text(text = stringResource(permission.labelRes()))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun SitePermissionSettings.policyFor(
    permission: ConfigurableSitePermission,
): GlobalPermissionPolicy = when (permission) {
    ConfigurableSitePermission.CAMERA -> camera
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> crossSiteCookies
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> localNetworkDevices
    ConfigurableSitePermission.LOCATION -> location
    ConfigurableSitePermission.MICROPHONE -> microphone
    ConfigurableSitePermission.NOTIFICATIONS -> notifications
    ConfigurableSitePermission.PERSISTENT_STORAGE -> persistentStorage
    ConfigurableSitePermission.DRM_CONTENT -> drmContent
}

private fun ConfigurableSitePermission.iconRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> LoreIcons.VideoFilled
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> LoreIcons.CookiesFilled
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> LoreIcons.RouterFilled
    ConfigurableSitePermission.LOCATION -> LoreIcons.LocationFilled
    ConfigurableSitePermission.MICROPHONE -> LoreIcons.MicrophoneFilled
    ConfigurableSitePermission.NOTIFICATIONS -> LoreIcons.BellFilled
    ConfigurableSitePermission.PERSISTENT_STORAGE -> LoreIcons.DatabaseFilled
    ConfigurableSitePermission.DRM_CONTENT -> LoreIcons.VideoClipFilled
}

@ThemePreviews
@Composable
private fun SiteSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            SiteSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onOpenAutoplay = {},
                onOpenPermission = {},
            )
        }
    }
}
