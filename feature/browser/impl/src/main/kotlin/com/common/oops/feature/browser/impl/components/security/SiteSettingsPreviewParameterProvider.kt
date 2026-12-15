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
package com.common.oops.feature.browser.impl.components.security

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.oops.core.model.browser.ConnectionSecurityState
import com.common.oops.core.model.browser.CookieBannerPageStatus
import com.common.oops.core.model.browser.SiteSecurityInfo

internal class SiteSettingsPreviewParameterProvider : PreviewParameterProvider<SiteSettingsUiState> {
    override val values: Sequence<SiteSettingsUiState> = sequenceOf(
        SiteSettingsUiState(
            pageTitle = "Kotlin Programming Language",
            pageUrl = "https://kotlinlang.org/docs/home.html",
            faviconUrl = null,
            securityInfo = SiteSecurityInfo(
                origin = "https://kotlinlang.org",
                host = "kotlinlang.org",
                baseDomain = "kotlinlang.org",
                securityState = ConnectionSecurityState.SECURE_VERIFIED,
                certificateIssuer = "Let's Encrypt",
                blockedTrackerCount = 4,
                cookieBannerStatus = CookieBannerPageStatus.HANDLED,
            ),
            isBlockAdsEnabled = true,
            isGlobalAdBlockEnabled = true,
            isForceDarkThemeEnabled = false,
        ),
        SiteSettingsUiState(
            pageTitle = "Example Light Website",
            pageUrl = "http://example.org/news/article-with-very-long-url-path",
            faviconUrl = null,
            securityInfo = SiteSecurityInfo(
                origin = "http://example.org",
                host = "example.org",
                baseDomain = "example.org",
                securityState = ConnectionSecurityState.INSECURE,
                blockedTrackerCount = 0,
                isTrackingProtectionException = true,
                cookieBannerStatus = CookieBannerPageStatus.SITE_EXEMPTED,
            ),
            isBlockAdsEnabled = false,
            isGlobalAdBlockEnabled = false,
            isForceDarkThemeEnabled = true,
        ),
        SiteSettingsUiState(
            pageTitle = "New Tab",
            pageUrl = "about:blank",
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
}
