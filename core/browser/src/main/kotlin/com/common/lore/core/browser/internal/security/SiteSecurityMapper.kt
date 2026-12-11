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
package com.common.lore.core.browser.internal.security

import com.common.lore.core.model.browser.ConnectionSecurityState
import com.common.lore.core.model.browser.CookieBannerPageStatus
import com.common.lore.core.model.browser.SitePermissionScope
import com.common.lore.core.model.browser.SitePermissionState
import com.common.lore.core.model.browser.SiteSecurityInfo
import org.mozilla.geckoview.ContentBlockingController
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE
import java.net.URI
import java.security.cert.X509Certificate
import java.util.Locale

internal data class TrackerBlockingSummary(
    val blockedCount: Int = 0,
    val loadedCount: Int = 0,
    val replacedCount: Int = 0,
)

/**
 * Pure mappers for TLS security metadata, certificate DN organization extraction, domain parsing,
 * GeckoView permission scopes, and `ContentBlockingController` tracker log summaries.
 */
internal object SiteSecurityMapper {

    private val DN_SPLIT_REGEX = Regex(",(?=(CN|L|ST|O|OU|C|STREET|DC|UID|([0-9\\.]+))=)")
    private val DN_TAGS = arrayOf("O=", "OU=", "CN=")
    private val MULTI_PART_SECOND_LEVEL_TLDS = setOf("co", "com", "org", "net", "gov", "edu", "ac")
    private val IPV4_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    private val REPLACED_EVENT_CATEGORIES = setOf(
        ContentBlockingController.Event.REPLACED_TRACKING_CONTENT,
        ContentBlockingController.Event.REPLACED_FINGERPRINTING_CONTENT,
    )

    private val LOADED_EVENT_CATEGORIES = setOf(
        ContentBlockingController.Event.LOADED_LEVEL_1_TRACKING_CONTENT,
        ContentBlockingController.Event.LOADED_LEVEL_2_TRACKING_CONTENT,
        ContentBlockingController.Event.LOADED_FINGERPRINTING_CONTENT,
        ContentBlockingController.Event.LOADED_CRYPTOMINING_CONTENT,
        ContentBlockingController.Event.LOADED_SOCIALTRACKING_CONTENT,
        ContentBlockingController.Event.LOADED_EMAILTRACKING_LEVEL_1_CONTENT,
        ContentBlockingController.Event.LOADED_EMAILTRACKING_LEVEL_2_CONTENT,
        ContentBlockingController.Event.COOKIES_LOADED,
        ContentBlockingController.Event.COOKIES_LOADED_TRACKER,
        ContentBlockingController.Event.COOKIES_LOADED_SOCIALTRACKER,
    )

    fun distinguishedNameOrganization(distinguishedName: String?): String? {
        val components = distinguishedName?.split(DN_SPLIT_REGEX) ?: return null
        for (tag in DN_TAGS) {
            components.find { it.startsWith(tag) }?.let {
                return it.substringAfter(tag).trim().takeIf { value -> value.isNotEmpty() }
            }
        }
        return null
    }

    fun issuerOrganization(certificate: X509Certificate?): String? = distinguishedNameOrganization(certificate?.issuerX500Principal?.name ?: certificate?.issuerDN?.name)

    fun subjectOrganization(certificate: X509Certificate?): String? = distinguishedNameOrganization(certificate?.subjectX500Principal?.name ?: certificate?.subjectDN?.name)

    /**
     * Computes `ActiveTabNavigationState.isSecure` matching Firefox for Android:
     * TLS must be active without certificate exceptions or active/passive mixed content loaded.
     */
    fun isSecureForNavigationState(
        url: String,
        securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
    ): Boolean {
        if (isInternalUrl(url)) return false
        return securityInfo.isSecure &&
            !securityInfo.isException &&
            securityInfo.mixedModeActive != GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED &&
            securityInfo.mixedModePassive != GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED
    }

    fun mapSecurityInformation(
        url: String,
        isPrivate: Boolean,
        securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
        existing: SiteSecurityInfo?,
    ): SiteSecurityInfo {
        if (isInternalUrl(url) && securityInfo.origin.isNullOrBlank()) {
            return SiteSecurityInfo(
                securityState = ConnectionSecurityState.INTERNAL,
                isPrivate = isPrivate,
            )
        }
        val origin = securityInfo.origin?.takeIf { it.isNotBlank() }
            ?: SessionPermissionStore.extractOrigin(url)
        val host = securityInfo.host?.takeIf { it.isNotBlank() } ?: extractHost(url)
        val baseDomain = extractBaseDomain(host)

        val state = when {
            isInternalUrl(url) -> ConnectionSecurityState.INTERNAL

            securityInfo.isException ||
                securityInfo.mixedModeActive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED ||
                securityInfo.mixedModePassive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED
            -> ConnectionSecurityState.WARNING_MIXED_OR_EXCEPTION

            securityInfo.isSecure &&
                securityInfo.securityMode == GeckoSession.ProgressDelegate.SecurityInformation.SECURITY_MODE_VERIFIED
            -> ConnectionSecurityState.SECURE_VERIFIED

            securityInfo.isSecure &&
                securityInfo.securityMode == GeckoSession.ProgressDelegate.SecurityInformation.SECURITY_MODE_IDENTIFIED
            -> ConnectionSecurityState.SECURE_IDENTIFIED

            securityInfo.isSecure -> ConnectionSecurityState.SECURE_IDENTIFIED

            else -> ConnectionSecurityState.INSECURE
        }

        val isInternal = state == ConnectionSecurityState.INTERNAL
        return SiteSecurityInfo(
            origin = if (isInternal) "" else origin,
            host = if (isInternal) "" else host,
            baseDomain = if (isInternal) "" else baseDomain,
            securityState = state,
            certificateIssuer = if (isInternal) null else issuerOrganization(securityInfo.certificate),
            certificateSubject = if (isInternal) null else subjectOrganization(securityInfo.certificate),
            isTrackingProtectionException = existing?.isTrackingProtectionException ?: false,
            blockedTrackerCount = existing?.blockedTrackerCount ?: 0,
            loadedTrackerCount = existing?.loadedTrackerCount ?: 0,
            replacedTrackerCount = existing?.replacedTrackerCount ?: 0,
            cookieBannerStatus = existing?.cookieBannerStatus ?: CookieBannerPageStatus.NONE,
            isCookieBannerException = existing?.isCookieBannerException ?: false,
            isHttpsOnlyException = existing?.isHttpsOnlyException ?: false,
            isPrivate = isPrivate,
        )
    }

