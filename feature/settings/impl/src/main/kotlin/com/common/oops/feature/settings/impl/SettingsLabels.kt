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
package com.common.oops.feature.settings.impl

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.common.oops.core.model.data.AppIconVariant
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.AutoplayPolicy
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.model.data.ConfigurableSitePermission
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.DohProtectionLevel
import com.common.oops.core.model.data.DohProviderId
import com.common.oops.core.model.data.GlobalPermissionPolicy
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import com.common.oops.feature.settings.impl.search.CustomSearchUrlError

@Composable
internal fun UserData.activeSearchEngineLabel(): String = when (searchEngineId) {
    SearchEngineId.CUSTOM -> customSearchEngineName.ifBlank {
        stringResource(R.string.feature_settings_impl_search_custom)
    }

    else -> stringResource(searchEngineId.presetLabelRes())
}

@StringRes
internal fun SearchEngineId.presetLabelRes(): Int = when (this) {
    SearchEngineId.GOOGLE -> R.string.feature_settings_impl_search_google
    SearchEngineId.DUCKDUCKGO -> R.string.feature_settings_impl_search_duckduckgo
    SearchEngineId.KAGI -> R.string.feature_settings_impl_search_kagi
    SearchEngineId.BRAVE -> R.string.feature_settings_impl_search_brave
    SearchEngineId.PERPLEXITY -> R.string.feature_settings_impl_search_perplexity
    SearchEngineId.CUSTOM -> R.string.feature_settings_impl_search_custom
}

@StringRes
internal fun DarkThemeConfig.labelRes(): Int = when (this) {
    DarkThemeConfig.FOLLOW_SYSTEM -> R.string.feature_settings_impl_theme_system
    DarkThemeConfig.LIGHT -> R.string.feature_settings_impl_theme_light
    DarkThemeConfig.DARK -> R.string.feature_settings_impl_theme_dark
}

@StringRes
internal fun TrackingProtectionLevel.labelRes(): Int = when (this) {
    TrackingProtectionLevel.STANDARD -> R.string.feature_settings_impl_etp_standard
    TrackingProtectionLevel.STRICT -> R.string.feature_settings_impl_etp_strict
    TrackingProtectionLevel.OFF -> R.string.feature_settings_impl_etp_off
}

@StringRes
internal fun TrackingProtectionLevel.descRes(): Int = when (this) {
    TrackingProtectionLevel.STANDARD -> R.string.feature_settings_impl_etp_standard_desc
    TrackingProtectionLevel.STRICT -> R.string.feature_settings_impl_etp_strict_desc
    TrackingProtectionLevel.OFF -> R.string.feature_settings_impl_etp_off_desc
}

@StringRes
internal fun AutoArchiveDuration.labelRes(): Int = when (this) {
    AutoArchiveDuration.HOURS_12 -> R.string.feature_settings_impl_archive_12h
    AutoArchiveDuration.HOURS_24 -> R.string.feature_settings_impl_archive_24h
    AutoArchiveDuration.DAYS_7 -> R.string.feature_settings_impl_archive_7d
    AutoArchiveDuration.DAYS_30 -> R.string.feature_settings_impl_archive_30d
    AutoArchiveDuration.NEVER -> R.string.feature_settings_impl_archive_never
}

@StringRes
internal fun BrowsingDataCategory.labelRes(): Int = when (this) {
    BrowsingDataCategory.OPEN_TABS -> R.string.feature_settings_impl_clear_open_tabs
    BrowsingDataCategory.HISTORY -> R.string.feature_settings_impl_clear_history
    BrowsingDataCategory.COOKIES_AND_SITE_DATA -> R.string.feature_settings_impl_clear_cookies
    BrowsingDataCategory.CACHE -> R.string.feature_settings_impl_clear_cache
    BrowsingDataCategory.SITE_PERMISSIONS -> R.string.feature_settings_impl_clear_site_permissions
}

@StringRes
internal fun CustomSearchUrlError.errorRes(): Int = when (this) {
    CustomSearchUrlError.BLANK_OR_MALFORMED -> R.string.feature_settings_impl_custom_url_error_blank
    CustomSearchUrlError.INVALID_SCHEME -> R.string.feature_settings_impl_custom_url_error_scheme
    CustomSearchUrlError.MISSING_PLACEHOLDER -> R.string.feature_settings_impl_custom_url_error_placeholder
}

@StringRes
internal fun AppIconVariant.labelRes(): Int = when (this) {
    AppIconVariant.DEFAULT -> R.string.feature_settings_impl_app_icon_default
    AppIconVariant.LIGHT -> R.string.feature_settings_impl_app_icon_light
    AppIconVariant.DARK -> R.string.feature_settings_impl_app_icon_dark
    AppIconVariant.MONOCHROME -> R.string.feature_settings_impl_app_icon_monochrome
}

