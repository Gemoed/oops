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

import androidx.annotation.StringRes
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.model.data.SitePermissionSettings

internal fun ConfigurableSitePermission.availablePolicies(): List<GlobalPermissionPolicy> = when (this) {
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

internal fun SitePermissionSettings.policyFor(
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

internal fun ConfigurableSitePermission.iconFor(policy: GlobalPermissionPolicy): Int = when (policy) {
    GlobalPermissionPolicy.BLOCKED -> blockedIconRes()

    GlobalPermissionPolicy.ASK_TO_ALLOW -> allowIconRes()

    GlobalPermissionPolicy.ALLOWED -> when (this) {
        ConfigurableSitePermission.DRM_CONTENT -> LoreIcons.VideoClipWandFilled
        else -> allowIconRes()
    }
}

internal fun ConfigurableSitePermission.allowIconRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> LoreIcons.VideoFilled
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> LoreIcons.CookiesFilled
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> LoreIcons.RouterFilled
    ConfigurableSitePermission.LOCATION -> LoreIcons.LocationFilled
    ConfigurableSitePermission.MICROPHONE -> LoreIcons.MicrophoneFilled
    ConfigurableSitePermission.NOTIFICATIONS -> LoreIcons.BellFilled
    ConfigurableSitePermission.PERSISTENT_STORAGE -> LoreIcons.DatabaseFilled
    ConfigurableSitePermission.DRM_CONTENT -> LoreIcons.VideoClipFilled
}

internal fun ConfigurableSitePermission.blockedIconRes(): Int = when (this) {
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
internal fun ConfigurableSitePermission.usageSubtitleRes(): Int = when (this) {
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
internal fun ConfigurableSitePermission.allowTitleRes(): Int = when (this) {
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
internal fun ConfigurableSitePermission.blockedTitleRes(): Int = when (this) {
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
internal fun ConfigurableSitePermission.blockedDescRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> R.string.feature_settings_impl_site_camera_blocked_desc

    ConfigurableSitePermission.CROSS_SITE_COOKIES -> R.string.feature_settings_impl_site_cookies_blocked_desc

    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES ->
        R.string.feature_settings_impl_site_local_network_blocked_desc

    ConfigurableSitePermission.LOCATION -> R.string.feature_settings_impl_site_location_blocked_desc

    ConfigurableSitePermission.MICROPHONE -> R.string.feature_settings_impl_site_microphone_blocked_desc

    ConfigurableSitePermission.NOTIFICATIONS -> R.string.feature_settings_impl_site_notifications_blocked_desc

    ConfigurableSitePermission.PERSISTENT_STORAGE -> R.string.feature_settings_impl_site_storage_blocked_desc

    ConfigurableSitePermission.DRM_CONTENT -> R.string.feature_settings_impl_site_drm_blocked_desc
}

@StringRes
internal fun ConfigurableSitePermission.androidSettingsTextRes(): Int? = when (this) {
    ConfigurableSitePermission.CAMERA -> R.string.feature_settings_impl_site_camera_android_settings

    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES ->
        R.string.feature_settings_impl_site_local_network_android_settings

    ConfigurableSitePermission.LOCATION -> R.string.feature_settings_impl_site_location_android_settings

    ConfigurableSitePermission.MICROPHONE -> R.string.feature_settings_impl_site_microphone_android_settings

    ConfigurableSitePermission.NOTIFICATIONS ->
        R.string.feature_settings_impl_site_notifications_android_settings

    ConfigurableSitePermission.CROSS_SITE_COOKIES,
    ConfigurableSitePermission.PERSISTENT_STORAGE,
    ConfigurableSitePermission.DRM_CONTENT,
    -> null
}
