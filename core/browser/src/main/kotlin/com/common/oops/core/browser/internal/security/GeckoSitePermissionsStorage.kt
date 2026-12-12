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
package com.common.oops.core.browser.internal.security

import com.common.oops.core.browser.internal.engine.EngineStorageGateway
import com.common.oops.core.model.browser.PermissionDecision
import com.common.oops.core.model.browser.SitePermissionEntry
import com.common.oops.core.model.browser.SitePermissionScope
import com.common.oops.core.model.browser.SitePermissionState
import com.common.oops.core.model.browser.SitePermissionType
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_TRACKING
import org.mozilla.geckoview.StorageController

/**
 * Coordinates persistent GeckoView `StorageController` site permissions, ETP exceptions,
 * cookie banner domain exceptions, and session-scoped Camera/Microphone/Location permissions.
 */
internal class GeckoSitePermissionsStorage(
    private val storageGateway: EngineStorageGateway,
    private val sessionPermissionStore: SessionPermissionStore,
) {

    suspend fun getSitePermissions(
        origin: String,
        isPrivate: Boolean,
    ): List<SitePermissionEntry> {
        val normalizedOrigin = SessionPermissionStore.extractOrigin(origin)
        if (normalizedOrigin.isEmpty()) return emptyList()

        val geckoPerms = runCatching {
            storageGateway.getPermissions(normalizedOrigin, isPrivate)
        }.getOrDefault(emptyList())

        val byScope = linkedMapOf<SitePermissionScope, SitePermissionEntry>()
        for (perm in geckoPerms) {
            val scope = SiteSecurityMapper.mapPermissionToScope(perm.permission) ?: continue
            byScope[scope] = SitePermissionEntry(
                scope = scope,
                origin = normalizedOrigin,
                decision = SiteSecurityMapper.mapGeckoValueToState(perm.value),
                isPrivate = isPrivate,
            )
        }

        mergeSessionPermission(byScope, normalizedOrigin, isPrivate, SitePermissionScope.CAMERA, SitePermissionType.CAMERA)
        mergeSessionPermission(byScope, normalizedOrigin, isPrivate, SitePermissionScope.MICROPHONE, SitePermissionType.MICROPHONE)
        mergeSessionPermission(byScope, normalizedOrigin, isPrivate, SitePermissionScope.LOCATION, SitePermissionType.LOCATION)

        return byScope.values.toList()
    }

    suspend fun setSitePermission(
        origin: String,
        scope: SitePermissionScope,
        decision: SitePermissionState,
        isPrivate: Boolean,
    ) {
        val normalizedOrigin = SessionPermissionStore.extractOrigin(origin)
        if (normalizedOrigin.isEmpty()) return

        val sessionType = when (scope) {
            SitePermissionScope.CAMERA -> SitePermissionType.CAMERA
            SitePermissionScope.MICROPHONE -> SitePermissionType.MICROPHONE
            SitePermissionScope.LOCATION -> SitePermissionType.LOCATION
            else -> null
        }
        if (sessionType != null) {
            when (decision) {
                SitePermissionState.ALLOW -> sessionPermissionStore.setDecisions(
                    origin = normalizedOrigin,
                    types = setOf(sessionType),
                    decision = PermissionDecision.ALLOW,
                    isPrivate = isPrivate,
                )

                SitePermissionState.DENY -> sessionPermissionStore.setDecisions(
                    origin = normalizedOrigin,
                    types = setOf(sessionType),
                    decision = PermissionDecision.DENY,
                    isPrivate = isPrivate,
                )

                SitePermissionState.DEFAULT -> sessionPermissionStore.removeDecision(
                    origin = normalizedOrigin,
                    type = sessionType,
                    isPrivate = isPrivate,
                )
            }
        }

        val geckoPermConst = SiteSecurityMapper.mapScopeToPermission(scope) ?: return
        val geckoValue = SiteSecurityMapper.mapStateToGeckoValue(decision)
        runCatching {
            storageGateway.setPermissionByType(normalizedOrigin, geckoPermConst, geckoValue, isPrivate)
        }
    }

    suspend fun setTrackingProtectionException(
        origin: String,
        exempt: Boolean,
        isPrivate: Boolean,
        cachedPermissions: List<ContentPermission> = emptyList(),
    ) {
        val normalizedOrigin = SessionPermissionStore.extractOrigin(origin)
        if (normalizedOrigin.isEmpty()) return

        val targetValue = if (exempt) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY
        val cachedPerm = cachedPermissions.firstOrNull { it.permission == PERMISSION_TRACKING }
        runCatching {
            if (cachedPerm != null) {
                storageGateway.setPermission(cachedPerm, targetValue, isPrivate)
            } else {
                storageGateway.setPermissionByType(normalizedOrigin, PERMISSION_TRACKING, targetValue, isPrivate)
            }
        }
    }

    suspend fun setCookieBannerException(
        domain: String,
        exempt: Boolean,
        isPrivate: Boolean,
    ): Boolean {
        val baseDomain = SiteSecurityMapper.extractBaseDomain(domain)
        if (baseDomain.isEmpty()) return false
        return runCatching {
            if (exempt) {
                storageGateway.setCookieBannerModeForDomain(
                    domain = baseDomain,
                    mode = ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_DISABLED,
                    isPrivate = isPrivate,
                )
            } else {
                storageGateway.removeCookieBannerModeForDomain(domain = baseDomain, isPrivate = isPrivate)
            }
            true
        }.getOrDefault(false)
    }

    suspend fun isCookieBannerSiteExempt(domain: String, isPrivate: Boolean): Boolean {
        val baseDomain = SiteSecurityMapper.extractBaseDomain(domain)
        if (baseDomain.isEmpty()) return false
        val mode = runCatching {
            storageGateway.getCookieBannerModeForDomain(baseDomain, isPrivate)
        }.getOrNull()
        return mode == ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_DISABLED
    }

    suspend fun clearSiteData(domain: String): Result<Unit> {
        val cleanDomain = SiteSecurityMapper.extractBaseDomain(domain)
        if (cleanDomain.isBlank()) return Result.success(Unit)
        val flags = StorageController.ClearFlags.COOKIES or
            StorageController.ClearFlags.AUTH_SESSIONS or
            StorageController.ClearFlags.DOM_STORAGES or
            StorageController.ClearFlags.ALL_CACHES or
            StorageController.ClearFlags.SITE_SETTINGS or
            StorageController.ClearFlags.PERMISSIONS
        return storageGateway.clearDataFromHostOrBaseDomain(cleanDomain, flags)
            .onSuccess {
                // Evict cached HTTP/HTTPS session permissions matching this base domain.
                listOf("https://$cleanDomain", "http://$cleanDomain").forEach { originCandidate ->
                    for (isPrivate in listOf(false, true)) {
                        for (type in SitePermissionType.entries) {
                            sessionPermissionStore.removeDecision(originCandidate, type, isPrivate)
                        }
                    }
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
        val decision = sessionPermissionStore.getDecision(origin, type, isPrivate) ?: return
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
}
