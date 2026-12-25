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
import com.common.oops.core.domain.CustomSearchValidationResult
import com.common.oops.core.domain.SearchEngineValidator
import com.common.oops.core.model.data.AppIconVariant
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.AutoplayPolicy
import com.common.oops.core.model.data.ConfigurableSitePermission
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.CustomSearchEngine
import com.common.oops.core.model.data.CustomSearchEngineOperationResult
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
import java.util.UUID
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
        val current = currentUserData
        when {
            searchEngineId != SearchEngineId.CUSTOM -> _userData.tryEmit(
                current.withEngineSelection(
                    engines = current.customSearchEngines,
                    searchEngineId = searchEngineId,
                    selectedCustomId = null,
                ),
            )

            customUrlTemplate != null || customName != null -> {
                val existing = current.customSearchEngines.firstOrNull {
                    it.id == current.selectedCustomSearchEngineId
                } ?: current.customSearchEngines.firstOrNull { it.id == "legacy-custom" }
                val validation = customUrlTemplate?.let(SearchEngineValidator::validateCustomTemplate)
                val normalizedUrl = when {
                    customUrlTemplate == null -> existing?.urlTemplate.orEmpty()
                    validation is CustomSearchValidationResult.Valid -> validation.normalizedTemplate
                    else -> existing?.urlTemplate.orEmpty()
                }
                val engineName = customName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: existing?.name?.takeIf { it.isNotBlank() }
                    ?: "Custom"
                if (normalizedUrl.isBlank()) {
                    emitSelection(current, current.customSearchEngines, SearchEngineId.CUSTOM, current.selectedCustomSearchEngineId)
                } else {
                    val updated = CustomSearchEngine(
                        id = existing?.id ?: "legacy-custom",
                        name = engineName,
                        urlTemplate = normalizedUrl,
                    )
                    val engines = if (existing != null) {
                        current.customSearchEngines.map { if (it.id == existing.id) updated else it }
                    } else {
                        current.customSearchEngines + updated
                    }
                    emitSelection(current, engines, SearchEngineId.CUSTOM, updated.id)
                }
            }

            else -> emitSelection(
                current,
                current.customSearchEngines,
                SearchEngineId.CUSTOM,
                current.selectedCustomSearchEngineId,
            )
        }
    }

    override suspend fun selectSearchEngine(
        searchEngineId: SearchEngineId,
        selectedCustomEngineId: String?,
    ) {
        val current = currentUserData
        if (searchEngineId == SearchEngineId.CUSTOM) {
            val resolvedId = selectedCustomEngineId
                ?.takeIf { id -> current.customSearchEngines.any { it.id == id } }
                ?: current.selectedCustomSearchEngineId
                    ?.takeIf { id -> current.customSearchEngines.any { it.id == id } }
                ?: current.customSearchEngines.firstOrNull()?.id
            emitSelection(
                current = current,
                engines = current.customSearchEngines,
                searchEngineId = if (resolvedId == null) SearchEngineId.GOOGLE else SearchEngineId.CUSTOM,
                selectedCustomId = resolvedId,
            )
        } else {
            emitSelection(current, current.customSearchEngines, searchEngineId, null)
        }
    }

    override suspend fun addCustomSearchEngine(
        name: String,
        urlTemplate: String,
    ): CustomSearchEngineOperationResult {
        val current = currentUserData
        val trimmedName = name.trim()
        val validation = SearchEngineValidator.validateCustomTemplate(urlTemplate)
        val validationError = validation.toOperationError(trimmedName)
        if (validationError != null) return validationError
        val normalized = (validation as CustomSearchValidationResult.Valid).normalizedTemplate
        val existingIds = current.customSearchEngines.map { it.id }.toSet()
        var newId = UUID.randomUUID().toString()
        while (newId in existingIds) {
            newId = UUID.randomUUID().toString()
        }
        val engine = CustomSearchEngine(id = newId, name = trimmedName, urlTemplate = normalized)
        emitSelection(
            current = current,
            engines = current.customSearchEngines + engine,
            searchEngineId = SearchEngineId.CUSTOM,
            selectedCustomId = engine.id,
        )
        return CustomSearchEngineOperationResult.Success(engine)
    }

    override suspend fun updateCustomSearchEngine(
        id: String,
        name: String,
        urlTemplate: String,
    ): CustomSearchEngineOperationResult {
        val current = currentUserData
        val trimmedName = name.trim()
        val validation = SearchEngineValidator.validateCustomTemplate(urlTemplate)
        val validationError = validation.toOperationError(trimmedName)
        if (validationError != null) return validationError
        val existing = current.customSearchEngines.firstOrNull { it.id == id }
            ?: return CustomSearchEngineOperationResult.NotFound
        val normalized = (validation as CustomSearchValidationResult.Valid).normalizedTemplate
        val updated = existing.copy(name = trimmedName, urlTemplate = normalized)
        emitSelection(
            current = current,
            engines = current.customSearchEngines.map { if (it.id == id) updated else it },
            searchEngineId = current.searchEngineId,
            selectedCustomId = current.selectedCustomSearchEngineId,
        )
        return CustomSearchEngineOperationResult.Success(updated)
    }

    override suspend fun deleteCustomSearchEngine(id: String) {
        val current = currentUserData
        if (current.customSearchEngines.none { it.id == id }) return
        val remaining = current.customSearchEngines.filterNot { it.id == id }
        val activeCustomDeleted = current.searchEngineId == SearchEngineId.CUSTOM &&
            (
                current.selectedCustomSearchEngineId == id ||
                    remaining.none { it.id == current.selectedCustomSearchEngineId }
                )
        if (activeCustomDeleted) {
            emitSelection(current, remaining, SearchEngineId.GOOGLE, null)
        } else {
            emitSelection(
                current = current,
                engines = remaining,
                searchEngineId = current.searchEngineId,
                selectedCustomId = current.selectedCustomSearchEngineId
                    ?.takeIf { selectedId -> remaining.any { it.id == selectedId } },
            )
        }
    }

    private fun emitSelection(
        current: UserData,
        engines: List<CustomSearchEngine>,
        searchEngineId: SearchEngineId,
        selectedCustomId: String?,
    ) {
        _userData.tryEmit(
            current.withEngineSelection(engines, searchEngineId, selectedCustomId),
        )
    }

    private fun UserData.withEngineSelection(
        engines: List<CustomSearchEngine>,
        searchEngineId: SearchEngineId,
        selectedCustomId: String?,
    ): UserData {
        val resolvedSelectedId = when (searchEngineId) {
            SearchEngineId.CUSTOM -> {
                selectedCustomId?.takeIf { id -> engines.any { it.id == id } }
                    ?: engines.firstOrNull()?.id
            }

            else -> selectedCustomId?.takeIf { id -> engines.any { it.id == id } }
        }
        return copy(
            searchEngineId = searchEngineId,
            customSearchEngines = engines,
            selectedCustomSearchEngineId = resolvedSelectedId,
        )
    }

    private fun CustomSearchValidationResult.toOperationError(
        trimmedName: String,
    ): CustomSearchEngineOperationResult.ValidationError? {
        val nameBlank = trimmedName.isEmpty()
        val urlError = takeUnless { it is CustomSearchValidationResult.Valid }
        return if (nameBlank || urlError != null) {
            CustomSearchEngineOperationResult.ValidationError(nameBlank = nameBlank, urlError = urlError)
        } else {
            null
        }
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

    override suspend fun setDeleteDownloadedFilesFromDevice(enabled: Boolean) {
        _userData.tryEmit(currentUserData.copy(deleteDownloadedFilesFromDevice = enabled))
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
