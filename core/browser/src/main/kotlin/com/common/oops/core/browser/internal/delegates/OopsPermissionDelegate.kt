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
package com.common.oops.core.browser.internal.delegates

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.common.oops.core.browser.internal.engine.NetworkMeteredChecker
import com.common.oops.core.browser.internal.security.SessionPermissionStore
import com.common.oops.core.browser.internal.state.PendingInteraction
import com.common.oops.core.browser.internal.state.TabScopedInteractionQueue
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.model.browser.PermissionDecision
import com.common.oops.core.model.browser.SitePermissionType
import com.common.oops.core.model.data.AutoplayPolicy
import com.common.oops.core.model.data.GlobalPermissionPolicy
import com.common.oops.core.model.data.SitePermissionSettings
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.MediaCallback
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.MediaSource
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

internal class OopsPermissionDelegate(
    private val appContext: Context,
    private val permissionStore: SessionPermissionStore,
    private val interactionQueue: TabScopedInteractionQueue,
    private val networkMeteredChecker: NetworkMeteredChecker = NetworkMeteredChecker { false },
    private val tabId: String = "",
) : GeckoSession.PermissionDelegate {

    @Volatile
    var sitePermissionSettings: SitePermissionSettings = SitePermissionSettings()

    override fun onAndroidPermissionsRequest(
        session: GeckoSession,
        permissions: Array<out String>?,
        callback: GeckoSession.PermissionDelegate.Callback,
    ) {
        val requested = permissions?.filter { it.isNotBlank() }.orEmpty()
        if (requested.isEmpty()) {
            // Fail closed: empty Android permission requests must never auto-grant.
            callback.reject()
            return
        }

        requestOsPermissions(
            requested = requested,
            origin = "",
            onGranted = callback::grant,
            onDenied = callback::reject,
        )
    }

    override fun onContentPermissionRequest(
        session: GeckoSession,
        perm: ContentPermission,
    ): GeckoResult<Int> {
        val settings = sitePermissionSettings
        val isPrivate = perm.privateMode || session.settings.usePrivateMode
        when (perm.permission) {
            PERMISSION_AUTOPLAY_AUDIBLE -> {
                val allow = when (settings.autoplay) {
                    AutoplayPolicy.ALLOW_AUDIO_AND_VIDEO -> true
                    AutoplayPolicy.ALLOW_AUDIO_ONLY -> false
                    AutoplayPolicy.BLOCK_ON_CELLULAR -> !networkMeteredChecker.isMeteredConnection()
                    AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO -> false
                }
                return GeckoResult.fromValue(if (allow) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY)
            }

            PERMISSION_AUTOPLAY_INAUDIBLE -> {
                val allow = when (settings.autoplay) {
                    AutoplayPolicy.ALLOW_AUDIO_AND_VIDEO,
                    AutoplayPolicy.ALLOW_AUDIO_ONLY,
                    -> true

                    AutoplayPolicy.BLOCK_ON_CELLULAR -> !networkMeteredChecker.isMeteredConnection()

                    AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO -> false
                }
                return GeckoResult.fromValue(if (allow) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY)
            }

            PERMISSION_GEOLOCATION -> {
                if (settings.location == GlobalPermissionPolicy.BLOCKED) {
                    return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
                }
                return handlePromptedContentPermission(perm, setOf(SitePermissionType.LOCATION), isPrivate)
            }

            PERMISSION_DESKTOP_NOTIFICATION -> {
                if (settings.notifications == GlobalPermissionPolicy.BLOCKED) {
                    return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
                }
                return handlePromptedContentPermission(perm, setOf(SitePermissionType.NOTIFICATIONS), isPrivate)
            }

            PERMISSION_PERSISTENT_STORAGE -> {
                if (settings.persistentStorage == GlobalPermissionPolicy.BLOCKED) {
                    return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
                }
                return handlePromptedContentPermission(perm, setOf(SitePermissionType.PERSISTENT_STORAGE), isPrivate)
            }

            PERMISSION_STORAGE_ACCESS -> {
                if (settings.crossSiteCookies == GlobalPermissionPolicy.BLOCKED) {
                    return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
                }
                return handlePromptedContentPermission(perm, setOf(SitePermissionType.CROSS_SITE_COOKIES), isPrivate)
            }

            PERMISSION_LOCAL_DEVICE_ACCESS,
            PERMISSION_LOCAL_NETWORK_ACCESS,
            -> {
                if (settings.localNetworkDevices == GlobalPermissionPolicy.BLOCKED) {
                    return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
                }
                return handlePromptedContentPermission(perm, setOf(SitePermissionType.LOCAL_NETWORK_DEVICES), isPrivate)
            }

            PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> {
                val value = when (settings.drmContent) {
                    GlobalPermissionPolicy.ALLOWED -> ContentPermission.VALUE_ALLOW
                    GlobalPermissionPolicy.BLOCKED -> ContentPermission.VALUE_DENY
                    GlobalPermissionPolicy.ASK_TO_ALLOW -> ContentPermission.VALUE_PROMPT
                }
                return GeckoResult.fromValue(value)
            }

            else -> return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
        }
    }

    private fun handlePromptedContentPermission(
        perm: ContentPermission,
        types: Set<SitePermissionType>,
        isPrivate: Boolean,
    ): GeckoResult<Int> {
        val origin = SessionPermissionStore.extractOrigin(perm.uri)
        if (origin.isEmpty()) {
            return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
        }
        when (permissionStore.getGroupDecision(origin, types, isPrivate)) {
            PermissionDecision.ALLOW -> return GeckoResult.fromValue(ContentPermission.VALUE_ALLOW)
            PermissionDecision.DENY -> return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
            null -> Unit
        }

        val result = GeckoResult<Int>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            interaction = PendingInteraction.SitePermission(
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
                            isPrivate = isPrivate,
                        )
                        result.complete(
                            if (allow) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY,
                        )
                    }
                },
            ),
            tabId = tabId,
            origin = origin,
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
        val settings = sitePermissionSettings
        val isPrivate = session.settings.usePrivateMode

        if ((hasVideo && settings.camera == GlobalPermissionPolicy.BLOCKED) ||
            (hasAudio && settings.microphone == GlobalPermissionPolicy.BLOCKED)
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
        if (origin.isEmpty()) {
            callback.reject()
            return
        }

        val missingOsPermissions = buildList {
            if (hasVideo && !isOsPermissionGranted(Manifest.permission.CAMERA)) {
                add(Manifest.permission.CAMERA)
            }
            if (hasAudio && !isOsPermissionGranted(Manifest.permission.RECORD_AUDIO)) {
                add(Manifest.permission.RECORD_AUDIO)
            }
        }
        if (missingOsPermissions.isNotEmpty()) {
            requestOsPermissions(
                requested = missingOsPermissions,
                origin = origin,
                onGranted = {
                    promptSiteMediaPermission(
                        origin = origin,
                        types = types,
                        isPrivate = isPrivate,
                        video = video,
                        audio = audio,
                        callback = callback,
                    )
                },
                onDenied = callback::reject,
            )
            return
        }

        promptSiteMediaPermission(
            origin = origin,
            types = types,
            isPrivate = isPrivate,
            video = video,
            audio = audio,
            callback = callback,
        )
    }

    private fun promptSiteMediaPermission(
        origin: String,
        types: Set<SitePermissionType>,
        isPrivate: Boolean,
        video: Array<out MediaSource>?,
        audio: Array<out MediaSource>?,
        callback: MediaCallback,
    ) {
        when (permissionStore.getGroupDecision(origin, types, isPrivate)) {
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
            interaction = PendingInteraction.SitePermission(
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
                            isPrivate = isPrivate,
                        )
                        if (allow) {
                            callback.grant(video?.firstOrNull(), audio?.firstOrNull())
                        } else {
                            callback.reject()
                        }
                    }
                },
            ),
            tabId = tabId,
            origin = origin,
        )
    }

    private fun requestOsPermissions(
        requested: List<String>,
        origin: String,
        onGranted: () -> Unit,
        onDenied: () -> Unit,
    ) {
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            interaction = PendingInteraction.OsPermission(
                request = BrowserInteractionRequest.OsPermission(
                    requestId = requestId,
                    androidPermissions = requested,
                ),
                onResolve = { grants ->
                    if (completed.compareAndSet(false, true)) {
                        if (areRequestedPermissionsGranted(requested, grants)) {
                            onGranted()
                        } else {
                            onDenied()
                        }
                    }
                },
                onCancel = {
                    if (completed.compareAndSet(false, true)) {
                        onDenied()
                    }
                },
            ),
            tabId = tabId,
            origin = origin,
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
