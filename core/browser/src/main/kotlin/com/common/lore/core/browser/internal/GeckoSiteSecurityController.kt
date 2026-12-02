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
package com.common.lore.core.browser.internal

import android.net.Uri
import com.common.lore.core.model.browser.ConnectionSecurityState
import com.common.lore.core.model.browser.CookieBannerPageStatus
import com.common.lore.core.model.browser.PermissionDecision
import com.common.lore.core.model.browser.SitePermissionEntry
import com.common.lore.core.model.browser.SitePermissionScope
import com.common.lore.core.model.browser.SitePermissionState
import com.common.lore.core.model.browser.SitePermissionType
import com.common.lore.core.model.browser.SiteSecurityInfo
import dagger.Lazy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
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
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_TRACKING
import org.mozilla.geckoview.StorageController
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Coordinates per-tab [SiteSecurityInfo], GeckoView [StorageController] permissions,
 * Enhanced Tracking Protection exceptions (`PERMISSION_TRACKING`), cookie banner domain
 * exceptions, and single-domain data clearing matching Firefox for Android (`fenix`).
 */
internal class GeckoSiteSecurityController(
    private val runtime: Lazy<GeckoRuntime>,
    private val sessionPermissionStore: SessionPermissionStore,
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val getSelectedTabId: () -> String?,
) {
    private val securityByTabId = ConcurrentHashMap<String, SiteSecurityInfo>()
    private val locationPermsByTabId = ConcurrentHashMap<String, List<ContentPermission>>()

    private val _activeSiteSecurityState = MutableStateFlow<SiteSecurityInfo?>(null)
    val activeSiteSecurityState: StateFlow<SiteSecurityInfo?> = _activeSiteSecurityState.asStateFlow()

    fun onActiveTabChanged(tabId: String?) {
        _activeSiteSecurityState.value = tabId?.let { securityByTabId[it] }
    }

    fun onTabClosed(tabId: String) {
        securityByTabId.remove(tabId)
        locationPermsByTabId.remove(tabId)
        if (getSelectedTabId() == null) {
            _activeSiteSecurityState.value = null
        }
    }

    fun onLocationChange(
        tabId: String,
        url: String,
        perms: List<ContentPermission>,
        isPrivate: Boolean,
    ) {
        locationPermsByTabId[tabId] = perms
        val origin = SessionPermissionStore.extractOrigin(url)
        val host = extractHost(url)
        val baseDomain = extractBaseDomain(host)
        val isTrackingExempt = perms.any {
            it.permission == PERMISSION_TRACKING && it.value == ContentPermission.VALUE_ALLOW
        }
        val isInternal = isInternalUrl(url)
        val current = securityByTabId[tabId]
        val updated = SiteSecurityInfo(
            origin = if (isInternal) "" else origin,
            host = if (isInternal) "" else host,
            baseDomain = if (isInternal) "" else baseDomain,
            securityState = if (isInternal) {
                ConnectionSecurityState.INTERNAL
            } else {
                current?.securityState ?: ConnectionSecurityState.INSECURE
            },
            certificateIssuer = if (isInternal) null else current?.certificateIssuer,
            certificateSubject = if (isInternal) null else current?.certificateSubject,
            isTrackingProtectionException = isTrackingExempt,
            blockedTrackerCount = 0,
            cookieBannerStatus = CookieBannerPageStatus.NONE,
            isPrivate = isPrivate,
        )
        putAndPublish(tabId, updated)

        if (!isInternal && baseDomain.isNotBlank()) {
            runOnMainThread {
                runCatching {
                    runtime.get().storageController
                        .getCookieBannerModeForDomain(baseDomain, isPrivate)
                        .accept { mode ->
                            if (mode == ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_DISABLED) {
                                updateTabSecurity(tabId) { info ->
                                    if (info.baseDomain == baseDomain) {
                                        info.copy(cookieBannerStatus = CookieBannerPageStatus.SITE_EXEMPTED)
                                    } else {
                                        info
                                    }
                                }
                            }
                        }
                }
            }
        }
    }

    fun onSecurityChange(
        tabId: String,
        url: String,
        isPrivate: Boolean,
        securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
    ) {
        val mapped = mapSecurityInformation(
            url = url,
            isPrivate = isPrivate,
            securityInfo = securityInfo,
            existing = securityByTabId[tabId],
        )
        putAndPublish(tabId, mapped)
    }

    fun onContentBlocked(
        tabId: String,
        event: ContentBlocking.BlockEvent,
    ) {
        if (!event.isBlocking) return
        updateTabSecurity(tabId) { info ->
            info.copy(blockedTrackerCount = info.blockedTrackerCount + 1)
        }
    }

    fun onCookieBannerDetected(tabId: String) {
        updateTabSecurity(tabId) { info ->
            if (info.cookieBannerStatus == CookieBannerPageStatus.SITE_EXEMPTED ||
                info.cookieBannerStatus == CookieBannerPageStatus.HANDLED
            ) {
                info
            } else {
                info.copy(cookieBannerStatus = CookieBannerPageStatus.DETECTED)
            }
        }
    }

    fun onCookieBannerHandled(tabId: String) {
        updateTabSecurity(tabId) { info ->
            if (info.cookieBannerStatus == CookieBannerPageStatus.SITE_EXEMPTED) {
                info
            } else {
                info.copy(cookieBannerStatus = CookieBannerPageStatus.HANDLED)
            }
        }
    }

    suspend fun getSitePermissions(
        origin: String,
        isPrivate: Boolean,
    ): List<SitePermissionEntry> {
        if (origin.isBlank()) return emptyList()
        val geckoPerms = awaitGeckoResultOnMain {
            runtime.get().storageController.getPermissions(origin, isPrivate)
        }.orEmpty()

        val byScope = linkedMapOf<SitePermissionScope, SitePermissionEntry>()
        for (perm in geckoPerms) {
            val scope = mapPermissionToScope(perm.permission) ?: continue
            byScope[scope] = SitePermissionEntry(
                scope = scope,
                origin = origin,
                decision = mapGeckoValueToState(perm.value),
                isPrivate = isPrivate,
            )
        }

        // Include session-scoped Camera / Microphone / Location decisions from SessionPermissionStore.
        mergeSessionPermission(byScope, origin, isPrivate, SitePermissionScope.CAMERA, SitePermissionType.CAMERA)
        mergeSessionPermission(byScope, origin, isPrivate, SitePermissionScope.MICROPHONE, SitePermissionType.MICROPHONE)
        mergeSessionPermission(byScope, origin, isPrivate, SitePermissionScope.LOCATION, SitePermissionType.LOCATION)

        return byScope.values.toList()
    }

    suspend fun setSitePermission(
        origin: String,
        scope: SitePermissionScope,
        decision: SitePermissionState,
        isPrivate: Boolean,
    ) {
        if (origin.isBlank()) return
        val sessionType = when (scope) {
            SitePermissionScope.CAMERA -> SitePermissionType.CAMERA
            SitePermissionScope.MICROPHONE -> SitePermissionType.MICROPHONE
            SitePermissionScope.LOCATION -> SitePermissionType.LOCATION
            else -> null
        }
        if (sessionType != null) {
            when (decision) {
                SitePermissionState.ALLOW -> sessionPermissionStore.setDecisions(origin, setOf(sessionType), PermissionDecision.ALLOW)
                SitePermissionState.DENY -> sessionPermissionStore.setDecisions(origin, setOf(sessionType), PermissionDecision.DENY)
                SitePermissionState.DEFAULT -> sessionPermissionStore.removeDecision(origin, sessionType)
            }
        }

        val geckoPermConst = mapScopeToPermission(scope) ?: return
        val geckoPerms = awaitGeckoResultOnMain {
            runtime.get().storageController.getPermissions(origin, isPrivate)
        }.orEmpty()
        val target = geckoPerms.firstOrNull { it.permission == geckoPermConst } ?: return
        val geckoValue = mapStateToGeckoValue(decision)
        suspendCancellableCoroutine { cont ->
            runOnMainThread {
                val storage = runtime.get().storageController
                if (isPrivate) {
                    storage.setPrivateBrowsingPermanentPermission(target, geckoValue)
                } else {
                    storage.setPermission(target, geckoValue)
                }
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    suspend fun setTrackingProtectionException(
        tabId: String?,
        origin: String,
        exempt: Boolean,
        isPrivate: Boolean,
    ) {
        if (origin.isBlank()) return
        val normalizedOrigin = SessionPermissionStore.extractOrigin(origin)
        val cachedPerm = tabId?.let { locationPermsByTabId[it] }
            ?.firstOrNull { it.permission == PERMISSION_TRACKING }
        val storagePerm = cachedPerm
            ?: awaitGeckoResultOnMain {
                runtime.get().storageController.getPermissions(normalizedOrigin, isPrivate)
            }.orEmpty().firstOrNull { it.permission == PERMISSION_TRACKING }
            ?: awaitGeckoResultOnMain {
                runtime.get().storageController.allPermissions
            }.orEmpty().firstOrNull {
                it.permission == PERMISSION_TRACKING &&
                    SessionPermissionStore.extractOrigin(it.uri) == normalizedOrigin
            }

        val targetValue = if (exempt) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY
        if (storagePerm != null) {
            suspendCancellableCoroutine { cont ->
                runOnMainThread {
                    val storage = runtime.get().storageController
                    if (isPrivate) {
                        storage.setPrivateBrowsingPermanentPermission(storagePerm, targetValue)
                    } else {
                        storage.setPermission(storagePerm, targetValue)
                    }
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
        if (tabId != null) {
            updateTabSecurity(tabId) { it.copy(isTrackingProtectionException = exempt) }
        }
    }

    suspend fun setCookieBannerException(
        tabId: String?,
        domain: String,
        exempt: Boolean,
        isPrivate: Boolean,
    ) {
        if (domain.isBlank()) return
        awaitGeckoResultOnMain {
            val storage = runtime.get().storageController
            if (exempt) {
                storage.setCookieBannerModeForDomain(
                    domain,
                    ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_DISABLED,
                    isPrivate,
                )
            } else {
                storage.removeCookieBannerModeForDomain(domain, isPrivate)
            }
        }
        if (tabId != null) {
            updateTabSecurity(tabId) { info ->
                info.copy(
                    cookieBannerStatus = if (exempt) {
                        CookieBannerPageStatus.SITE_EXEMPTED
                    } else {
                        CookieBannerPageStatus.NONE
                    },
                )
            }
        }
    }

    suspend fun clearSiteData(domain: String): Result<Unit> {
        val cleanDomain = domain.trim()
        if (cleanDomain.isBlank()) return Result.success(Unit)
        val flags = StorageController.ClearFlags.COOKIES or
            StorageController.ClearFlags.AUTH_SESSIONS or
            StorageController.ClearFlags.DOM_STORAGES or
            StorageController.ClearFlags.ALL_CACHES or
            StorageController.ClearFlags.SITE_SETTINGS
        return suspendCancellableCoroutine { cont ->
            runOnMainThread {
                runtime.get().storageController.clearDataFromBaseDomain(cleanDomain, flags).accept(
                    {
                        if (cont.isActive) cont.resume(Result.success(Unit))
                    },
                    { error ->
                        runtime.get().storageController.clearDataFromHost(cleanDomain, flags).accept(
                            {
                                if (cont.isActive) cont.resume(Result.success(Unit))
                            },
                            { hostError ->
                                if (cont.isActive) {
                                    cont.resume(
                                        Result.failure(
                                            hostError ?: error ?: IllegalStateException("Failed to clear site data"),
                                        ),
                                    )
                                }
                            },
                        )
                    },
                )
            }
        }
    }

    private fun mergeSessionPermission(
        byScope: MutableMap<SitePermissionScope, SitePermissionEntry>,
        origin: String,
        isPrivate: Boolean,
        scope: SitePermissionScope,
        type: SitePermissionType,
    ) {
        if (byScope.containsKey(scope)) return
        val decision = sessionPermissionStore.getDecision(origin, type) ?: return
        byScope[scope] = SitePermissionEntry(
            scope = scope,
            origin = origin,
            decision = when (decision) {
                PermissionDecision.ALLOW -> SitePermissionState.ALLOW
                PermissionDecision.DENY -> SitePermissionState.DENY
            },
            isPrivate = isPrivate,
        )
    }

    private suspend fun <T> awaitGeckoResultOnMain(
        block: () -> GeckoResult<T>,
    ): T? = suspendCancellableCoroutine { cont ->
        runOnMainThread {
            runCatching(block).getOrNull()?.accept(
                { value -> if (cont.isActive) cont.resume(value) },
                { if (cont.isActive) cont.resume(null) },
            ) ?: run {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private fun putAndPublish(tabId: String, info: SiteSecurityInfo) {
        securityByTabId[tabId] = info
        if (getSelectedTabId() == tabId) {
            _activeSiteSecurityState.value = info
        }
    }

    private fun updateTabSecurity(
        tabId: String,
        transform: (SiteSecurityInfo) -> SiteSecurityInfo,
    ) {
        val current = securityByTabId[tabId] ?: return
        putAndPublish(tabId, transform(current))
    }

    companion object {
        private val DN_SPLIT_REGEX = Regex(",(?=(CN|L|ST|O|OU|C|STREET|DC|UID|([0-9\\.]+))=)")
        private val DN_TAGS = arrayOf("O=", "OU=", "CN=")

        /**
         * Parses distinguished name organization matching Fenix's `CertificateUtils`.
         */
        internal fun distinguishedNameOrganization(distinguishedName: String?): String? {
            val components = distinguishedName?.split(DN_SPLIT_REGEX) ?: return null
            for (tag in DN_TAGS) {
                components.find { it.startsWith(tag) }?.let {
                    return it.substringAfter(tag).trim().takeIf { value -> value.isNotEmpty() }
                }
            }
            return null
        }

        internal fun issuerOrganization(certificate: X509Certificate?): String? = distinguishedNameOrganization(certificate?.issuerX500Principal?.name ?: certificate?.issuerDN?.name)

        internal fun subjectOrganization(certificate: X509Certificate?): String? = distinguishedNameOrganization(certificate?.subjectX500Principal?.name ?: certificate?.subjectDN?.name)

        internal fun mapSecurityInformation(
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

            return SiteSecurityInfo(
                origin = if (state == ConnectionSecurityState.INTERNAL) "" else origin,
                host = if (state == ConnectionSecurityState.INTERNAL) "" else host,
                baseDomain = if (state == ConnectionSecurityState.INTERNAL) "" else baseDomain,
                securityState = state,
                certificateIssuer = if (state == ConnectionSecurityState.INTERNAL) null else issuerOrganization(securityInfo.certificate),
                certificateSubject = if (state == ConnectionSecurityState.INTERNAL) null else subjectOrganization(securityInfo.certificate),
                isTrackingProtectionException = existing?.isTrackingProtectionException ?: false,
                blockedTrackerCount = existing?.blockedTrackerCount ?: 0,
                cookieBannerStatus = existing?.cookieBannerStatus ?: CookieBannerPageStatus.NONE,
                isPrivate = isPrivate,
            )
        }

        internal fun isInternalUrl(url: String): Boolean {
            val lower = url.trim().lowercase(Locale.ROOT)
            return lower.isEmpty() ||
                lower.startsWith("about:") ||
                lower.startsWith("lore:") ||
                lower.startsWith("moz-extension:")
        }

        internal fun extractHost(url: String): String = runCatching {
            Uri.parse(url).host.orEmpty()
        }.getOrDefault("")

        internal fun extractBaseDomain(host: String): String {
            val clean = host.trim().lowercase(Locale.ROOT).removePrefix("www.")
            val parts = clean.split('.').filter { it.isNotEmpty() }
            if (parts.size <= 2) return clean
            val last = parts.last()
            val secondLast = parts[parts.size - 2]
            val isMultiPartTld = last.length == 2 && secondLast in MULTI_PART_SECOND_LEVEL_TLDS && parts.size >= 3
            return if (isMultiPartTld) {
                parts.takeLast(3).joinToString(".")
            } else {
                parts.takeLast(2).joinToString(".")
            }
        }

        internal fun mapPermissionToScope(permission: Int): SitePermissionScope? = when (permission) {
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

        internal fun mapScopeToPermission(scope: SitePermissionScope): Int? = when (scope) {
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

        internal fun mapGeckoValueToState(value: Int): SitePermissionState = when (value) {
            ContentPermission.VALUE_ALLOW -> SitePermissionState.ALLOW
            ContentPermission.VALUE_DENY -> SitePermissionState.DENY
            else -> SitePermissionState.DEFAULT
        }

        internal fun mapStateToGeckoValue(state: SitePermissionState): Int = when (state) {
            SitePermissionState.ALLOW -> ContentPermission.VALUE_ALLOW
            SitePermissionState.DENY -> ContentPermission.VALUE_DENY
            SitePermissionState.DEFAULT -> ContentPermission.VALUE_PROMPT
        }

        private val MULTI_PART_SECOND_LEVEL_TLDS = setOf("co", "com", "org", "net", "gov", "edu", "ac")
    }
}
