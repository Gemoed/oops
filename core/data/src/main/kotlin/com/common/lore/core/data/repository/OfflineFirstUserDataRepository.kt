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
package com.common.lore.core.data.repository

import com.common.lore.core.common.network.di.ApplicationScope
import com.common.lore.core.datastore.LorePreferencesDataSource
import com.common.lore.core.model.data.AppIconVariant
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.AutoplayPolicy
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.CookieBannerMode
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.DohProviderId
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.model.data.HttpsOnlyMode
import com.common.lore.core.model.data.OpenLinksInAppsMode
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.ThemeBrand
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.model.data.UserData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class OfflineFirstUserDataRepository @Inject constructor(
    private val lorePreferencesDataSource: LorePreferencesDataSource,
    @ApplicationScope appScope: CoroutineScope,
) : UserDataRepository {
    constructor(lorePreferencesDataSource: LorePreferencesDataSource) : this(
        lorePreferencesDataSource = lorePreferencesDataSource,
        appScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
    )

    private val warmUserData: StateFlow<UserData?> = lorePreferencesDataSource.userData
        .stateIn(
            scope = appScope,
            started = SharingStarted.Eagerly,
            initialValue = null,
        )

    override val cachedUserData: UserData?
        get() = warmUserData.value

    override val userData: Flow<UserData> = warmUserData.filterNotNull()

    override suspend fun setThemeBrand(themeBrand: ThemeBrand) {
        lorePreferencesDataSource.setThemeBrand(themeBrand)
    }

    override suspend fun setDarkThemeConfig(darkThemeConfig: DarkThemeConfig) {
        lorePreferencesDataSource.setDarkThemeConfig(darkThemeConfig)
    }

    override suspend fun setDynamicColorPreference(useDynamicColor: Boolean) {
        lorePreferencesDataSource.setDynamicColorPreference(useDynamicColor)
    }

    override suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
        lorePreferencesDataSource.setTrackingProtectionLevel(level)
    }

    override suspend fun setSearchEngine(
        searchEngineId: SearchEngineId,
        customUrlTemplate: String?,
        customName: String?,
    ) {
        lorePreferencesDataSource.setSearchEngine(searchEngineId, customUrlTemplate, customName)
    }

    override suspend fun setAutoArchiveDuration(duration: AutoArchiveDuration) {
        lorePreferencesDataSource.setAutoArchiveDuration(duration)
    }

    override suspend fun setShowSearchSuggestions(enabled: Boolean) {
        lorePreferencesDataSource.setShowSearchSuggestions(enabled)
    }

    override suspend fun setShowRecentSearches(enabled: Boolean) {
        lorePreferencesDataSource.setShowRecentSearches(enabled)
    }

    override suspend fun setSearchBrowsingHistory(enabled: Boolean) {
        lorePreferencesDataSource.setSearchBrowsingHistory(enabled)
    }

    override suspend fun setSearchBookmarks(enabled: Boolean) {
        lorePreferencesDataSource.setSearchBookmarks(enabled)
    }

    override suspend fun setShowClipboardSuggestions(enabled: Boolean) {
        lorePreferencesDataSource.setShowClipboardSuggestions(enabled)
    }

    override suspend fun setAutocompleteUrls(enabled: Boolean) {
        lorePreferencesDataSource.setAutocompleteUrls(enabled)
    }

    override suspend fun setAutoOpenKeyboardOnLaunch(enabled: Boolean) {
        lorePreferencesDataSource.setAutoOpenKeyboardOnLaunch(enabled)
    }

    override suspend fun setAppIcon(variant: AppIconVariant) {
        lorePreferencesDataSource.setAppIcon(variant)
    }

    override suspend fun setPullToRefreshEnabled(enabled: Boolean) {
        lorePreferencesDataSource.setPullToRefreshEnabled(enabled)
    }

    override suspend fun setScrollToHideToolbarEnabled(enabled: Boolean) {
        lorePreferencesDataSource.setScrollToHideToolbarEnabled(enabled)
    }

    override suspend fun setSwipeAddressBarToSwitchTabsEnabled(enabled: Boolean) {
        lorePreferencesDataSource.setSwipeAddressBarToSwitchTabsEnabled(enabled)
    }

    override suspend fun setHttpsOnlyMode(mode: HttpsOnlyMode) {
        lorePreferencesDataSource.setHttpsOnlyMode(mode)
    }

    override suspend fun setDohProtectionLevel(level: DohProtectionLevel) {
        lorePreferencesDataSource.setDohProtectionLevel(level)
    }

    override suspend fun setDohProvider(providerId: DohProviderId, customUrl: String) {
        lorePreferencesDataSource.setDohProvider(providerId, customUrl)
    }

    override suspend fun setGlobalPrivacyControlEnabled(enabled: Boolean) {
        lorePreferencesDataSource.setGlobalPrivacyControlEnabled(enabled)
    }

    override suspend fun setOpenLinksInAppsMode(mode: OpenLinksInAppsMode) {
        lorePreferencesDataSource.setOpenLinksInAppsMode(mode)
    }

    override suspend fun setAutoplayPolicy(policy: AutoplayPolicy) {
        lorePreferencesDataSource.setAutoplayPolicy(policy)
    }

    override suspend fun setSitePermissionPolicy(
        permission: ConfigurableSitePermission,
        policy: GlobalPermissionPolicy,
    ) {
        lorePreferencesDataSource.setSitePermissionPolicy(permission, policy)
    }

    override suspend fun setDeveloperOptionsEnabled(enabled: Boolean) {
        lorePreferencesDataSource.setDeveloperOptionsEnabled(enabled)
    }

    override suspend fun setCustomAmoCollection(user: String, collection: String) {
        lorePreferencesDataSource.setCustomAmoCollection(user, collection)
    }

    override suspend fun setBlockPrivateScreenshotsEnabled(enabled: Boolean) {
        lorePreferencesDataSource.setBlockPrivateScreenshotsEnabled(enabled)
    }

    override suspend fun setCookieBannerModes(
        normalMode: CookieBannerMode,
        privateMode: CookieBannerMode,
    ) {
        lorePreferencesDataSource.setCookieBannerModes(normalMode, privateMode)
    }

    override suspend fun setTranslationOfferPopupEnabled(enabled: Boolean) {
        lorePreferencesDataSource.setTranslationOfferPopupEnabled(enabled)
    }

    override suspend fun setBangsEnabled(enabled: Boolean) {
        lorePreferencesDataSource.setBangsEnabled(enabled)
    }

    override suspend fun setHasCompletedOnboarding(completed: Boolean) {
        lorePreferencesDataSource.setHasCompletedOnboarding(completed)
    }
}
