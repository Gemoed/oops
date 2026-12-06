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

import android.content.Context
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.data.ExtensionInstallMethod
import com.common.lore.core.model.data.SitePermissionSettings
import com.common.lore.core.model.data.TrackingProtectionLevel
import dagger.Lazy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import org.json.JSONObject
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebExtension

/**
 * Encapsulates [GeckoSession] creation, delegate wiring, desktop-mode settings, session state
 * restoration, and built-in zoom [WebExtension] port attachment for [GeckoBrowserController].
 */
internal class GeckoSessionBridge(
    private val appContext: Context,
    private val runtime: Lazy<GeckoRuntime>,
    private val appScope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val interactionQueue: InteractionQueue,
    private val downloadHandoffHandler: DownloadHandoffHandler,
    private val sessionPermissionStore: SessionPermissionStore,
    private val externalUriEvents: MutableSharedFlow<BrowserExternalUriEvent>,
    private val userMessages: MutableSharedFlow<String>,
    private val onInstallExtensionUri: (url: String, method: ExtensionInstallMethod) -> Unit,
    private val runOnMainThread: (() -> Unit) -> Unit,
) {
    private var zoomExtension: WebExtension? = null
    private var zoomExtensionRequested = false
    private val pendingZoomAttachments = mutableListOf<(WebExtension) -> Unit>()

    private var faviconExtension: WebExtension? = null
    private var faviconExtensionRequested = false
    private val pendingFaviconAttachments = mutableListOf<(WebExtension) -> Unit>()

    fun createSession(
        isPrivate: Boolean,
        isDesktopMode: Boolean,
        trackingProtectionLevel: TrackingProtectionLevel,
    ): GeckoSession = GeckoSession(
        GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .userAgentMode(
                if (isDesktopMode) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                },
            )
            .viewportMode(
                if (isDesktopMode) {
                    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                },
            )
            .build(),
    ).apply {
        TrackingProtectionMapper.applyToSession(trackingProtectionLevel, this)
    }

    fun attachDelegates(
        session: GeckoSession,
        tabId: String,
        controller: GeckoBrowserController,
        trackingProtectionLevel: TrackingProtectionLevel,
        sitePermissionSettings: SitePermissionSettings,
        translationController: GeckoTranslationController? = null,
        onReopenSession: (tabId: String, crashedSession: GeckoSession, lastUrl: String) -> Unit,
    ): GeckoSession = session.apply {
        TrackingProtectionMapper.applyToSession(trackingProtectionLevel, this)
        navigationDelegate = LoreNavigationDelegate(
            tabId = tabId,
            controller = controller,
            externalUriEvents = externalUriEvents,
        )
        progressDelegate = LoreProgressDelegate(
            tabId = tabId,
            controller = controller,
        )
        contentDelegate = LoreContentDelegate(
            tabId = tabId,
            controller = controller,
            appScope = appScope,
            interactionQueue = interactionQueue,
            downloadHandoffHandler = downloadHandoffHandler,
            userMessages = userMessages,
            onInstallExtensionUri = onInstallExtensionUri,
            onReopenSession = onReopenSession,
        )
        promptDelegate = LorePromptDelegate(
            appContext = appContext,
            appScope = appScope,
            ioDispatcher = ioDispatcher,
            interactionQueue = interactionQueue,
        )
        permissionDelegate = LorePermissionDelegate(
            appContext = appContext,
            permissionStore = sessionPermissionStore,
            interactionQueue = interactionQueue,
        ).apply {
            this.sitePermissionSettings = sitePermissionSettings
        }
        contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(
                session: GeckoSession,
                event: ContentBlocking.BlockEvent,
            ) {
                controller.onContentBlocked(tabId, event)
            }
        }
        if (translationController != null) {
            translationsSessionDelegate = translationController.createSessionDelegate(tabId)
        }
    }

    fun createSessionWithDelegates(
        tabId: String,
        controller: GeckoBrowserController,
        isPrivate: Boolean,
        isDesktopMode: Boolean,
        trackingProtectionLevel: TrackingProtectionLevel,
        sitePermissionSettings: SitePermissionSettings,
        translationController: GeckoTranslationController? = null,
        onReopenSession: (tabId: String, crashedSession: GeckoSession, lastUrl: String) -> Unit,
    ): GeckoSession = attachDelegates(
        session = createSession(
            isPrivate = isPrivate,
            isDesktopMode = isDesktopMode,
            trackingProtectionLevel = trackingProtectionLevel,
        ),
        tabId = tabId,
        controller = controller,
        trackingProtectionLevel = trackingProtectionLevel,
        sitePermissionSettings = sitePermissionSettings,
        translationController = translationController,
        onReopenSession = onReopenSession,
    )

    fun attachZoomExtension(
        session: GeckoSession,
        onPortConnected: (WebExtension.Port) -> Int,
        onPortDisconnected: (WebExtension.Port) -> Unit,
    ) {
        runOnMainThread {
            val attach: (WebExtension) -> Unit = { ext ->
                session.webExtensionController.setMessageDelegate(
                    ext,
                    object : WebExtension.MessageDelegate {
                        override fun onConnect(port: WebExtension.Port) {
                            val zoomPercent = onPortConnected(port)
                            port.setDelegate(
                                object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) = Unit

                                    override fun onDisconnect(disconnectedPort: WebExtension.Port) {
                                        onPortDisconnected(disconnectedPort)
                                    }
                                },
                            )
                            if (zoomPercent != 100) {
                                postZoomMessage(port, zoomPercent)
                            }
                        }
                    },
                    ZOOM_EXTENSION_NATIVE_APP,
                )
            }
            val existing = zoomExtension
            if (existing != null) {
                attach(existing)
            } else {
                pendingZoomAttachments += attach
                if (!zoomExtensionRequested) {
                    zoomExtensionRequested = true
                    runtime.get().webExtensionController
                        .ensureBuiltIn(ZOOM_EXTENSION_LOCATION, ZOOM_EXTENSION_ID)
                        .accept { ext ->
                            if (ext != null) {
                                zoomExtension = ext
                                pendingZoomAttachments.forEach { it(ext) }
                                pendingZoomAttachments.clear()
                            }
                        }
                }
            }
        }
    }

    fun attachFaviconExtension(
        session: GeckoSession,
        onFaviconFound: (url: String, pageOrigin: String) -> Unit,
    ) {
        runOnMainThread {
            val attach: (WebExtension) -> Unit = { ext ->
                session.webExtensionController.setMessageDelegate(
                    ext,
                    object : WebExtension.MessageDelegate {
                        override fun onConnect(port: WebExtension.Port) {
                            port.setDelegate(
                                object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                        val json = message as? JSONObject ?: return
                                        if (json.optString("type") != "lore_favicon") return
                                        val url = json.optString("url").trim()
                                        val pageOrigin = json.optString("pageOrigin").trim()
                                        if (url.isNotEmpty()) {
                                            onFaviconFound(url, pageOrigin)
                                        }
                                    }

                                    override fun onDisconnect(disconnectedPort: WebExtension.Port) = Unit
                                },
                            )
                        }
                    },
                    FAVICON_EXTENSION_NATIVE_APP,
                )
            }
            val existing = faviconExtension
            if (existing != null) {
                attach(existing)
            } else {
                pendingFaviconAttachments += attach
                if (!faviconExtensionRequested) {
                    faviconExtensionRequested = true
                    runtime.get().webExtensionController
                        .ensureBuiltIn(FAVICON_EXTENSION_LOCATION, FAVICON_EXTENSION_ID)
                        .accept { ext ->
                            if (ext != null) {
                                faviconExtension = ext
                                pendingFaviconAttachments.forEach { it(ext) }
                                pendingFaviconAttachments.clear()
                            }
                        }
                }
            }
        }
    }

    fun sendZoomPercent(port: WebExtension.Port, zoomPercent: Int) {
        runOnMainThread {
            postZoomMessage(port, zoomPercent)
        }
    }

    fun applyDesktopModeSettings(session: GeckoSession, enabled: Boolean) {
        session.settings.userAgentMode = if (enabled) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        session.settings.viewportMode = if (enabled) {
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }
    }

    fun restoreSessionStateIfValid(session: GeckoSession, serialized: String?): Boolean {
        if (serialized.isNullOrBlank()) return false
        val parsed = runCatching { GeckoSession.SessionState.fromString(serialized) }.getOrNull()
            ?: return false
        if (parsed.isEmpty()) return false
        session.restoreState(parsed)
        return true
    }

    private fun postZoomMessage(port: WebExtension.Port, zoomPercent: Int) {
        port.postMessage(
            JSONObject()
                .put("type", "zoom")
                .put("value", zoomPercent / 100.0),
        )
    }

    private companion object {
        const val ZOOM_EXTENSION_LOCATION = "resource://android/assets/lore_zoom/"
        const val ZOOM_EXTENSION_ID = "lore-zoom@common.lore"
        const val ZOOM_EXTENSION_NATIVE_APP = "loreZoom"

        const val FAVICON_EXTENSION_LOCATION = "resource://android/assets/lore_favicon/"
        const val FAVICON_EXTENSION_ID = "lore-favicon@common.lore"
        const val FAVICON_EXTENSION_NATIVE_APP = "loreFavicon"
    }
}
