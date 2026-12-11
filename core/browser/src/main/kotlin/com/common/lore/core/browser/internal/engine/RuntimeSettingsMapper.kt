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
package com.common.lore.core.browser.internal.engine

import com.common.lore.core.model.data.CookieBannerMode
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.HttpsOnlyMode
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * Maps Lore domain privacy/security policies to [GeckoRuntimeSettings].
 */
internal object RuntimeSettingsMapper {

    fun mapHttpsOnlyMode(mode: HttpsOnlyMode): Int = when (mode) {
        HttpsOnlyMode.OFF -> GeckoRuntimeSettings.ALLOW_ALL
        HttpsOnlyMode.ALL_TABS -> GeckoRuntimeSettings.HTTPS_ONLY
        HttpsOnlyMode.PRIVATE_TABS -> GeckoRuntimeSettings.HTTPS_ONLY_PRIVATE
    }

    fun mapDohMode(level: DohProtectionLevel): Int = when (level) {
        DohProtectionLevel.DEFAULT -> GeckoRuntimeSettings.TRR_MODE_OFF
        DohProtectionLevel.INCREASED -> GeckoRuntimeSettings.TRR_MODE_FIRST
        DohProtectionLevel.MAX -> GeckoRuntimeSettings.TRR_MODE_ONLY
        DohProtectionLevel.OFF -> GeckoRuntimeSettings.TRR_MODE_DISABLED
    }

    fun applyHttpsOnlyMode(
        mode: HttpsOnlyMode,
        settings: GeckoRuntimeSettings,
    ) {
        settings.setAllowInsecureConnections(mapHttpsOnlyMode(mode))
    }

    fun applyDohSettings(
        level: DohProtectionLevel,
        providerUri: String,
        settings: GeckoRuntimeSettings,
    ) {
        // mTrustedRecursiveResolverMode is a PrefWithoutDefault<Integer>; reading its getter before
        // it has been set throws a NullPointerException when unboxing null.
        settings.setTrustedRecursiveResolverMode(mapDohMode(level))
        val effectiveUri = if (
            level == DohProtectionLevel.OFF ||
            level == DohProtectionLevel.DEFAULT ||
            providerUri.isBlank()
        ) {
            ""
        } else {
            providerUri
        }
        settings.setTrustedRecursiveResolverUri(effectiveUri)
    }

    fun mapCookieBannerMode(mode: CookieBannerMode): Int = when (mode) {
        CookieBannerMode.DISABLED -> ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_DISABLED
        CookieBannerMode.REJECT_ALL -> ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_REJECT
        CookieBannerMode.REJECT_OR_ACCEPT -> ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_REJECT_OR_ACCEPT
    }

    fun applyCookieBannerModes(
        normalMode: CookieBannerMode,
        privateMode: CookieBannerMode,
        contentBlocking: ContentBlocking.Settings,
    ) {
        contentBlocking.setCookieBannerMode(mapCookieBannerMode(normalMode))
        contentBlocking.setCookieBannerModePrivateBrowsing(mapCookieBannerMode(privateMode))
        contentBlocking.setCookieBannerGlobalRulesEnabled(true)
        contentBlocking.setCookieBannerGlobalRulesSubFramesEnabled(true)
    }

    fun applyGlobalPrivacyControl(
        enabled: Boolean,
        settings: GeckoRuntimeSettings,
    ) {
        settings.setGlobalPrivacyControl(enabled)
    }

    fun applyTranslationsOfferPopup(
        enabled: Boolean,
        settings: GeckoRuntimeSettings,
    ) {
        settings.setTranslationsOfferPopup(enabled)
    }
}
