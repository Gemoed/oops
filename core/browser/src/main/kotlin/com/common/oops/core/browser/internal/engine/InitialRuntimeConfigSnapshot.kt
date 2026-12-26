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
package com.common.oops.core.browser.internal.engine

import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.DohProtectionLevel
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.TrackingProtectionLevel

/**
 * Lightweight snapshot of persisted privacy/security defaults used to configure the Gecko
 * runtime once on cold start and to skip unchanged re-applications on subsequent emissions.
 */
internal data class InitialRuntimeConfigSnapshot(
    val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT,
    val httpsOnlyMode: HttpsOnlyMode = HttpsOnlyMode.ALL_TABS,
    val cookieBannerMode: CookieBannerMode = CookieBannerMode.REJECT_ALL,
    val cookieBannerPrivateMode: CookieBannerMode = cookieBannerMode,
    val dohMode: DohProtectionLevel = DohProtectionLevel.DEFAULT,
    val dohUri: String = "",
    val globalPrivacyControlEnabled: Boolean = true,
    val adBlockerEnabled: Boolean = true,
    val forceDarkEnabled: Boolean = false,
    val forceDarkEverInstalled: Boolean = false,
) {
    companion object {
        /** Fail-closed defaults used when no persisted preference exists yet. */
        val FAIL_CLOSED_DEFAULTS = InitialRuntimeConfigSnapshot()
    }
}
