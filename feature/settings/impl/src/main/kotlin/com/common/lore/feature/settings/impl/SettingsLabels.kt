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
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.model.data.UserData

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
    BrowsingDataCategory.HISTORY -> R.string.feature_settings_impl_clear_history
    BrowsingDataCategory.COOKIES_AND_SITE_DATA -> R.string.feature_settings_impl_clear_cookies
    BrowsingDataCategory.CACHE -> R.string.feature_settings_impl_clear_cache
    BrowsingDataCategory.SITE_STORAGE -> R.string.feature_settings_impl_clear_site_storage
}

@StringRes
internal fun CustomSearchUrlError.errorRes(): Int = when (this) {
    CustomSearchUrlError.BLANK_OR_MALFORMED -> R.string.feature_settings_impl_custom_url_error_blank
    CustomSearchUrlError.INVALID_SCHEME -> R.string.feature_settings_impl_custom_url_error_scheme
    CustomSearchUrlError.MISSING_PLACEHOLDER -> R.string.feature_settings_impl_custom_url_error_placeholder
}
