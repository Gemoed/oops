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
package com.common.oops.core.browser.internal.extensions

import com.common.oops.core.browser.internal.engine.MainThreadDispatcher
import com.common.oops.core.model.data.AdBlockerPolicy
import dagger.Lazy
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

internal interface AdBlockerNativePort {
    fun postMessage(message: JSONObject)
}

internal interface AdBlockerExtensionTransport {
    fun ensureInstalled(
        onPortConnected: (AdBlockerNativePort) -> Unit,
        onPortDisconnected: (AdBlockerNativePort) -> Unit,
        onBlockedCount: (url: String, count: Int) -> Unit = { _, _ -> },
        onInstallFailed: () -> Unit = {},
        onExtensionReady: (WebExtension) -> Unit = {},
    )
}

/**
 * Installs and manages Oops's bundled uBlock Origin built-in WebExtension, pushes
 * [AdBlockerPolicy] updates over the `oopsUblockBridge` native messaging port, and forwards
 * per-page blocked request counts back to site security tracking.
 */
internal class GeckoAdBlockerExtensionBridge internal constructor(
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val transport: AdBlockerExtensionTransport,
    private val onBlockedCount: (url: String, count: Int) -> Unit = { _, _ -> },
) {
    constructor(
        runtime: Lazy<GeckoRuntime>,
        mainThreadDispatcher: MainThreadDispatcher,
        onBlockedCount: (url: String, count: Int) -> Unit = { _, _ -> },
    ) : this(
        runOnMainThread = mainThreadDispatcher::run,
        transport = GeckoWebExtensionAdBlockerTransport(runtime),
        onBlockedCount = onBlockedCount,
    )

    @Volatile
    private var latestPolicy: AdBlockerPolicy = AdBlockerPolicy()

    @Volatile
    private var installRequested = false

    @Volatile
    private var extensionRegistered = false

    private var activePort: AdBlockerNativePort? = null
    private var installedExtension: WebExtension? = null
    private val pendingActionSessions = mutableListOf<java.lang.ref.WeakReference<org.mozilla.geckoview.GeckoSession>>()

    /**
     * Attaches a lightweight no-op [WebExtension.ActionDelegate] on [session] so GeckoView stops
     * emitting `No listener for GeckoView:BrowserAction:Update` warnings for per-tab badge refreshes
     * from bundled uBlock Origin.
     */
    fun attachSessionActionDelegate(session: org.mozilla.geckoview.GeckoSession) {
        runOnMainThread {
            val ext = installedExtension
            if (ext != null) {
                session.webExtensionController.setActionDelegate(ext, NoOpAdBlockerActionDelegate)
            } else {
                pendingActionSessions += java.lang.ref.WeakReference(session)
            }
        }
    }

    fun setPolicy(policy: AdBlockerPolicy) {
        latestPolicy = policy
        runOnMainThread {
            ensureRegisteredLocked()
            activePort?.postMessage(toPolicyPayload(latestPolicy))
        }
    }

    /** Idempotent registration of bundled uBlock Origin; repeated policy updates never re-register. */
    fun ensureRegistered() {
        runOnMainThread {
            ensureRegisteredLocked()
        }
    }

    private fun ensureRegisteredLocked() {
        if (installRequested || extensionRegistered) return
        installRequested = true
        transport.ensureInstalled(
            onPortConnected = { port ->
                activePort = port
                extensionRegistered = true
                port.postMessage(toPolicyPayload(latestPolicy))
            },
            onPortDisconnected = { port ->
                if (activePort === port) {
                    activePort = null
                }
            },
            onBlockedCount = onBlockedCount,
            onInstallFailed = {
                runOnMainThread {
                    installRequested = false
                    extensionRegistered = false
                    pendingActionSessions.clear()
                }
            },
            onExtensionReady = { ext ->
                runOnMainThread {
                    installedExtension = ext
                    val iterator = pendingActionSessions.iterator()
                    while (iterator.hasNext()) {
                        val session = iterator.next().get()
                        iterator.remove()
                        if (session != null && session.isOpen) {
                            session.webExtensionController.setActionDelegate(ext, NoOpAdBlockerActionDelegate)
                        }
                    }
                }
            },
        )
    }

    internal fun isRegistrationRequested(): Boolean = installRequested || extensionRegistered

    internal companion object {
        const val UBLOCK_EXTENSION_LOCATION = "resource://android/assets/ublock_origin/"
        const val UBLOCK_EXTENSION_ID = "uBlock0@raymondhill.net"
        const val UBLOCK_NATIVE_APP = "oopsUblockBridge"

        fun toPolicyPayload(policy: AdBlockerPolicy): JSONObject = JSONObject()
            .put("type", "setPolicy")
            .put("globalEnabled", policy.globalEnabled)
            .put("allowlistedHosts", JSONArray(policy.allowlistedHosts.sorted()))
            .put("enabledOverrideHosts", JSONArray(policy.enabledOverrideHosts.sorted()))
    }
}

private object NoOpAdBlockerActionDelegate : WebExtension.ActionDelegate

private class GeckoWebExtensionAdBlockerTransport(
    private val runtime: Lazy<GeckoRuntime>,
) : AdBlockerExtensionTransport {
    override fun ensureInstalled(
        onPortConnected: (AdBlockerNativePort) -> Unit,
        onPortDisconnected: (AdBlockerNativePort) -> Unit,
        onBlockedCount: (url: String, count: Int) -> Unit,
        onInstallFailed: () -> Unit,
        onExtensionReady: (WebExtension) -> Unit,
    ) {
        val controller = runtime.get().webExtensionController
        controller.ensureBuiltIn(
            GeckoAdBlockerExtensionBridge.UBLOCK_EXTENSION_LOCATION,
            GeckoAdBlockerExtensionBridge.UBLOCK_EXTENSION_ID,
        ).accept(
            { ext ->
                if (ext == null) {
                    onInstallFailed()
                    return@accept
                }
                if (!ext.metaData.enabled) {
                    controller.enable(ext, WebExtensionController.EnableSource.USER)
                }
                if (!ext.metaData.allowedInPrivateBrowsing) {
                    controller.setAllowedInPrivateBrowsing(ext, true)
                }
                // Register an action delegate so GeckoView stops emitting
                // `No listener for GeckoView:BrowserAction:Update` warnings on
                // every blocked request / badge refresh from bundled uBlock Origin.
                ext.setActionDelegate(NoOpAdBlockerActionDelegate)
                onExtensionReady(ext)
                ext.setMessageDelegate(
                    object : WebExtension.MessageDelegate {
                        override fun onConnect(port: WebExtension.Port) {
                            val nativePort = object : AdBlockerNativePort {
                                override fun postMessage(message: JSONObject) {
                                    port.postMessage(message)
                                }
                            }
                            port.setDelegate(
                                object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                        val json = message as? JSONObject ?: return
                                        if (json.optString("type") != "blockedCount") return
                                        val url = json.optString("url").trim()
                                        val count = json.optInt("count", -1)
                                        if (url.isNotEmpty() && count >= 0) {
                                            onBlockedCount(url, count)
                                        }
                                    }

                                    override fun onDisconnect(disconnectedPort: WebExtension.Port) {
                                        onPortDisconnected(nativePort)
                                    }
                                },
                            )
                            onPortConnected(nativePort)
                        }
                    },
                    GeckoAdBlockerExtensionBridge.UBLOCK_NATIVE_APP,
                )
            },
            {
                onInstallFailed()
            },
        )
    }
}
