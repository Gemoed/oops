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
package com.common.oops.feature.browser.impl

import com.common.oops.core.browser.BrowserNavigationController
import com.common.oops.core.browser.BrowserPrivacyController
import com.common.oops.core.browser.BrowserTabController
import com.common.oops.core.browser.SiteSecurityController
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.model.browser.ConnectionSecurityState
import com.common.oops.core.model.browser.SitePermissionEntry
import com.common.oops.core.model.browser.SitePermissionScope
import com.common.oops.core.model.browser.SitePermissionState
import com.common.oops.core.model.browser.SiteSecurityInfo
import com.common.oops.core.model.data.AdBlockerPolicy
import com.common.oops.core.model.data.UserData
import com.common.oops.feature.browser.impl.components.security.SiteSettingsUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates in-place Site Settings sheet state, per-site protection toggles, ad blocking,
 * global Force Dark Theme, and active-tab reload for [BrowserViewModel].
 */
internal class SiteSecurityActionCoordinator(
    private val controller: SiteSecurityController,
    private val navigationController: BrowserNavigationController,
    private val privacyController: BrowserPrivacyController,
    private val tabController: BrowserTabController,
    private val userDataRepository: UserDataRepository,
    private val scope: CoroutineScope,
    private val onDismissPageOptions: () -> Unit,
) {
    private val _isSiteSettingsOpen = MutableStateFlow(false)
    val isSiteSettingsOpen: StateFlow<Boolean> = _isSiteSettingsOpen.asStateFlow()

    private val _sitePermissions = MutableStateFlow<List<SitePermissionEntry>>(emptyList())
    val sitePermissions: StateFlow<List<SitePermissionEntry>> = _sitePermissions.asStateFlow()

    val activeSiteSecurityState: StateFlow<SiteSecurityInfo?> = controller.activeSiteSecurityState

    val siteSettingsState: StateFlow<SiteSettingsUiState> = combine(
        controller.activeSiteSecurityState,
        navigationController.activeNavigationState,
        tabController.tabsState,
        userDataRepository.userData.onStart { emit(userDataRepository.cachedUserData ?: UserData()) },
    ) { securityInfo, session, tabsSnapshot, userData ->
        val selectedTab = tabsSnapshot.tabs.firstOrNull { it.id == tabsSnapshot.selectedTabId }
        val resolvedHost = securityInfo?.host?.takeIf { it.isNotBlank() }
            ?: OopsUrlUtils.extractDisplayHost(session.url)
        val resolvedSecurityInfo = securityInfo ?: SiteSecurityInfo(
            origin = "",
            host = resolvedHost,
            baseDomain = "",
            securityState = if (session.url.isBlank() || !OopsUrlUtils.isHttpOrHttpsUrl(session.url)) {
                ConnectionSecurityState.INTERNAL
            } else if (session.isSecure) {
                ConnectionSecurityState.SECURE_IDENTIFIED
            } else {
                ConnectionSecurityState.INSECURE
            },
            isPrivate = session.isPrivate,
        )
        val faviconUrl = when {
            session.url.isBlank() -> null
            !selectedTab?.faviconUrl.isNullOrBlank() -> selectedTab?.faviconUrl
            OopsUrlUtils.isHttpOrHttpsUrl(session.url) -> OopsUrlUtils.deriveDefaultFaviconUrl(session.url)
            else -> null
        }
        SiteSettingsUiState(
            pageTitle = session.title,
            pageUrl = session.url,
            faviconUrl = faviconUrl,
            securityInfo = resolvedSecurityInfo,
            isBlockAdsEnabled = userData.adBlockerPolicy.isBlockingEnabledForHost(resolvedHost),
            isGlobalAdBlockEnabled = userData.adBlockEnabled,
            isForceDarkThemeEnabled = userData.forceDarkThemeEnabled,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SiteSettingsUiState(
            pageTitle = "",
            pageUrl = "",
            faviconUrl = null,
            securityInfo = SiteSecurityInfo(
                origin = "",
                host = "",
                baseDomain = "",
                securityState = ConnectionSecurityState.INTERNAL,
            ),
            isBlockAdsEnabled = true,
            isGlobalAdBlockEnabled = true,
            isForceDarkThemeEnabled = false,
        ),
    )

    fun openSiteSettings() {
        _isSiteSettingsOpen.value = true
        refreshPermissions()
    }

    fun closeSiteSettings() {
        _isSiteSettingsOpen.value = false
    }

    fun refreshPermissions() {
        val info = activeSiteSecurityState.value ?: return
        if (info.origin.isBlank()) {
            _sitePermissions.value = emptyList()
            return
        }
        scope.launch {
            _sitePermissions.value = controller.getSitePermissions(info.origin, info.isPrivate)
        }
    }

    fun toggleTrackingProtection(exempt: Boolean) {
        val info = activeSiteSecurityState.value ?: return
        if (info.origin.isBlank()) return
        scope.launch {
            controller.setTrackingProtectionException(info.origin, exempt, info.isPrivate)
            navigationController.reload()
        }
    }

    fun toggleCookieBannerException(exempt: Boolean) {
        val info = activeSiteSecurityState.value ?: return
        val domain = info.baseDomain.ifBlank { info.host }
        if (domain.isBlank()) return
        scope.launch {
            controller.setCookieBannerException(domain, exempt, info.isPrivate)
            navigationController.reload()
        }
    }

    fun toggleBlockAds(enabled: Boolean) {
        val info = activeSiteSecurityState.value ?: return
        val host = AdBlockerPolicy.normalizeHost(info.host)
        if (host.isBlank()) return
        scope.launch {
            val current = userDataRepository.cachedUserData ?: userDataRepository.userData.first()
            val nextPolicy = current.adBlockerPolicy.withSiteEnabled(host, enabled)
            userDataRepository.setAdBlockSiteEnabled(host, enabled)
            privacyController.setAdBlockerPolicy(nextPolicy)
            navigationController.reload()
        }
    }

    fun toggleForceDarkTheme(enabled: Boolean) {
        scope.launch {
            userDataRepository.setForceDarkThemeEnabled(enabled)
            privacyController.setForceDarkThemeEnabled(enabled)
            navigationController.reload()
        }
    }

    fun updatePermission(scopePerm: SitePermissionScope, decision: SitePermissionState) {
        val info = activeSiteSecurityState.value ?: return
        if (info.origin.isBlank()) return
        scope.launch {
            controller.setSitePermission(info.origin, scopePerm, decision, info.isPrivate)
            _sitePermissions.update { current ->
                current.map { entry ->
                    if (entry.scope == scopePerm) entry.copy(decision = decision) else entry
                }
            }
        }
    }

    fun clearSiteData(onCleared: () -> Unit) {
        val info = activeSiteSecurityState.value ?: return
        val domain = info.baseDomain.ifBlank { info.host }
        if (domain.isBlank()) return
        scope.launch {
            controller.clearSiteData(domain).onSuccess {
                _sitePermissions.value = emptyList()
                _isSiteSettingsOpen.value = false
                onDismissPageOptions()
                onCleared()
            }
        }
    }
}
