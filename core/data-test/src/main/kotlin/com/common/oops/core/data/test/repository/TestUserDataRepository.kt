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
package com.common.oops.core.data.test.repository

import com.common.oops.core.data.repository.UserDataRepository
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
import com.common.oops.core.model.data.ThemeBrand
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filterNotNull
import javax.inject.Inject
import javax.inject.Singleton

val emptyUserData = UserData(
    themeBrand = ThemeBrand.DEFAULT,
    darkThemeConfig = DarkThemeConfig.FOLLOW_SYSTEM,
    useDynamicColor = false,
)

@Singleton
class TestUserDataRepository @Inject constructor() : UserDataRepository {
    private val _userData = MutableSharedFlow<UserData>(
        replay = 1,
        onBufferOverflow = DROP_OLDEST,
    )

    private val currentUserData
        get() = _userData.replayCache.firstOrNull() ?: emptyUserData

    override val cachedUserData: UserData?
        get() = _userData.replayCache.firstOrNull()

    override val userData: Flow<UserData> = _userData.filterNotNull()

    init {
        _userData.tryEmit(emptyUserData)
    }

    override suspend fun setThemeBrand(themeBrand: ThemeBrand) {
        _userData.tryEmit(currentUserData.copy(themeBrand = themeBrand))
    }

    override suspend fun setDarkThemeConfig(darkThemeConfig: DarkThemeConfig) {
        _userData.tryEmit(currentUserData.copy(darkThemeConfig = darkThemeConfig))
    }

    override suspend fun setDynamicColorPreference(useDynamicColor: Boolean) {
        _userData.tryEmit(currentUserData.copy(useDynamicColor = useDynamicColor))
    }

