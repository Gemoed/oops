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

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun SitePermissionDetailRoute(
    permission: ConfigurableSitePermission,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SitePermissionDetailScreen(
        permission = permission,
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectPolicy = { policy ->
            viewModel.onSelectSitePermissionPolicy(permission, policy)
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SitePermissionDetailScreen(
    permission: ConfigurableSitePermission,
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectPolicy: (GlobalPermissionPolicy) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    SettingsSubPageScaffold(
        title = stringResource(permission.labelRes()),
        subtitle = stringResource(permission.usageSubtitleRes()),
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
                val currentPolicy = uiState.userData.sitePermissions.policyFor(permission)
                val policies = permission.availablePolicies()
                val androidSettingsTextRes = permission.androidSettingsTextRes()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "segment-permission-policies") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            policies.forEachIndexed { index, policy ->
                                val selected = currentPolicy == policy
                                val iconRes = permission.iconFor(policy)
                                val titleRes = when (policy) {
                                    GlobalPermissionPolicy.ASK_TO_ALLOW -> permission.allowTitleRes()
                                    GlobalPermissionPolicy.BLOCKED -> permission.blockedTitleRes()
                                    GlobalPermissionPolicy.ALLOWED -> R.string.feature_settings_impl_site_drm_allowed
                                }
                                val supportingTextRes = when (policy) {
                                    GlobalPermissionPolicy.ASK_TO_ALLOW -> R.string.feature_settings_impl_site_recommended
                                    GlobalPermissionPolicy.BLOCKED -> permission.blockedDescRes()
                                    GlobalPermissionPolicy.ALLOWED -> null
                                }
                                SegmentedListItem(
                                    selected = selected,
                                    onClick = { onSelectPolicy(policy) },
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
                                    supportingContent = supportingTextRes?.let { resId ->
                                        { Text(text = stringResource(resId)) }
                                    },
                                    trailingContent = {
                                        RadioButton(selected = selected, onClick = null)
                                    },
                                ) {
                                    Text(text = stringResource(titleRes))
                                }
                            }
                        }
                    }

                    if (androidSettingsTextRes != null) {
                        item(key = "segment-android-settings") {
                            SegmentedListItem(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    )
                                    context.startActivity(intent)
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    Icon(
                                        painter = painterResource(LoreIcons.CircleInfoFilled),
                                        contentDescription = null,
                                    )
                                },
                                trailingContent = {
                                    Icon(
                                        painter = painterResource(LoreIcons.SquareArrowTopRight),
                                        contentDescription = null,
                                    )
                                },
                            ) {
                                Text(text = stringResource(androidSettingsTextRes))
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
private fun SitePermissionDetailMicrophonePreview() {
    LoreTheme {
        LoreBackground {
            SitePermissionDetailScreen(
                permission = ConfigurableSitePermission.MICROPHONE,
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectPolicy = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SitePermissionDetailCookiesPreview() {
    LoreTheme {
        LoreBackground {
            SitePermissionDetailScreen(
                permission = ConfigurableSitePermission.CROSS_SITE_COOKIES,
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectPolicy = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SitePermissionDetailDrmPreview() {
    LoreTheme {
        LoreBackground {
            SitePermissionDetailScreen(
                permission = ConfigurableSitePermission.DRM_CONTENT,
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectPolicy = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SitePermissionDetailAutoplayPreview() {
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
