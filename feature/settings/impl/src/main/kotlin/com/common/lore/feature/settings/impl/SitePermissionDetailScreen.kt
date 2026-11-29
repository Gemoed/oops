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

private fun ConfigurableSitePermission.availablePolicies(): List<GlobalPermissionPolicy> = when (this) {
    ConfigurableSitePermission.DRM_CONTENT -> listOf(
        GlobalPermissionPolicy.ASK_TO_ALLOW,
        GlobalPermissionPolicy.BLOCKED,
        GlobalPermissionPolicy.ALLOWED,
    )

    else -> listOf(
        GlobalPermissionPolicy.ASK_TO_ALLOW,
        GlobalPermissionPolicy.BLOCKED,
    )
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

private fun ConfigurableSitePermission.iconFor(policy: GlobalPermissionPolicy): Int = when (policy) {
    GlobalPermissionPolicy.BLOCKED -> blockedIconRes()

    GlobalPermissionPolicy.ASK_TO_ALLOW -> allowIconRes()

    GlobalPermissionPolicy.ALLOWED -> when (this) {
        ConfigurableSitePermission.DRM_CONTENT -> LoreIcons.VideoClipWandFilled
        else -> allowIconRes()
    }
}

private fun ConfigurableSitePermission.allowIconRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> LoreIcons.VideoFilled
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> LoreIcons.CookiesFilled
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> LoreIcons.RouterFilled
    ConfigurableSitePermission.LOCATION -> LoreIcons.LocationFilled
    ConfigurableSitePermission.MICROPHONE -> LoreIcons.MicrophoneFilled
    ConfigurableSitePermission.NOTIFICATIONS -> LoreIcons.BellFilled
    ConfigurableSitePermission.PERSISTENT_STORAGE -> LoreIcons.DatabaseFilled
    ConfigurableSitePermission.DRM_CONTENT -> LoreIcons.VideoClipFilled
}

private fun ConfigurableSitePermission.blockedIconRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> LoreIcons.VideoOffFilled
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> LoreIcons.CirclePlaceholderOff
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> LoreIcons.RouterOffFilled
    ConfigurableSitePermission.LOCATION -> LoreIcons.LocationOffFilled
    ConfigurableSitePermission.MICROPHONE -> LoreIcons.MicrophoneOffFilled
    ConfigurableSitePermission.NOTIFICATIONS -> LoreIcons.BellOffFilled
    ConfigurableSitePermission.PERSISTENT_STORAGE -> LoreIcons.CirclePlaceholderOff
    ConfigurableSitePermission.DRM_CONTENT -> LoreIcons.VideoClipOffFilled
}

@StringRes
private fun ConfigurableSitePermission.usageSubtitleRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> R.string.feature_settings_impl_site_camera_usage
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> R.string.feature_settings_impl_site_cookies_usage
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> R.string.feature_settings_impl_site_local_network_usage
    ConfigurableSitePermission.LOCATION -> R.string.feature_settings_impl_site_location_usage
    ConfigurableSitePermission.MICROPHONE -> R.string.feature_settings_impl_site_microphone_usage
    ConfigurableSitePermission.NOTIFICATIONS -> R.string.feature_settings_impl_site_notifications_usage
    ConfigurableSitePermission.PERSISTENT_STORAGE -> R.string.feature_settings_impl_site_storage_usage
    ConfigurableSitePermission.DRM_CONTENT -> R.string.feature_settings_impl_site_drm_usage
}

@StringRes
private fun ConfigurableSitePermission.allowTitleRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> R.string.feature_settings_impl_site_camera_allow
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> R.string.feature_settings_impl_site_cookies_allow
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> R.string.feature_settings_impl_site_local_network_allow
    ConfigurableSitePermission.LOCATION -> R.string.feature_settings_impl_site_location_allow
    ConfigurableSitePermission.MICROPHONE -> R.string.feature_settings_impl_site_microphone_allow
    ConfigurableSitePermission.NOTIFICATIONS -> R.string.feature_settings_impl_site_notifications_allow
    ConfigurableSitePermission.PERSISTENT_STORAGE -> R.string.feature_settings_impl_site_storage_allow
    ConfigurableSitePermission.DRM_CONTENT -> R.string.feature_settings_impl_site_drm_allow
}

@StringRes
private fun ConfigurableSitePermission.blockedTitleRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> R.string.feature_settings_impl_site_camera_blocked
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> R.string.feature_settings_impl_site_cookies_blocked
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> R.string.feature_settings_impl_site_local_network_blocked
    ConfigurableSitePermission.LOCATION -> R.string.feature_settings_impl_site_location_blocked
    ConfigurableSitePermission.MICROPHONE -> R.string.feature_settings_impl_site_microphone_blocked
    ConfigurableSitePermission.NOTIFICATIONS -> R.string.feature_settings_impl_site_notifications_blocked
    ConfigurableSitePermission.PERSISTENT_STORAGE -> R.string.feature_settings_impl_site_storage_blocked
    ConfigurableSitePermission.DRM_CONTENT -> R.string.feature_settings_impl_site_drm_blocked
}

@StringRes
private fun ConfigurableSitePermission.blockedDescRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> R.string.feature_settings_impl_site_camera_blocked_desc
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> R.string.feature_settings_impl_site_cookies_blocked_desc
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> R.string.feature_settings_impl_site_local_network_blocked_desc
    ConfigurableSitePermission.LOCATION -> R.string.feature_settings_impl_site_location_blocked_desc
    ConfigurableSitePermission.MICROPHONE -> R.string.feature_settings_impl_site_microphone_blocked_desc
    ConfigurableSitePermission.NOTIFICATIONS -> R.string.feature_settings_impl_site_notifications_blocked_desc
    ConfigurableSitePermission.PERSISTENT_STORAGE -> R.string.feature_settings_impl_site_storage_blocked_desc
    ConfigurableSitePermission.DRM_CONTENT -> R.string.feature_settings_impl_site_drm_blocked_desc
}

@StringRes
private fun ConfigurableSitePermission.androidSettingsTextRes(): Int? = when (this) {
    ConfigurableSitePermission.CAMERA -> R.string.feature_settings_impl_site_camera_android_settings

    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES ->
        R.string.feature_settings_impl_site_local_network_android_settings

    ConfigurableSitePermission.LOCATION -> R.string.feature_settings_impl_site_location_android_settings

    ConfigurableSitePermission.MICROPHONE -> R.string.feature_settings_impl_site_microphone_android_settings

    ConfigurableSitePermission.NOTIFICATIONS -> R.string.feature_settings_impl_site_notifications_android_settings

    ConfigurableSitePermission.CROSS_SITE_COOKIES,
    ConfigurableSitePermission.PERSISTENT_STORAGE,
    ConfigurableSitePermission.DRM_CONTENT,
    -> null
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
