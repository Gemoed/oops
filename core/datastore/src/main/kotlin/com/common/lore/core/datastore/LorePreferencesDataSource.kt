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
import com.common.lore.core.model.data.AppIconVariant
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.AutoplayPolicy
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.DohProviderId
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.model.data.HttpsOnlyMode
import com.common.lore.core.model.data.OpenLinksInAppsMode
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.SitePermissionSettings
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
                TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_STRICT,
                -> TrackingProtectionLevel.STRICT

                TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_STANDARD -> TrackingProtectionLevel.STANDARD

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

                SearchEngineIdProto.SEARCH_ENGINE_ID_PERPLEXITY -> SearchEngineId.PERPLEXITY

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
            showSearchSuggestions = if (it.hasShowSearchSuggestions()) it.showSearchSuggestions else true,
            showRecentSearches = if (it.hasShowRecentSearches()) it.showRecentSearches else true,
            searchBrowsingHistory = if (it.hasSearchBrowsingHistory()) it.searchBrowsingHistory else false,
            searchBookmarks = if (it.hasSearchBookmarks()) it.searchBookmarks else true,
            showClipboardSuggestions = if (it.hasShowClipboardSuggestions()) {
                it.showClipboardSuggestions
            } else {
                true
            },
            autocompleteUrls = if (it.hasAutocompleteUrls()) it.autocompleteUrls else true,
            autoOpenKeyboardOnLaunch = if (it.hasAutoOpenKeyboardOnLaunch()) {
                it.autoOpenKeyboardOnLaunch
            } else {
                true
            },
            appIcon = when (it.appIcon) {
                null,
                AppIconProto.APP_ICON_UNSPECIFIED,
                AppIconProto.UNRECOGNIZED,
                AppIconProto.APP_ICON_DEFAULT,
                -> AppIconVariant.DEFAULT

                AppIconProto.APP_ICON_LIGHT -> AppIconVariant.LIGHT

                AppIconProto.APP_ICON_DARK -> AppIconVariant.DARK

                AppIconProto.APP_ICON_MONOCHROME -> AppIconVariant.MONOCHROME
            },
            pullToRefreshEnabled = if (it.hasPullToRefreshEnabled()) it.pullToRefreshEnabled else true,
            scrollToHideToolbarEnabled = if (it.hasScrollToHideToolbarEnabled()) {
                it.scrollToHideToolbarEnabled
            } else {
                true
            },
            swipeAddressBarToSwitchTabsEnabled = if (it.hasSwipeAddressBarToSwitchTabsEnabled()) {
                it.swipeAddressBarToSwitchTabsEnabled
            } else {
                true
            },
            httpsOnlyMode = when (it.httpsOnlyMode) {
                null,
                HttpsOnlyModeProto.HTTPS_ONLY_UNSPECIFIED,
                HttpsOnlyModeProto.UNRECOGNIZED,
                HttpsOnlyModeProto.HTTPS_ONLY_ALL_TABS,
                -> HttpsOnlyMode.ALL_TABS

                HttpsOnlyModeProto.HTTPS_ONLY_OFF -> HttpsOnlyMode.OFF

                HttpsOnlyModeProto.HTTPS_ONLY_PRIVATE_TABS -> HttpsOnlyMode.PRIVATE_TABS
            },
            dohProtectionLevel = when (it.dohProtectionLevel) {
                null,
                DohProtectionLevelProto.DOH_PROTECTION_LEVEL_UNSPECIFIED,
                DohProtectionLevelProto.UNRECOGNIZED,
                DohProtectionLevelProto.DOH_DEFAULT,
                -> DohProtectionLevel.DEFAULT

                DohProtectionLevelProto.DOH_INCREASED -> DohProtectionLevel.INCREASED

                DohProtectionLevelProto.DOH_MAX -> DohProtectionLevel.MAX

                DohProtectionLevelProto.DOH_OFF -> DohProtectionLevel.OFF
            },
            dohProviderId = when (it.dohProviderId) {
                null,
                DohProviderIdProto.DOH_PROVIDER_UNSPECIFIED,
                DohProviderIdProto.UNRECOGNIZED,
                DohProviderIdProto.DOH_PROVIDER_CLOUDFLARE,
                -> DohProviderId.CLOUDFLARE

                DohProviderIdProto.DOH_PROVIDER_NEXTDNS -> DohProviderId.NEXTDNS

                DohProviderIdProto.DOH_PROVIDER_CUSTOM -> DohProviderId.CUSTOM
            },
            dohCustomProviderUrl = it.dohCustomProviderUrl.orEmpty(),
            globalPrivacyControlEnabled = if (it.hasGlobalPrivacyControlEnabled()) {
                it.globalPrivacyControlEnabled
            } else {
                true
            },
            openLinksInAppsMode = when (it.openLinksInAppsMode) {
                null,
                OpenLinksInAppsModeProto.OPEN_LINKS_UNSPECIFIED,
                OpenLinksInAppsModeProto.UNRECOGNIZED,
                OpenLinksInAppsModeProto.OPEN_LINKS_ASK,
                -> OpenLinksInAppsMode.ASK_BEFORE_OPENING

                OpenLinksInAppsModeProto.OPEN_LINKS_ALWAYS -> OpenLinksInAppsMode.ALWAYS

                OpenLinksInAppsModeProto.OPEN_LINKS_NEVER -> OpenLinksInAppsMode.NEVER
            },
            sitePermissions = SitePermissionSettings(
                autoplay = when (it.siteAutoplayPolicy) {
                    null,
                    AutoplayPolicyProto.AUTOPLAY_UNSPECIFIED,
                    AutoplayPolicyProto.UNRECOGNIZED,
                    AutoplayPolicyProto.AUTOPLAY_BLOCK_ON_CELLULAR,
                    -> AutoplayPolicy.BLOCK_ON_CELLULAR

                    AutoplayPolicyProto.AUTOPLAY_ALLOW_AUDIO_AND_VIDEO -> AutoplayPolicy.ALLOW_AUDIO_AND_VIDEO

                    AutoplayPolicyProto.AUTOPLAY_ALLOW_AUDIO_ONLY -> AutoplayPolicy.ALLOW_AUDIO_ONLY

                    AutoplayPolicyProto.AUTOPLAY_BLOCK_AUDIO_AND_VIDEO -> AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO
                },
                camera = it.siteCameraPolicy.toDomain(),
                crossSiteCookies = it.siteCrossSiteCookiesPolicy.toDomain(),
                localNetworkDevices = it.siteLocalNetworkDevicesPolicy.toDomain(),
                location = it.siteLocationPolicy.toDomain(),
                microphone = it.siteMicrophonePolicy.toDomain(),
                notifications = it.siteNotificationsPolicy.toDomain(),
                persistentStorage = it.sitePersistentStoragePolicy.toDomain(),
                drmContent = it.siteDrmPolicy.toDomain(),
            ),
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
                    SearchEngineId.PERPLEXITY -> SearchEngineIdProto.SEARCH_ENGINE_ID_PERPLEXITY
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

    suspend fun setShowSearchSuggestions(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { showSearchSuggestions = enabled }
        }
    }

    suspend fun setShowRecentSearches(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { showRecentSearches = enabled }
        }
    }

    suspend fun setSearchBrowsingHistory(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { searchBrowsingHistory = enabled }
        }
    }

    suspend fun setSearchBookmarks(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { searchBookmarks = enabled }
        }
    }

    suspend fun setShowClipboardSuggestions(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { showClipboardSuggestions = enabled }
        }
    }

    suspend fun setAutocompleteUrls(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { autocompleteUrls = enabled }
        }
    }

    suspend fun setAutoOpenKeyboardOnLaunch(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { autoOpenKeyboardOnLaunch = enabled }
        }
    }

    suspend fun setAppIcon(variant: AppIconVariant) {
        userPreferences.updateData {
            it.copy {
                appIcon = when (variant) {
                    AppIconVariant.DEFAULT -> AppIconProto.APP_ICON_DEFAULT
                    AppIconVariant.LIGHT -> AppIconProto.APP_ICON_LIGHT
                    AppIconVariant.DARK -> AppIconProto.APP_ICON_DARK
                    AppIconVariant.MONOCHROME -> AppIconProto.APP_ICON_MONOCHROME
                }
            }
        }
    }

    suspend fun setPullToRefreshEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { pullToRefreshEnabled = enabled }
        }
    }

    suspend fun setScrollToHideToolbarEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { scrollToHideToolbarEnabled = enabled }
        }
    }

    suspend fun setSwipeAddressBarToSwitchTabsEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { swipeAddressBarToSwitchTabsEnabled = enabled }
        }
    }

    suspend fun setHttpsOnlyMode(mode: HttpsOnlyMode) {
        userPreferences.updateData {
            it.copy {
                httpsOnlyMode = when (mode) {
                    HttpsOnlyMode.OFF -> HttpsOnlyModeProto.HTTPS_ONLY_OFF
                    HttpsOnlyMode.ALL_TABS -> HttpsOnlyModeProto.HTTPS_ONLY_ALL_TABS
                    HttpsOnlyMode.PRIVATE_TABS -> HttpsOnlyModeProto.HTTPS_ONLY_PRIVATE_TABS
                }
            }
        }
    }

    suspend fun setDohProtectionLevel(level: DohProtectionLevel) {
        userPreferences.updateData {
            it.copy {
                dohProtectionLevel = when (level) {
                    DohProtectionLevel.DEFAULT -> DohProtectionLevelProto.DOH_DEFAULT
                    DohProtectionLevel.INCREASED -> DohProtectionLevelProto.DOH_INCREASED
                    DohProtectionLevel.MAX -> DohProtectionLevelProto.DOH_MAX
                    DohProtectionLevel.OFF -> DohProtectionLevelProto.DOH_OFF
                }
            }
        }
    }

    suspend fun setDohProvider(providerId: DohProviderId, customUrl: String = "") {
        userPreferences.updateData {
            it.copy {
                dohProviderId = when (providerId) {
                    DohProviderId.CLOUDFLARE -> DohProviderIdProto.DOH_PROVIDER_CLOUDFLARE
                    DohProviderId.NEXTDNS -> DohProviderIdProto.DOH_PROVIDER_NEXTDNS
                    DohProviderId.CUSTOM -> DohProviderIdProto.DOH_PROVIDER_CUSTOM
                }
                if (providerId == DohProviderId.CUSTOM) {
                    dohCustomProviderUrl = customUrl
                }
            }
        }
    }

    suspend fun setGlobalPrivacyControlEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { globalPrivacyControlEnabled = enabled }
        }
    }

    suspend fun setOpenLinksInAppsMode(mode: OpenLinksInAppsMode) {
        userPreferences.updateData {
            it.copy {
                openLinksInAppsMode = when (mode) {
                    OpenLinksInAppsMode.ASK_BEFORE_OPENING -> OpenLinksInAppsModeProto.OPEN_LINKS_ASK
                    OpenLinksInAppsMode.ALWAYS -> OpenLinksInAppsModeProto.OPEN_LINKS_ALWAYS
                    OpenLinksInAppsMode.NEVER -> OpenLinksInAppsModeProto.OPEN_LINKS_NEVER
                }
            }
        }
    }

    suspend fun setAutoplayPolicy(policy: AutoplayPolicy) {
        userPreferences.updateData {
            it.copy {
                siteAutoplayPolicy = when (policy) {
                    AutoplayPolicy.ALLOW_AUDIO_AND_VIDEO -> AutoplayPolicyProto.AUTOPLAY_ALLOW_AUDIO_AND_VIDEO
                    AutoplayPolicy.ALLOW_AUDIO_ONLY -> AutoplayPolicyProto.AUTOPLAY_ALLOW_AUDIO_ONLY
                    AutoplayPolicy.BLOCK_ON_CELLULAR -> AutoplayPolicyProto.AUTOPLAY_BLOCK_ON_CELLULAR
                    AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO -> AutoplayPolicyProto.AUTOPLAY_BLOCK_AUDIO_AND_VIDEO
                }
            }
        }
    }

    suspend fun setSitePermissionPolicy(
        permission: ConfigurableSitePermission,
        policy: GlobalPermissionPolicy,
    ) {
        val protoPolicy = policy.toProto()
        userPreferences.updateData {
            it.copy {
                when (permission) {
                    ConfigurableSitePermission.CAMERA -> siteCameraPolicy = protoPolicy
                    ConfigurableSitePermission.CROSS_SITE_COOKIES -> siteCrossSiteCookiesPolicy = protoPolicy
                    ConfigurableSitePermission.LOCAL_NETWORK_DEVICES -> siteLocalNetworkDevicesPolicy = protoPolicy
                    ConfigurableSitePermission.LOCATION -> siteLocationPolicy = protoPolicy
                    ConfigurableSitePermission.MICROPHONE -> siteMicrophonePolicy = protoPolicy
                    ConfigurableSitePermission.NOTIFICATIONS -> siteNotificationsPolicy = protoPolicy
                    ConfigurableSitePermission.PERSISTENT_STORAGE -> sitePersistentStoragePolicy = protoPolicy
                    ConfigurableSitePermission.DRM_CONTENT -> siteDrmPolicy = protoPolicy
                }
            }
        }
    }
}

