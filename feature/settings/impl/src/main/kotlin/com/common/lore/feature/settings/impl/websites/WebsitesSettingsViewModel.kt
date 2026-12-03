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
package com.common.lore.feature.settings.impl.websites

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.model.data.AutoplayPolicy
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.model.data.SitePermissionSettings
import com.common.lore.core.model.data.UserData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
internal data class WebsitesSlice(
    val sitePermissions: SitePermissionSettings = SitePermissionSettings(),
)

@HiltViewModel
internal class WebsitesSettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
) : ViewModel() {

    val uiState: StateFlow<WebsitesSlice> = userDataRepository.userData
        .map { WebsitesSlice(sitePermissions = it.sitePermissions) }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WebsitesSlice(
                sitePermissions = (userDataRepository.cachedUserData ?: UserData()).sitePermissions,
            ),
        )

    fun onSelectAutoplayPolicy(policy: AutoplayPolicy) {
        viewModelScope.launch { userDataRepository.setAutoplayPolicy(policy) }
    }

    fun onSelectSitePermissionPolicy(
        permission: ConfigurableSitePermission,
        policy: GlobalPermissionPolicy,
    ) {
        viewModelScope.launch { userDataRepository.setSitePermissionPolicy(permission, policy) }
    }
}