@StringRes
internal fun HttpsOnlyMode.labelRes(): Int = when (this) {
    HttpsOnlyMode.OFF -> R.string.feature_settings_impl_https_only_off
    HttpsOnlyMode.ALL_TABS -> R.string.feature_settings_impl_https_only_all_tabs
    HttpsOnlyMode.PRIVATE_TABS -> R.string.feature_settings_impl_https_only_private_tabs
}

@StringRes
internal fun HttpsOnlyMode.descRes(): Int = when (this) {
    HttpsOnlyMode.OFF -> R.string.feature_settings_impl_https_only_off_desc
    HttpsOnlyMode.ALL_TABS -> R.string.feature_settings_impl_https_only_all_tabs_desc
    HttpsOnlyMode.PRIVATE_TABS -> R.string.feature_settings_impl_https_only_private_tabs_desc
}

@StringRes
internal fun DohProtectionLevel.labelRes(): Int = when (this) {
    DohProtectionLevel.DEFAULT -> R.string.feature_settings_impl_doh_default
    DohProtectionLevel.INCREASED -> R.string.feature_settings_impl_doh_increased
    DohProtectionLevel.MAX -> R.string.feature_settings_impl_doh_max
    DohProtectionLevel.OFF -> R.string.feature_settings_impl_doh_off
}

@StringRes
internal fun DohProtectionLevel.descRes(): Int = when (this) {
    DohProtectionLevel.DEFAULT -> R.string.feature_settings_impl_doh_default_desc
    DohProtectionLevel.INCREASED -> R.string.feature_settings_impl_doh_increased_desc
    DohProtectionLevel.MAX -> R.string.feature_settings_impl_doh_max_desc
    DohProtectionLevel.OFF -> R.string.feature_settings_impl_doh_off_desc
}

@StringRes
internal fun DohProviderId.labelRes(): Int = when (this) {
    DohProviderId.CLOUDFLARE -> R.string.feature_settings_impl_doh_provider_cloudflare
    DohProviderId.NEXTDNS -> R.string.feature_settings_impl_doh_provider_nextdns
    DohProviderId.CUSTOM -> R.string.feature_settings_impl_doh_provider_custom
}

@StringRes
internal fun OpenLinksInAppsMode.labelRes(): Int = when (this) {
    OpenLinksInAppsMode.ASK_BEFORE_OPENING -> R.string.feature_settings_impl_open_links_ask
    OpenLinksInAppsMode.ALWAYS -> R.string.feature_settings_impl_open_links_always
    OpenLinksInAppsMode.NEVER -> R.string.feature_settings_impl_open_links_never
}

@StringRes
internal fun OpenLinksInAppsMode.descRes(): Int = when (this) {
    OpenLinksInAppsMode.ASK_BEFORE_OPENING -> R.string.feature_settings_impl_open_links_ask_desc
    OpenLinksInAppsMode.ALWAYS -> R.string.feature_settings_impl_open_links_always_desc
    OpenLinksInAppsMode.NEVER -> R.string.feature_settings_impl_open_links_never_desc
}

@StringRes
internal fun AutoplayPolicy.labelRes(): Int = when (this) {
    AutoplayPolicy.ALLOW_AUDIO_AND_VIDEO -> R.string.feature_settings_impl_autoplay_allow_all
    AutoplayPolicy.ALLOW_AUDIO_ONLY -> R.string.feature_settings_impl_autoplay_block_audio_only
    AutoplayPolicy.BLOCK_ON_CELLULAR -> R.string.feature_settings_impl_autoplay_block_cellular
    AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO -> R.string.feature_settings_impl_autoplay_block_all
}

@StringRes
internal fun GlobalPermissionPolicy.labelRes(): Int = when (this) {
    GlobalPermissionPolicy.ASK_TO_ALLOW -> R.string.feature_settings_impl_permission_ask
    GlobalPermissionPolicy.BLOCKED -> R.string.feature_settings_impl_permission_blocked
    GlobalPermissionPolicy.ALLOWED -> R.string.feature_settings_impl_permission_allowed
}

@StringRes
internal fun ConfigurableSitePermission.labelRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> R.string.feature_settings_impl_site_camera
    ConfigurableSitePermission.CROSS_SITE_COOKIES -> R.string.feature_settings_impl_site_cross_site_cookies
    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> R.string.feature_settings_impl_site_local_network_devices
    ConfigurableSitePermission.LOCATION -> R.string.feature_settings_impl_site_location
    ConfigurableSitePermission.MICROPHONE -> R.string.feature_settings_impl_site_microphone
    ConfigurableSitePermission.NOTIFICATIONS -> R.string.feature_settings_impl_site_notifications
    ConfigurableSitePermission.PERSISTENT_STORAGE -> R.string.feature_settings_impl_site_persistent_storage
    ConfigurableSitePermission.DRM_CONTENT -> R.string.feature_settings_impl_site_drm
}