    fun summarizeContentBlockingLogs(
        entries: List<ContentBlockingController.LogEntry>,
    ): TrackerBlockingSummary {
        var blocked = 0
        var loaded = 0
        var replaced = 0
        for (entry in entries) {
            for (data in entry.blockingData) {
                val count = data.count.coerceAtLeast(1)
                when {
                    data.blocked -> blocked += count
                    data.category in REPLACED_EVENT_CATEGORIES -> replaced += count
                    data.category in LOADED_EVENT_CATEGORIES -> loaded += count
                }
            }
        }
        return TrackerBlockingSummary(
            blockedCount = blocked,
            loadedCount = loaded,
            replacedCount = replaced,
        )
    }

    fun isInternalUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        return lower.isEmpty() ||
            lower.startsWith("about:") ||
            lower.startsWith("lore:") ||
            lower.startsWith("moz-extension:")
    }

    fun extractHost(url: String): String {
        if (url.isBlank()) return ""
        return runCatching {
            URI(url.trim()).host.orEmpty().lowercase(Locale.ROOT)
        }.getOrDefault("")
    }

    fun extractBaseDomain(host: String): String {
        val clean = host.trim().trimEnd('.').lowercase(Locale.ROOT)
        if (clean.isEmpty()) return ""
        // Guard IPv4 / bracketed IPv6 literals from PSL splitting.
        if (':' in clean || IPV4_REGEX.matches(clean)) return clean
        val withoutWww = clean.removePrefix("www.")
        val parts = withoutWww.split('.').filter { it.isNotEmpty() }
        if (parts.size <= 2) return withoutWww
        val last = parts.last()
        val secondLast = parts[parts.size - 2]
        val isMultiPartTld = last.length == 2 && secondLast in MULTI_PART_SECOND_LEVEL_TLDS && parts.size >= 3
        return if (isMultiPartTld) {
            parts.takeLast(3).joinToString(".")
        } else {
            parts.takeLast(2).joinToString(".")
        }
    }

    fun mapPermissionToScope(permission: Int): SitePermissionScope? = when (permission) {
        PERMISSION_GEOLOCATION -> SitePermissionScope.LOCATION
        PERMISSION_DESKTOP_NOTIFICATION -> SitePermissionScope.NOTIFICATIONS
        PERMISSION_PERSISTENT_STORAGE -> SitePermissionScope.PERSISTENT_STORAGE
        PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> SitePermissionScope.DRM
        PERMISSION_AUTOPLAY_AUDIBLE -> SitePermissionScope.AUTOPLAY_AUDIBLE
        PERMISSION_AUTOPLAY_INAUDIBLE -> SitePermissionScope.AUTOPLAY_INAUDIBLE
        PERMISSION_LOCAL_DEVICE_ACCESS -> SitePermissionScope.LOCAL_DEVICE_ACCESS
        PERMISSION_LOCAL_NETWORK_ACCESS -> SitePermissionScope.LOCAL_NETWORK_ACCESS
        else -> null
    }

    fun mapScopeToPermission(scope: SitePermissionScope): Int? = when (scope) {
        SitePermissionScope.LOCATION -> PERMISSION_GEOLOCATION

        SitePermissionScope.NOTIFICATIONS -> PERMISSION_DESKTOP_NOTIFICATION

        SitePermissionScope.PERSISTENT_STORAGE -> PERMISSION_PERSISTENT_STORAGE

        SitePermissionScope.DRM -> PERMISSION_MEDIA_KEY_SYSTEM_ACCESS

        SitePermissionScope.AUTOPLAY_AUDIBLE -> PERMISSION_AUTOPLAY_AUDIBLE

        SitePermissionScope.AUTOPLAY_INAUDIBLE -> PERMISSION_AUTOPLAY_INAUDIBLE

        SitePermissionScope.LOCAL_DEVICE_ACCESS -> PERMISSION_LOCAL_DEVICE_ACCESS

        SitePermissionScope.LOCAL_NETWORK_ACCESS -> PERMISSION_LOCAL_NETWORK_ACCESS

        SitePermissionScope.CAMERA,
        SitePermissionScope.MICROPHONE,
        -> null
    }

    fun mapGeckoValueToState(value: Int): SitePermissionState = when (value) {
        ContentPermission.VALUE_ALLOW -> SitePermissionState.ALLOW
        ContentPermission.VALUE_DENY -> SitePermissionState.DENY
        else -> SitePermissionState.DEFAULT
    }

    fun mapStateToGeckoValue(state: SitePermissionState): Int = when (state) {
        SitePermissionState.ALLOW -> ContentPermission.VALUE_ALLOW
        SitePermissionState.DENY -> ContentPermission.VALUE_DENY
        SitePermissionState.DEFAULT -> ContentPermission.VALUE_PROMPT
    }
}
