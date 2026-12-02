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
package com.common.lore.core.model.data

/**
 * Enhanced tracking protection policy level enforced by the browser engine.
 */
enum class TrackingProtectionLevel {
    STANDARD,
    STRICT,
    OFF,
}

/**
 * Supported search engine providers.
 */
enum class SearchEngineId {
    GOOGLE,
    DUCKDUCKGO,
    KAGI,
    BRAVE,
    PERPLEXITY,
    CUSTOM,
}

/**
 * Configurable inactivity duration after which normal tabs move to the archived section.
 */
enum class AutoArchiveDuration(val durationMs: Long?) {
    HOURS_12(12L * 3_600_000L),
    HOURS_24(24L * 3_600_000L),
    DAYS_7(7L * 86_400_000L),
    DAYS_30(30L * 86_400_000L),
    NEVER(null),
}

/**
 * Browsing data categories selectable in Clear Browsing Data.
 */
enum class BrowsingDataCategory {
    OPEN_TABS,
    HISTORY,
    COOKIES_AND_SITE_DATA,
    CACHE,
    SITE_PERMISSIONS,
}

/**
 * Selectable launcher app icon variants.
 */
enum class AppIconVariant {
    DEFAULT,
    LIGHT,
    DARK,
    MONOCHROME,
}

/**
 * HTTPS-Only mode enforced by the browser engine.
 */
enum class HttpsOnlyMode {
    OFF,
    ALL_TABS,
    PRIVATE_TABS,
}

/**
 * DNS over HTTPS protection level.
 */
enum class DohProtectionLevel {
    DEFAULT,
    INCREASED,
    MAX,
    OFF,
}

/**
 * Preset and custom DNS over HTTPS provider identifiers.
 */
enum class DohProviderId(val defaultUri: String) {
    CLOUDFLARE("https://mozilla.cloudflare-dns.com/dns-query"),
    NEXTDNS("https://firefox.dns.nextdns.io/"),
    CUSTOM(""),
}

/**
 * Policy for opening external-app-supported links from the browser.
 */
enum class OpenLinksInAppsMode {
    ASK_BEFORE_OPENING,
    ALWAYS,
    NEVER,
}

/**
 * Global permission policy for non-autoplay site permissions.
 */
enum class GlobalPermissionPolicy {
    ASK_TO_ALLOW,
    BLOCKED,
    ALLOWED,
}

/**
 * Global media autoplay policy.
 */
enum class AutoplayPolicy {
    ALLOW_AUDIO_AND_VIDEO,
    ALLOW_AUDIO_ONLY,
    BLOCK_ON_CELLULAR,
    BLOCK_AUDIO_AND_VIDEO,
}

/**
 * Site permission categories configurable with a global Ask/Blocked policy.
 */
enum class ConfigurableSitePermission {
    CAMERA,
    LOCATION,
    MICROPHONE,
    NOTIFICATIONS,
    PERSISTENT_STORAGE,
    CROSS_SITE_COOKIES,
    DRM_CONTENT,
    LOCAL_NETWORK_DEVICES,
}

/**
 * Aggregated global site permission policies without per-site exceptions.
 */
data class SitePermissionSettings(
    val autoplay: AutoplayPolicy = AutoplayPolicy.BLOCK_ON_CELLULAR,
    val camera: GlobalPermissionPolicy = GlobalPermissionPolicy.ASK_TO_ALLOW,
    val crossSiteCookies: GlobalPermissionPolicy = GlobalPermissionPolicy.ASK_TO_ALLOW,
    val localNetworkDevices: GlobalPermissionPolicy = GlobalPermissionPolicy.ASK_TO_ALLOW,
    val location: GlobalPermissionPolicy = GlobalPermissionPolicy.ASK_TO_ALLOW,
    val microphone: GlobalPermissionPolicy = GlobalPermissionPolicy.ASK_TO_ALLOW,
    val notifications: GlobalPermissionPolicy = GlobalPermissionPolicy.ASK_TO_ALLOW,
    val persistentStorage: GlobalPermissionPolicy = GlobalPermissionPolicy.ASK_TO_ALLOW,
    val drmContent: GlobalPermissionPolicy = GlobalPermissionPolicy.ASK_TO_ALLOW,
)

/**
 * Cookie banner automatic handling mode matching Firefox for Android's GeckoView engine modes.
 */
enum class CookieBannerMode {
    DISABLED,
    REJECT_ALL,
    REJECT_OR_ACCEPT,
}
