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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.data.platform.DefaultBrowserStatusChecker
import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.data.repository.RecentSearchRepository
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.domain.ClearBrowsingDataUseCase
import com.common.lore.core.domain.CustomSearchValidationResult
import com.common.lore.core.domain.SearchEngineValidator
import com.common.lore.core.domain.extensions.InstallExtensionUseCase
import com.common.lore.core.model.data.AppIconVariant
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.AutoplayPolicy
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.CookieBannerMode
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.DohProviderId
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.model.data.HttpsOnlyMode
import com.common.lore.core.model.data.OpenLinksInAppsMode
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.model.data.UserData
import com.common.lore.feature.settings.impl.components.prewarmSettingsBadgeColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class CustomSearchUrlError {
    BLANK_OR_MALFORMED,
    INVALID_SCHEME,
    MISSING_PLACEHOLDER,
}

sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    data class Success(
        val userData: UserData,
        val isDefaultBrowser: Boolean,
        val supportsDynamicColor: Boolean,
        val openTabCount: Int = 0,
        val historyCount: Int = 0,
        val isClearingData: Boolean = false,
        val isClearDataDialogOpen: Boolean = false,
        val isAddSearchEngineDialogOpen: Boolean = false,
        val addSearchEngineNameError: Boolean = false,
        val addSearchEngineUrlError: CustomSearchUrlError? = null,
    ) : SettingsUiState
}

