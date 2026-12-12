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
package com.common.oops.core.browser

import com.common.oops.core.model.browser.SitePermissionEntry
import com.common.oops.core.model.browser.SitePermissionScope
import com.common.oops.core.model.browser.SitePermissionState
import com.common.oops.core.model.browser.SiteSecurityInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Public contract for inspecting and overriding per-site connection security, permissions,
 * tracking protection exemptions, and cookie banner exceptions.
 */
interface SiteSecurityController {
    val activeSiteSecurityState: StateFlow<SiteSecurityInfo?>
        get() = EmptySiteSecurityStateFlow

    suspend fun getSitePermissions(origin: String, isPrivate: Boolean): List<SitePermissionEntry> = emptyList()

    suspend fun setSitePermission(
        origin: String,
        scope: SitePermissionScope,
        decision: SitePermissionState,
        isPrivate: Boolean,
    ) = Unit

    suspend fun setTrackingProtectionException(origin: String, exempt: Boolean, isPrivate: Boolean) = Unit

    suspend fun setCookieBannerException(domain: String, exempt: Boolean, isPrivate: Boolean) = Unit

    suspend fun clearSiteData(domain: String): Result<Unit> = Result.success(Unit)

    private companion object {
        val EmptySiteSecurityStateFlow = MutableStateFlow<SiteSecurityInfo?>(null)
    }
}
