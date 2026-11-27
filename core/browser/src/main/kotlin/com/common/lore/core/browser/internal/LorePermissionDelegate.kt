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

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.PermissionDecision
import com.common.lore.core.model.browser.SitePermissionType
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.MediaCallback
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.MediaSource
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

internal class LorePermissionDelegate(
    private val appContext: Context,
    private val permissionStore: SessionPermissionStore,
    private val interactionQueue: InteractionQueue,
) : GeckoSession.PermissionDelegate {

    override fun onAndroidPermissionsRequest(
        session: GeckoSession,
        permissions: Array<out String>?,
        callback: GeckoSession.PermissionDelegate.Callback,
    ) {
        val requested = permissions?.toList().orEmpty()
        if (requested.isEmpty()) {
            callback.grant()
            return
        }

        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            PendingInteraction.OsPermission(
                request = BrowserInteractionRequest.OsPermission(
                    requestId = requestId,
                    androidPermissions = requested,
                ),
                onResolve = { grants ->
                    if (completed.compareAndSet(false, true)) {
                        if (areRequestedPermissionsGranted(requested, grants)) {
                            callback.grant()
                        } else {
                            callback.reject()
                        }
                    }
                },
                onCancel = {
                    if (completed.compareAndSet(false, true)) {
                        callback.reject()
                    }
                },
            ),
        )
    }

    override fun onContentPermissionRequest(
        session: GeckoSession,
        perm: ContentPermission,
    ): GeckoResult<Int> {
        if (perm.permission != PERMISSION_GEOLOCATION) {
            return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
        }

        val origin = SessionPermissionStore.extractOrigin(perm.uri)
        val types = setOf(SitePermissionType.LOCATION)
        when (permissionStore.getGroupDecision(origin, types)) {
            PermissionDecision.ALLOW -> return GeckoResult.fromValue(ContentPermission.VALUE_ALLOW)
            PermissionDecision.DENY -> return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
            null -> Unit
        }

        val result = GeckoResult<Int>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            PendingInteraction.SitePermission(
                request = BrowserInteractionRequest.SitePermission(
                    requestId = requestId,
                    origin = origin,
                    permissions = types,
                ),
                onResolve = { allow ->
                    if (completed.compareAndSet(false, true)) {
                        permissionStore.setDecisions(
                            origin = origin,
                            types = types,
                            decision = if (allow) PermissionDecision.ALLOW else PermissionDecision.DENY,
                        )
                        result.complete(
                            if (allow) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY,
                        )
                    }
                },
            ),
        )
        return result
    }

    override fun onMediaPermissionRequest(
        session: GeckoSession,
        uri: String,
        video: Array<out MediaSource>?,
        audio: Array<out MediaSource>?,
        callback: MediaCallback,
    ) {
        val hasVideo = !video.isNullOrEmpty()
        val hasAudio = !audio.isNullOrEmpty()

        if ((hasVideo && !isOsPermissionGranted(Manifest.permission.CAMERA)) ||
            (hasAudio && !isOsPermissionGranted(Manifest.permission.RECORD_AUDIO))
        ) {
            callback.reject()
            return
        }

        val types = buildSet {
            if (hasVideo) add(SitePermissionType.CAMERA)
            if (hasAudio) add(SitePermissionType.MICROPHONE)
        }
        if (types.isEmpty()) {
            callback.reject()
            return
        }

        val origin = SessionPermissionStore.extractOrigin(uri)
        when (permissionStore.getGroupDecision(origin, types)) {
            PermissionDecision.ALLOW -> {
                callback.grant(video?.firstOrNull(), audio?.firstOrNull())
                return
            }

            PermissionDecision.DENY -> {
                callback.reject()
                return
            }

            null -> Unit
        }

        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            PendingInteraction.SitePermission(
                request = BrowserInteractionRequest.SitePermission(
                    requestId = requestId,
                    origin = origin,
                    permissions = types,
                ),
                onResolve = { allow ->
                    if (completed.compareAndSet(false, true)) {
                        permissionStore.setDecisions(
                            origin = origin,
                            types = types,
                            decision = if (allow) PermissionDecision.ALLOW else PermissionDecision.DENY,
                        )
                        if (allow) {
                            callback.grant(video?.firstOrNull(), audio?.firstOrNull())
                        } else {
                            callback.reject()
                        }
                    }
                },
            ),
        )
    }

    private fun isOsPermissionGranted(permission: String): Boolean = ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    private fun areRequestedPermissionsGranted(
        requested: List<String>,
        grants: Map<String, Boolean>,
    ): Boolean {
        val locationPermissions = setOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        val requestsLocation = requested.any { it in locationPermissions }
        val locationGranted = !requestsLocation ||
            locationPermissions.any {
                grants[it] == true || isOsPermissionGranted(it)
            }
        val nonLocationGranted = requested
            .filterNot { it in locationPermissions }
            .all { grants[it] == true || isOsPermissionGranted(it) }
        return locationGranted && nonLocationGranted
    }
}