sealed interface SettingsEvent {
    data class ShowClearDataResult(val success: Boolean) : SettingsEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val recentSearchRepository: RecentSearchRepository,
    private val clearBrowsingData: ClearBrowsingDataUseCase,
    private val defaultBrowserChecker: DefaultBrowserStatusChecker,
    private val appIconManager: AppIconManager? = null,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val installExtensionUseCase: InstallExtensionUseCase? = null,
    private val extensionRepository: ExtensionRepository? = null,
) : ViewModel() {

    private data class LocalSettingsState(
        val isDefaultBrowser: Boolean = false,
        val isClearingData: Boolean = false,
        val isClearDataDialogOpen: Boolean = false,
        val isAddSearchEngineDialogOpen: Boolean = false,
        val addSearchEngineNameError: Boolean = false,
        val addSearchEngineUrlError: CustomSearchUrlError? = null,
    )

    private val supportsDynamicColor: Boolean = defaultBrowserChecker.supportsDynamicColor()
    private val localState = MutableStateFlow(LocalSettingsState())
    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 16)
    val events: Flow<SettingsEvent> = _events.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        userDataRepository.userData,
        localState,
        clearBrowsingData.observeOpenTabCount().onStart { emit(0) },
        clearBrowsingData.observeHistoryCount().onStart { emit(0) },
    ) { userData, local, openTabCount, historyCount ->
        SettingsUiState.Success(
            userData = userData,
            isDefaultBrowser = local.isDefaultBrowser,
            supportsDynamicColor = supportsDynamicColor,
            openTabCount = openTabCount,
            historyCount = historyCount,
            isClearingData = local.isClearingData,
            isClearDataDialogOpen = local.isClearDataDialogOpen,
            isAddSearchEngineDialogOpen = local.isAddSearchEngineDialogOpen,
            addSearchEngineNameError = local.addSearchEngineNameError,
            addSearchEngineUrlError = local.addSearchEngineUrlError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SettingsUiState.Success(
            userData = UserData(),
            isDefaultBrowser = false,
            supportsDynamicColor = supportsDynamicColor,
        ),
    )

    init {
        onRefreshDefaultBrowserStatus()
        viewModelScope.launch(ioDispatcher) {
            prewarmSettingsBadgeColors()
        }
    }

    fun onSelectSearchEngine(searchEngineId: SearchEngineId) {
        viewModelScope.launch {
            userDataRepository.setSearchEngine(searchEngineId)
        }
    }

    fun onOpenAddSearchEngineDialog() {
        localState.update {
            it.copy(
                isAddSearchEngineDialogOpen = true,
                addSearchEngineNameError = false,
                addSearchEngineUrlError = null,
            )
        }
    }

    fun onDismissAddSearchEngineDialog() {
        localState.update {
            it.copy(
                isAddSearchEngineDialogOpen = false,
                addSearchEngineNameError = false,
                addSearchEngineUrlError = null,
            )
        }
    }

    fun onAddCustomSearchEngine(name: String, url: String) {
        val trimmedName = name.trim()
        val isNameBlank = trimmedName.isEmpty()
        val urlValidation = SearchEngineValidator.validateCustomTemplate(url)
        val urlError = mapValidationError(urlValidation)

        if (isNameBlank || urlError != null) {
            localState.update {
                it.copy(
                    addSearchEngineNameError = isNameBlank,
                    addSearchEngineUrlError = urlError,
                )
            }
            return
        }

        val normalizedTemplate = (urlValidation as CustomSearchValidationResult.Valid).normalizedTemplate
        localState.update {
            it.copy(
                isAddSearchEngineDialogOpen = false,
                addSearchEngineNameError = false,
                addSearchEngineUrlError = null,
            )
        }
        viewModelScope.launch {
            userDataRepository.setSearchEngine(
                searchEngineId = SearchEngineId.CUSTOM,
                customUrlTemplate = normalizedTemplate,
                customName = trimmedName,
            )
        }
    }

    fun onSelectDarkThemeConfig(config: DarkThemeConfig) {
        viewModelScope.launch {
            userDataRepository.setDarkThemeConfig(config)
        }
    }

    fun onToggleDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setDynamicColorPreference(enabled)
        }
    }

    fun onSelectTrackingProtectionLevel(level: TrackingProtectionLevel) {
        viewModelScope.launch {
            userDataRepository.setTrackingProtectionLevel(level)
        }
    }

    fun onSelectAutoArchiveDuration(duration: AutoArchiveDuration) {
        viewModelScope.launch {
            userDataRepository.setAutoArchiveDuration(duration)
        }
    }

    fun onToggleShowSearchSuggestions(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setShowSearchSuggestions(enabled)
        }
    }

    fun onToggleShowRecentSearches(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setShowRecentSearches(enabled)
        }
    }

    fun onClearRecentSearches() {
        viewModelScope.launch {
            recentSearchRepository.clearRecentSearches()
        }
    }

    fun onToggleSearchBrowsingHistory(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setSearchBrowsingHistory(enabled)
        }
    }

    fun onToggleSearchBookmarks(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setSearchBookmarks(enabled)
        }
    }

    fun onToggleShowClipboardSuggestions(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setShowClipboardSuggestions(enabled)
        }
    }

    fun onToggleAutocompleteUrls(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setAutocompleteUrls(enabled)
        }
    }

    fun onToggleAutoOpenKeyboardOnLaunch(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setAutoOpenKeyboardOnLaunch(enabled)
        }
    }

    fun onToggleBangsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setBangsEnabled(enabled)
        }
    }

    fun onSelectAppIcon(variant: AppIconVariant) {
        viewModelScope.launch {
            userDataRepository.setAppIcon(variant)
            appIconManager?.applyIcon(variant)
        }
    }

    fun onTogglePullToRefresh(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setPullToRefreshEnabled(enabled)
        }
    }

    fun onToggleScrollToHideToolbar(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setScrollToHideToolbarEnabled(enabled)
        }
    }

    fun onToggleSwipeAddressBarToSwitchTabs(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setSwipeAddressBarToSwitchTabsEnabled(enabled)
        }
    }

    fun onSelectHttpsOnlyMode(mode: HttpsOnlyMode) {
        viewModelScope.launch {
            userDataRepository.setHttpsOnlyMode(mode)
        }
    }

    fun onSelectDohProtectionLevel(level: DohProtectionLevel) {
        viewModelScope.launch {
            userDataRepository.setDohProtectionLevel(level)
        }
    }

    fun onSelectDohProvider(providerId: DohProviderId, customUrl: String = "") {
        viewModelScope.launch {
            userDataRepository.setDohProvider(providerId, customUrl)
        }
    }

    fun onToggleGlobalPrivacyControl(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setGlobalPrivacyControlEnabled(enabled)
        }
    }

    fun onToggleBlockPrivateScreenshots(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setBlockPrivateScreenshotsEnabled(enabled)
        }
    }

    fun onSelectCookieBannerModes(
        normalMode: CookieBannerMode,
        privateMode: CookieBannerMode,
    ) {
        viewModelScope.launch {
            userDataRepository.setCookieBannerModes(normalMode, privateMode)
        }
    }

    fun onToggleTranslationOfferPopup(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setTranslationOfferPopupEnabled(enabled)
        }
    }

    fun onSelectOpenLinksInAppsMode(mode: OpenLinksInAppsMode) {
        viewModelScope.launch {
            userDataRepository.setOpenLinksInAppsMode(mode)
        }
    }

    fun onSelectAutoplayPolicy(policy: AutoplayPolicy) {
        viewModelScope.launch {
            userDataRepository.setAutoplayPolicy(policy)
        }
    }

    fun onSelectSitePermissionPolicy(
        permission: ConfigurableSitePermission,
        policy: GlobalPermissionPolicy,
    ) {
        viewModelScope.launch {
            userDataRepository.setSitePermissionPolicy(permission, policy)
        }
    }

    fun onOpenClearDataDialog() {
        localState.update { it.copy(isClearDataDialogOpen = true) }
    }

    fun onDismissClearDataDialog() {
        if (localState.value.isClearingData) return
        localState.update { it.copy(isClearDataDialogOpen = false) }
    }

    fun onConfirmClearData(categories: Set<BrowsingDataCategory>) {
        if (categories.isEmpty() || localState.value.isClearingData) return
        localState.update { it.copy(isClearingData = true) }
        viewModelScope.launch {
            val result = clearBrowsingData(categories)
            localState.update {
                it.copy(
                    isClearingData = false,
                    isClearDataDialogOpen = false,
                )
            }
            _events.tryEmit(SettingsEvent.ShowClearDataResult(success = result.isSuccess))
        }
    }

    fun onRefreshDefaultBrowserStatus() {
        viewModelScope.launch {
            val isDefault = withContext(ioDispatcher) {
                defaultBrowserChecker.isDefaultBrowser()
            }
            localState.update {
                it.copy(isDefaultBrowser = isDefault)
            }
        }
    }

    fun onToggleDeveloperOptions(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setDeveloperOptionsEnabled(enabled)
            extensionRepository?.invalidateCatalogCache()
        }
    }

    fun onSaveCustomAmoCollection(user: String, collection: String) {
        viewModelScope.launch {
            userDataRepository.setCustomAmoCollection(user, collection)
            extensionRepository?.invalidateCatalogCache()
        }
    }

    fun onInstallExtensionFromUri(uriString: String) {
        viewModelScope.launch {
            installExtensionUseCase?.fromContentUri(uriString)
        }
    }

    fun createDefaultBrowserIntent() = defaultBrowserChecker.createRequestDefaultBrowserIntent()

    private fun mapValidationError(result: CustomSearchValidationResult): CustomSearchUrlError? = when (result) {
        is CustomSearchValidationResult.Valid -> null
        CustomSearchValidationResult.BlankOrMalformed -> CustomSearchUrlError.BLANK_OR_MALFORMED
        CustomSearchValidationResult.InvalidScheme -> CustomSearchUrlError.INVALID_SCHEME
        CustomSearchValidationResult.MissingPlaceholder -> CustomSearchUrlError.MISSING_PLACEHOLDER
    }
}
