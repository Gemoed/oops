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
package com.common.lore.core.datastore

import androidx.datastore.core.DataStore
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.ThemeBrand
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.model.data.UserData
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class LorePreferencesDataSource @Inject constructor(
    private val userPreferences: DataStore<UserPreferences>,
) {
    val userData = userPreferences.data.map {
        UserData(
            themeBrand = when (it.themeBrand) {
                null,
                ThemeBrandProto.THEME_BRAND_UNSPECIFIED,
                ThemeBrandProto.UNRECOGNIZED,
                ThemeBrandProto.THEME_BRAND_DEFAULT,
                -> ThemeBrand.DEFAULT
                ThemeBrandProto.THEME_BRAND_ANDROID -> ThemeBrand.ANDROID
            },
            darkThemeConfig = when (it.darkThemeConfig) {
                null,
                DarkThemeConfigProto.DARK_THEME_CONFIG_UNSPECIFIED,
                DarkThemeConfigProto.UNRECOGNIZED,
                DarkThemeConfigProto.DARK_THEME_CONFIG_FOLLOW_SYSTEM,
                -> DarkThemeConfig.FOLLOW_SYSTEM
                DarkThemeConfigProto.DARK_THEME_CONFIG_LIGHT -> DarkThemeConfig.LIGHT
                DarkThemeConfigProto.DARK_THEME_CONFIG_DARK -> DarkThemeConfig.DARK
            },
            useDynamicColor = it.useDynamicColor,
            trackingProtectionLevel = when (it.trackingProtectionLevel) {
                null,
                TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_UNSPECIFIED,
                TrackingProtectionLevelProto.UNRECOGNIZED,
                TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_STANDARD,
                -> TrackingProtectionLevel.STANDARD
                TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_STRICT -> TrackingProtectionLevel.STRICT
                TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_OFF -> TrackingProtectionLevel.OFF
            },
            searchEngineId = when (it.searchEngineId) {
                null,
                SearchEngineIdProto.SEARCH_ENGINE_ID_UNSPECIFIED,
                SearchEngineIdProto.UNRECOGNIZED,
                SearchEngineIdProto.SEARCH_ENGINE_ID_GOOGLE,
                -> SearchEngineId.GOOGLE
                SearchEngineIdProto.SEARCH_ENGINE_ID_DUCKDUCKGO -> SearchEngineId.DUCKDUCKGO
                SearchEngineIdProto.SEARCH_ENGINE_ID_KAGI -> SearchEngineId.KAGI
                SearchEngineIdProto.SEARCH_ENGINE_ID_BRAVE -> SearchEngineId.BRAVE
                SearchEngineIdProto.SEARCH_ENGINE_ID_CUSTOM -> SearchEngineId.CUSTOM
            },
            customSearchEngineUrl = it.customSearchEngineUrl.orEmpty(),
            customSearchEngineName = it.customSearchEngineName.orEmpty(),
            autoArchiveDuration = when (it.autoArchiveDuration) {
                null,
                AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_UNSPECIFIED,
                AutoArchiveDurationProto.UNRECOGNIZED,
                AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_HOURS_24,
                -> AutoArchiveDuration.HOURS_24
                AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_HOURS_12 -> AutoArchiveDuration.HOURS_12
                AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_DAYS_7 -> AutoArchiveDuration.DAYS_7
                AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_DAYS_30 -> AutoArchiveDuration.DAYS_30
                AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_NEVER -> AutoArchiveDuration.NEVER
            },
        )
    }

    suspend fun setThemeBrand(themeBrand: ThemeBrand) {
        userPreferences.updateData {
            it.copy {
                this.themeBrand = when (themeBrand) {
                    ThemeBrand.DEFAULT -> ThemeBrandProto.THEME_BRAND_DEFAULT
                    ThemeBrand.ANDROID -> ThemeBrandProto.THEME_BRAND_ANDROID
                }
            }
        }
    }

    suspend fun setDarkThemeConfig(darkThemeConfig: DarkThemeConfig) {
        userPreferences.updateData {
            it.copy {
                this.darkThemeConfig = when (darkThemeConfig) {
                    DarkThemeConfig.FOLLOW_SYSTEM -> DarkThemeConfigProto.DARK_THEME_CONFIG_FOLLOW_SYSTEM
                    DarkThemeConfig.LIGHT -> DarkThemeConfigProto.DARK_THEME_CONFIG_LIGHT
                    DarkThemeConfig.DARK -> DarkThemeConfigProto.DARK_THEME_CONFIG_DARK
                }
            }
        }
    }

    suspend fun setDynamicColorPreference(useDynamicColor: Boolean) {
        userPreferences.updateData {
            it.copy {
                this.useDynamicColor = useDynamicColor
            }
        }
    }

    suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
        userPreferences.updateData {
            it.copy {
                this.trackingProtectionLevel = when (level) {
                    TrackingProtectionLevel.STANDARD -> TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_STANDARD
                    TrackingProtectionLevel.STRICT -> TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_STRICT
                    TrackingProtectionLevel.OFF -> TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_OFF
                }
            }
        }
    }

    suspend fun setSearchEngine(
        searchEngineId: SearchEngineId,
        customUrlTemplate: String? = null,
        customName: String? = null,
    ) {
        userPreferences.updateData {
            it.copy {
                this.searchEngineId = when (searchEngineId) {
                    SearchEngineId.GOOGLE -> SearchEngineIdProto.SEARCH_ENGINE_ID_GOOGLE
                    SearchEngineId.DUCKDUCKGO -> SearchEngineIdProto.SEARCH_ENGINE_ID_DUCKDUCKGO
                    SearchEngineId.KAGI -> SearchEngineIdProto.SEARCH_ENGINE_ID_KAGI
                    SearchEngineId.BRAVE -> SearchEngineIdProto.SEARCH_ENGINE_ID_BRAVE
                    SearchEngineId.CUSTOM -> SearchEngineIdProto.SEARCH_ENGINE_ID_CUSTOM
                }
                if (customUrlTemplate != null) {
                    this.customSearchEngineUrl = customUrlTemplate
                }
                if (customName != null) {
                    this.customSearchEngineName = customName
                }
            }
        }
    }

    suspend fun setAutoArchiveDuration(duration: AutoArchiveDuration) {
        userPreferences.updateData {
            it.copy {
                this.autoArchiveDuration = when (duration) {
                    AutoArchiveDuration.HOURS_12 -> AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_HOURS_12
                    AutoArchiveDuration.HOURS_24 -> AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_HOURS_24
                    AutoArchiveDuration.DAYS_7 -> AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_DAYS_7
                    AutoArchiveDuration.DAYS_30 -> AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_DAYS_30
                    AutoArchiveDuration.NEVER -> AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_NEVER
                }
            }
        }
    }
}
