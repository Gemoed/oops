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
import com.common.lore.core.browser.internal.delegates.LorePermissionDelegate
import com.common.lore.core.browser.internal.engine.NetworkMeteredChecker
import com.common.lore.core.browser.internal.security.SessionPermissionStore
import com.common.lore.core.browser.internal.state.TabScopedInteractionQueue
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.PermissionDecision
import com.common.lore.core.model.browser.SitePermissionType
import com.common.lore.core.model.data.AutoplayPolicy
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.model.data.SitePermissionSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class LorePermissionDelegateTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val session = GeckoSession()

    private fun permission(
        perm: Int,
        uri: String = "https://example.com/page",
    ): ContentPermission {
        val instance = object : ContentPermission() {}
        ContentPermission::class.java.getDeclaredField("permission").apply {
            isAccessible = true
            setInt(instance, perm)
        }
        ContentPermission::class.java.getDeclaredField("uri").apply {
            isAccessible = true
            set(instance, uri)
        }
        return instance
    }

    @Test
    fun `drmContent ALLOWED returns VALUE_ALLOW, BLOCKED returns VALUE_DENY, ASK returns VALUE_PROMPT`() {
        val delegate = LorePermissionDelegate(context, SessionPermissionStore(), TabScopedInteractionQueue())

        delegate.sitePermissionSettings = SitePermissionSettings(drmContent = GlobalPermissionPolicy.ALLOWED)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_ALLOW)

        delegate.sitePermissionSettings = SitePermissionSettings(drmContent = GlobalPermissionPolicy.BLOCKED)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_DENY)

        delegate.sitePermissionSettings = SitePermissionSettings(drmContent = GlobalPermissionPolicy.ASK_TO_ALLOW)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_PROMPT)
    }

    @Test
    fun `local network, cross-site cookies, notifications, and persistent storage honor blocked and cached decisions`() {
        val store = SessionPermissionStore()
        val queue = TabScopedInteractionQueue()
        val delegate = LorePermissionDelegate(context, store, queue)

        delegate.sitePermissionSettings = SitePermissionSettings(
            localNetworkDevices = GlobalPermissionPolicy.BLOCKED,
            crossSiteCookies = GlobalPermissionPolicy.BLOCKED,
            notifications = GlobalPermissionPolicy.BLOCKED,
            persistentStorage = GlobalPermissionPolicy.BLOCKED,
        )
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_DENY)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_DENY)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_DENY)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_DENY)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_DENY)

        delegate.sitePermissionSettings = SitePermissionSettings()
        store.setDecisions("https://example.com", setOf(SitePermissionType.NOTIFICATIONS), PermissionDecision.ALLOW)
        store.setDecisions("https://example.com", setOf(SitePermissionType.LOCAL_NETWORK_DEVICES), PermissionDecision.ALLOW)
        store.setDecisions("https://example.com", setOf(SitePermissionType.CROSS_SITE_COOKIES), PermissionDecision.ALLOW)
        store.setDecisions("https://example.com", setOf(SitePermissionType.PERSISTENT_STORAGE), PermissionDecision.ALLOW)

        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_ALLOW)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_ALLOW)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_ALLOW)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_ALLOW)
    }

    @Test
    fun `autoplay policy denies audible and allows inaudible for ALLOW_AUDIO_ONLY`() {
        val delegate = LorePermissionDelegate(context, SessionPermissionStore(), TabScopedInteractionQueue())
        delegate.sitePermissionSettings = SitePermissionSettings(autoplay = AutoplayPolicy.ALLOW_AUDIO_ONLY)

        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_DENY)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_ALLOW)
    }

    @Test
    fun `empty OS permission request rejects immediately and missing media OS permission requests runtime grant`() {
        val queue = TabScopedInteractionQueue()
        val meteredChecker = NetworkMeteredChecker { true }
        val delegate = LorePermissionDelegate(
            appContext = context,
            permissionStore = SessionPermissionStore(),
            interactionQueue = queue,
            networkMeteredChecker = meteredChecker,
            tabId = "tab-media",
        )

        var grantedCalled = false
        var rejectedCalled = false
        delegate.onAndroidPermissionsRequest(
            session,
            emptyArray(),
            object : GeckoSession.PermissionDelegate.Callback {
                override fun grant() {
                    grantedCalled = true
                }

                override fun reject() {
                    rejectedCalled = true
                }
            },
        )
        assertThat(grantedCalled).isFalse()
        assertThat(rejectedCalled).isTrue()

        delegate.sitePermissionSettings = SitePermissionSettings(autoplay = AutoplayPolicy.BLOCK_ON_CELLULAR)
        assertThat(
            delegate.onContentPermissionRequest(
                session,
                permission(GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE),
            ).poll(100),
        ).isEqualTo(ContentPermission.VALUE_DENY)

        // When CAMERA OS permission is missing, onMediaPermissionRequest prompts for OS permission first.
        if (context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            val videoSource = object : GeckoSession.PermissionDelegate.MediaSource() {}
            delegate.onMediaPermissionRequest(
                session = session,
                uri = "https://meet.example.com/room",
                video = arrayOf(videoSource),
                audio = null,
                callback = object : GeckoSession.PermissionDelegate.MediaCallback {
                    override fun grant(video: GeckoSession.PermissionDelegate.MediaSource?, audio: GeckoSession.PermissionDelegate.MediaSource?) = Unit
                    override fun reject() = Unit
                },
            )
            val request = queue.current.value as? BrowserInteractionRequest.OsPermission
            assertThat(request?.androidPermissions).containsExactly(Manifest.permission.CAMERA)
        }
    }
}