private fun GlobalPermissionPolicyProto?.toDomain(): GlobalPermissionPolicy = when (this) {
    null,
    GlobalPermissionPolicyProto.GLOBAL_PERMISSION_UNSPECIFIED,
    GlobalPermissionPolicyProto.UNRECOGNIZED,
    GlobalPermissionPolicyProto.GLOBAL_PERMISSION_ASK,
    -> GlobalPermissionPolicy.ASK_TO_ALLOW

    GlobalPermissionPolicyProto.GLOBAL_PERMISSION_BLOCKED -> GlobalPermissionPolicy.BLOCKED

    GlobalPermissionPolicyProto.GLOBAL_PERMISSION_ALLOWED -> GlobalPermissionPolicy.ALLOWED
}

private fun GlobalPermissionPolicy.toProto(): GlobalPermissionPolicyProto = when (this) {
    GlobalPermissionPolicy.ASK_TO_ALLOW -> GlobalPermissionPolicyProto.GLOBAL_PERMISSION_ASK
    GlobalPermissionPolicy.BLOCKED -> GlobalPermissionPolicyProto.GLOBAL_PERMISSION_BLOCKED
    GlobalPermissionPolicy.ALLOWED -> GlobalPermissionPolicyProto.GLOBAL_PERMISSION_ALLOWED
}
