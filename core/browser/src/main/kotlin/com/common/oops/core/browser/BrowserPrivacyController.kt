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

import com.common.oops.core.model.data.AdBlockerPolicy
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.DohProtectionLevel
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.SitePermissionSettings
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData

/**
 * Engine-agnostic privacy, tracking protection, HTTPS-Only, DoH, and storage clearing contract.
 */
interface BrowserPrivacyController {
    /** Seeds initial runtime security config from already-cached persisted preferences. */
    fun primeInitialRuntimeConfig(userData: UserData) = Unit

    fun setTrackingProtectionLevel(level: TrackingProtectionLevel)

    fun setHttpsOnlyMode(mode: HttpsOnlyMode)

    fun setDohSettings(level: DohProtectionLevel, providerUri: String)

    fun setGlobalPrivacyControlEnabled(enabled: Boolean)

    fun setSitePermissionSettings(settings: SitePermissionSettings)

    fun setCookieBannerMode(normalMode: CookieBannerMode, privateMode: CookieBannerMode) = Unit

    fun setPreferredColorScheme(darkThemeConfig: DarkThemeConfig) = Unit

    fun setAdBlockerPolicy(policy: AdBlockerPolicy) = Unit

    fun setForceDarkThemeEnabled(enabled: Boolean) = Unit

    fun allowHttpsOnlyBypassAndReload()

    suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit>
}
