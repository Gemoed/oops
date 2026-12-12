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

import dagger.Lazy
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.mozilla.geckoview.ContentBlockingController
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession.PermissionDelegate
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
internal class GeckoStorageGateway @Inject constructor(
    private val runtime: Lazy<GeckoRuntime>,
    private val mainThreadDispatcher: MainThreadDispatcher,
) : EngineStorageGateway {

    override suspend fun getPermissions(origin: String, isPrivate: Boolean): List<ContentPermission> = awaitGeckoResult {
        runtime.get().storageController.getPermissions(origin, isPrivate)
    }.orEmpty()

    override suspend fun getAllPermissions(): List<ContentPermission> = awaitGeckoResult {
        runtime.get().storageController.allPermissions
    }.orEmpty()

    override suspend fun setPermission(
        permission: ContentPermission,
        value: Int,
        isPrivate: Boolean,
    ) {
        suspendCancellableCoroutine { cont ->
            mainThreadDispatcher.run {
                val storage = runtime.get().storageController
                if (isPrivate) {
                    storage.setPrivateBrowsingPermanentPermission(permission, value)
                } else {
                    storage.setPermission(permission, value)
                }
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    override suspend fun setPermissionByType(
        origin: String,
        permissionType: Int,
        value: Int,
        isPrivate: Boolean,
    ) {
        val existing = getPermissions(origin, isPrivate).firstOrNull { it.permission == permissionType }
            ?: getAllPermissions().firstOrNull {
                it.permission == permissionType && it.uri == origin
            }
        if (existing != null) {
            setPermission(existing, value, isPrivate)
            return
        }
        val permName = geckoPermissionKey(permissionType, isPrivate) ?: return
        val created = ContentPermission.fromJson(
            JSONObject().apply {
                put("uri", origin)
                put("principal", origin)
                put("privateMode", isPrivate)
                put("perm", permName)
                put("value", value)
            },
        ) ?: return
        setPermission(created, value, isPrivate)
    }

    private fun geckoPermissionKey(permissionType: Int, isPrivate: Boolean): String? = when (permissionType) {
        PermissionDelegate.PERMISSION_GEOLOCATION -> "geolocation"
        PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "desktop-notification"
        PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> "persistent-storage"
        PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> "autoplay-media-inaudible"
        PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE -> "autoplay-media-audible"
        PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> "media-key-system-access"
        PermissionDelegate.PERMISSION_TRACKING -> if (isPrivate) "trackingprotection-pb" else "trackingprotection"
        PermissionDelegate.PERMISSION_STORAGE_ACCESS -> "storage-access"
        PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS -> "loopback-network"
        PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS -> "local-network"
        else -> null
    }

    override suspend fun clearData(flags: Long): Result<Unit> = suspendCancellableCoroutine { cont ->
        mainThreadDispatcher.run {
            runtime.get().storageController.clearData(flags).accept(
                { if (cont.isActive) cont.resume(Result.success(Unit)) },
                { error ->
                    if (cont.isActive) {
                        cont.resume(Result.failure(error ?: IllegalStateException("Failed to clear engine data")))
                    }
                },
            )
        }
    }

    override suspend fun clearDataFromHostOrBaseDomain(domain: String, flags: Long): Result<Unit> = suspendCancellableCoroutine { cont ->
        mainThreadDispatcher.run {
            val storage = runtime.get().storageController
            storage.clearDataFromBaseDomain(domain, flags).accept(
                { if (cont.isActive) cont.resume(Result.success(Unit)) },
                { error ->
                    storage.clearDataFromHost(domain, flags).accept(
                        { if (cont.isActive) cont.resume(Result.success(Unit)) },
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

    override suspend fun getCookieBannerModeForDomain(domain: String, isPrivate: Boolean): Int? = awaitGeckoResult {
        runtime.get().storageController.getCookieBannerModeForDomain(domain, isPrivate)
    }

    override suspend fun setCookieBannerModeForDomain(domain: String, mode: Int, isPrivate: Boolean) {
        awaitGeckoResult {
            runtime.get().storageController.setCookieBannerModeForDomain(domain, mode, isPrivate)
        }
    }

    override suspend fun removeCookieBannerModeForDomain(domain: String, isPrivate: Boolean) {
        awaitGeckoResult {
            runtime.get().storageController.removeCookieBannerModeForDomain(domain, isPrivate)
        }
    }

    override suspend fun getContentBlockingLog(session: EngineSessionAdapter): List<ContentBlockingController.LogEntry> {
        val raw = session.rawSessionOrNull() ?: return emptyList()
        return awaitGeckoResult {
            runtime.get().contentBlockingController.getLog(raw)
        }.orEmpty()
    }

    private suspend fun <T> awaitGeckoResult(
        block: () -> GeckoResult<T>,
    ): T? = suspendCancellableCoroutine { cont ->
        mainThreadDispatcher.run {
            runCatching(block).getOrNull()?.accept(
                { value -> if (cont.isActive) cont.resume(value) },
                { if (cont.isActive) cont.resume(null) },
            ) ?: run {
                if (cont.isActive) cont.resume(null)
            }
        }
    }
}
