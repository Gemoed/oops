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
package com.common.lore.core.model.browser

/**
 * Connection security classification for the active tab, derived from GeckoView's
 * [org.mozilla.geckoview.GeckoSession.ProgressDelegate.SecurityInformation].
 */
enum class ConnectionSecurityState {
    SECURE_VERIFIED,
    SECURE_IDENTIFIED,
    INSECURE,
    WARNING_MIXED_OR_EXCEPTION,
    INTERNAL,
}

/**
 * Per-page cookie banner reduction status surfaced in the Site Security & Connection sheet.
 */
enum class CookieBannerPageStatus {
    NONE,
    DETECTED,
    HANDLED,
    SITE_EXEMPTED,
}

/**
 * Immutable snapshot of connection security, certificate, tracker blocking, and cookie banner
 * status for the currently active tab.
 */
data class SiteSecurityInfo(
    val origin: String = "",
    val host: String = "",
    val baseDomain: String = "",
    val securityState: ConnectionSecurityState = ConnectionSecurityState.INTERNAL,
    val certificateIssuer: String? = null,
    val certificateSubject: String? = null,
    val isTrackingProtectionException: Boolean = false,
    val blockedTrackerCount: Int = 0,
    val loadedTrackerCount: Int = 0,
    val replacedTrackerCount: Int = 0,
    val cookieBannerStatus: CookieBannerPageStatus = CookieBannerPageStatus.NONE,
    val isCookieBannerException: Boolean = false,
    val isHttpsOnlyException: Boolean = false,
    val isPrivate: Boolean = false,
)

/**
 * Supported per-site permission categories inspectable and editable in Site Security.
 */
enum class SitePermissionScope {
    LOCATION,
    CAMERA,
    MICROPHONE,
    NOTIFICATIONS,
    PERSISTENT_STORAGE,
    DRM,
    AUTOPLAY_AUDIBLE,
    AUTOPLAY_INAUDIBLE,
    LOCAL_DEVICE_ACCESS,
    LOCAL_NETWORK_ACCESS,
}

/**
 * Effective per-site decision for a [SitePermissionScope].
 */
enum class SitePermissionState {
    DEFAULT,
    ALLOW,
    DENY,
}

/**
 * Per-origin site permission entry backed by GeckoView's `StorageController`.
 */
data class SitePermissionEntry(
    val scope: SitePermissionScope,
    val origin: String,
    val decision: SitePermissionState,
    val isPrivate: Boolean,
)
