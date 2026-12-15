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
package com.common.oops.core.datastore

import androidx.datastore.core.DataStore
import com.common.oops.core.model.data.AdBlockerPolicy
import com.common.oops.core.model.data.AppIconVariant
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.AutoplayPolicy
import com.common.oops.core.model.data.ConfigurableSitePermission
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.DohProtectionLevel
import com.common.oops.core.model.data.DohProviderId
import com.common.oops.core.model.data.GlobalPermissionPolicy
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.SitePermissionSettings
import com.common.oops.core.model.data.ThemeBrand
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class OopsPreferencesDataSource @Inject constructor(
    private val userPreferences: DataStore<UserPreferences>,
) {
    val userData = userPreferences.data.map {
        it.toUserData()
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

    suspend fun setDeveloperOptionsEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { developerOptionsEnabled = enabled }
        }
    }

    suspend fun setCustomAmoCollection(user: String, collection: String) {
        userPreferences.updateData {
            it.copy {
                customAmoUser = user.trim()
                customAmoCollection = collection.trim()
            }
        }
    }

    suspend fun setBlockPrivateScreenshotsEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { blockPrivateScreenshotsEnabled = enabled }
        }
    }

    suspend fun setCookieBannerModes(
        normalMode: CookieBannerMode,
        privateMode: CookieBannerMode,
    ) {
        userPreferences.updateData {
            it.copy {
                cookieBannerModeNormal = normalMode.toProto()
                cookieBannerModePrivate = privateMode.toProto()
            }
        }
    }

    suspend fun setTranslationOfferPopupEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { translationOfferPopupEnabled = enabled }
        }
    }

    suspend fun setBangsEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { bangsEnabled = enabled }
        }
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        userPreferences.updateData {
            it.copy { hasCompletedOnboarding = completed }
        }
    }

    suspend fun incrementDefaultBrowserPromptAttempts() {
        userPreferences.updateData {
            it.copy { defaultBrowserPromptAttempts += 1 }
        }
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { adBlockEnabled = enabled }
        }
    }

    suspend fun setForceDarkThemeEnabled(enabled: Boolean) {
        userPreferences.updateData {
            it.copy { forceDarkThemeEnabled = enabled }
        }
    }

    suspend fun setAdBlockSiteEnabled(host: String, enabled: Boolean) {
        val normalizedHost = AdBlockerPolicy.normalizeHost(host)
        if (normalizedHost.isBlank()) return
        userPreferences.updateData { prefs ->
            val currentPolicy = prefs.toUserData().adBlockerPolicy
            val nextPolicy = currentPolicy.withSiteEnabled(normalizedHost, enabled)
            prefs.copy {
                adBlockAllowlistedHosts.clear()
                adBlockAllowlistedHosts.addAll(nextPolicy.allowlistedHosts.sorted())
                adBlockEnabledHosts.clear()
                adBlockEnabledHosts.addAll(nextPolicy.enabledOverrideHosts.sorted())
            }
        }
    }
}