    override suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
        _userData.tryEmit(currentUserData.copy(trackingProtectionLevel = level))
    }

    override suspend fun setSearchEngine(
        searchEngineId: SearchEngineId,
        customUrlTemplate: String?,
        customName: String?,
    ) {
        _userData.tryEmit(
            currentUserData.copy(
                searchEngineId = searchEngineId,
                customSearchEngineUrl = customUrlTemplate ?: currentUserData.customSearchEngineUrl,
                customSearchEngineName = customName ?: currentUserData.customSearchEngineName,
            ),
        )
    }

    override suspend fun setAutoArchiveDuration(duration: AutoArchiveDuration) {
        _userData.tryEmit(currentUserData.copy(autoArchiveDuration = duration))
    }

    override suspend fun setShowSearchSuggestions(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(showSearchSuggestions = enabled))
    }

    override suspend fun setShowRecentSearches(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(showRecentSearches = enabled))
    }

    override suspend fun setSearchBrowsingHistory(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(searchBrowsingHistory = enabled))
    }

    override suspend fun setSearchBookmarks(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(searchBookmarks = enabled))
    }

    override suspend fun setShowClipboardSuggestions(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(showClipboardSuggestions = enabled))
    }

    override suspend fun setAutocompleteUrls(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(autocompleteUrls = enabled))
    }

    override suspend fun setAutoOpenKeyboardOnLaunch(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(autoOpenKeyboardOnLaunch = enabled))
    }

    override suspend fun setAppIcon(variant: AppIconVariant) {
        _userData.tryEmit(currentUserData.copy(appIcon = variant))
    }

    override suspend fun setPullToRefreshEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(pullToRefreshEnabled = enabled))
    }

    override suspend fun setScrollToHideToolbarEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(scrollToHideToolbarEnabled = enabled))
    }

    override suspend fun setSwipeAddressBarToSwitchTabsEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(swipeAddressBarToSwitchTabsEnabled = enabled))
    }

    override suspend fun setHttpsOnlyMode(mode: HttpsOnlyMode) {
        _userData.tryEmit(currentUserData.copy(httpsOnlyMode = mode))
    }

    override suspend fun setDohProtectionLevel(level: DohProtectionLevel) {
        _userData.tryEmit(currentUserData.copy(dohProtectionLevel = level))
    }

    override suspend fun setDohProvider(providerId: DohProviderId, customUrl: String) {
        _userData.tryEmit(
            currentUserData.copy(
                dohProviderId = providerId,
                dohCustomProviderUrl = if (providerId == DohProviderId.CUSTOM) {
                    customUrl
                } else {
                    currentUserData.dohCustomProviderUrl
                },
            ),
        )
    }

    override suspend fun setGlobalPrivacyControlEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(globalPrivacyControlEnabled = enabled))
    }

    override suspend fun setOpenLinksInAppsMode(mode: OpenLinksInAppsMode) {
        _userData.tryEmit(currentUserData.copy(openLinksInAppsMode = mode))
    }

    override suspend fun setAutoplayPolicy(policy: AutoplayPolicy) {
        _userData.tryEmit(
            currentUserData.copy(
                sitePermissions = currentUserData.sitePermissions.copy(autoplay = policy),
            ),
        )
    }

    override suspend fun setSitePermissionPolicy(
        permission: ConfigurableSitePermission,
        policy: GlobalPermissionPolicy,
    ) {
        val updatedPermissions = when (permission) {
            ConfigurableSitePermission.CAMERA -> currentUserData.sitePermissions.copy(camera = policy)

            ConfigurableSitePermission.CROSS_SITE_COOKIES ->
                currentUserData.sitePermissions.copy(crossSiteCookies = policy)

            ConfigurableSitePermission.LOCAL_NETWORK_DEVICES ->
                currentUserData.sitePermissions.copy(localNetworkDevices = policy)

            ConfigurableSitePermission.LOCATION -> currentUserData.sitePermissions.copy(location = policy)

            ConfigurableSitePermission.MICROPHONE -> currentUserData.sitePermissions.copy(microphone = policy)

            ConfigurableSitePermission.NOTIFICATIONS -> currentUserData.sitePermissions.copy(notifications = policy)

            ConfigurableSitePermission.PERSISTENT_STORAGE ->
                currentUserData.sitePermissions.copy(persistentStorage = policy)

            ConfigurableSitePermission.DRM_CONTENT -> currentUserData.sitePermissions.copy(drmContent = policy)
        }
        _userData.tryEmit(currentUserData.copy(sitePermissions = updatedPermissions))
    }

    override suspend fun setDeveloperOptionsEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(developerOptionsEnabled = enabled))
    }

    override suspend fun setCustomAmoCollection(user: String, collection: String) {
        _userData.tryEmit(
            currentUserData.copy(
                customAmoUser = user.trim(),
                customAmoCollection = collection.trim(),
            ),
        )
    }

    override suspend fun setBlockPrivateScreenshotsEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(blockPrivateScreenshotsEnabled = enabled))
    }

    override suspend fun setCookieBannerModes(
        normalMode: CookieBannerMode,
        privateMode: CookieBannerMode,
    ) {
        _userData.tryEmit(
            currentUserData.copy(
                cookieBannerModeNormal = normalMode,
                cookieBannerModePrivate = privateMode,
            ),
        )
    }

    override suspend fun setTranslationOfferPopupEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(translationOfferPopupEnabled = enabled))
    }

    override suspend fun setBangsEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(bangsEnabled = enabled))
    }

    override suspend fun setHasCompletedOnboarding(completed: Boolean) {
        _userData.tryEmit(currentUserData.copy(hasCompletedOnboarding = completed))
    }

    override suspend fun incrementDefaultBrowserPromptAttempts() {
        _userData.tryEmit(
            currentUserData.copy(
                defaultBrowserPromptAttempts = currentUserData.defaultBrowserPromptAttempts + 1,
            ),
        )
    }

    override suspend fun setAdBlockEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(adBlockEnabled = enabled))
    }

    override suspend fun setForceDarkThemeEnabled(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(forceDarkThemeEnabled = enabled))
    }

    override suspend fun setAdBlockSiteEnabled(host: String, enabled: Boolean) {
        val nextPolicy = currentUserData.adBlockerPolicy.withSiteEnabled(host, enabled)
        _userData.tryEmit(
            currentUserData.copy(
                adBlockAllowlistedHosts = nextPolicy.allowlistedHosts,
                adBlockEnabledHosts = nextPolicy.enabledOverrideHosts,
            ),
        )
    }

    /**
     * A test-only API to emit specific [UserData] states.
     */
    fun sendUserData(userData: UserData) {
        _userData.tryEmit(userData)
    }
}
