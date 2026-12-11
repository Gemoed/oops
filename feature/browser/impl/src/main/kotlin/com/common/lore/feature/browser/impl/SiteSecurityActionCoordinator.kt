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
package com.common.lore.feature.browser.impl

import com.common.lore.core.browser.SiteSecurityController
import com.common.lore.core.model.browser.SitePermissionEntry
import com.common.lore.core.model.browser.SitePermissionScope
import com.common.lore.core.model.browser.SitePermissionState
import com.common.lore.core.model.browser.SiteSecurityInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates Site Security & Connection sheet state and actions for [BrowserViewModel]
 * so [BrowserViewModel] stays concise and modular.
 */
internal class SiteSecurityActionCoordinator(
    private val controller: SiteSecurityController,
    private val scope: CoroutineScope,
    private val onDismissPageOptions: () -> Unit,
) {
    private val _isSheetOpen = MutableStateFlow(false)
    val isSheetOpen: StateFlow<Boolean> = _isSheetOpen.asStateFlow()

    private val _sitePermissions = MutableStateFlow<List<SitePermissionEntry>>(emptyList())
    val sitePermissions: StateFlow<List<SitePermissionEntry>> = _sitePermissions.asStateFlow()

    val activeSiteSecurityState: StateFlow<SiteSecurityInfo?> = controller.activeSiteSecurityState

    fun openSheet() {
        onDismissPageOptions()
        _isSheetOpen.value = true
        refreshPermissions()
    }

    fun dismissSheet() {
        _isSheetOpen.value = false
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
        }
    }

    fun toggleCookieBannerException(exempt: Boolean) {
        val info = activeSiteSecurityState.value ?: return
        val domain = info.baseDomain.ifBlank { info.host }
        if (domain.isBlank()) return
        scope.launch {
            controller.setCookieBannerException(domain, exempt, info.isPrivate)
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
                _isSheetOpen.value = false
                onCleared()
            }
        }
    }
}
