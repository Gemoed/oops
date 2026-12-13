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
import dagger.Lazy
import org.json.JSONObject
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import java.util.concurrent.ConcurrentHashMap

/**
 * Installs and manages Oops's built-in `oops_insets` WebExtension, dispatching deduplicated
 * viewport safe-area insets (in CSS pixels) to active [GeckoSession] content scripts.
 */
internal class GeckoInsetsExtensionBridge(
    private val runtime: Lazy<GeckoRuntime>,
    private val mainThreadDispatcher: MainThreadDispatcher,
) {
    private var insetsExtension: WebExtension? = null
    private var insetsExtensionRequested = false
    private val pendingAttachments = mutableListOf<(WebExtension) -> Unit>()
    private val insetsPorts = ConcurrentHashMap<String, WebExtension.Port>()
    private val lastSentInsets = ConcurrentHashMap<String, Pair<Int, Int>>()

    @Volatile
    private var currentInsets: Pair<Int, Int> = 0 to 0

    fun updateViewportSafeInsets(tabId: String?, topCssPx: Int, bottomCssPx: Int) {
        val clamped = topCssPx.coerceAtLeast(0) to bottomCssPx.coerceAtLeast(0)
        currentInsets = clamped
        if (tabId == null) return
        val port = insetsPorts[tabId] ?: return
        if (lastSentInsets[tabId] == clamped) return
        lastSentInsets[tabId] = clamped
        mainThreadDispatcher.run {
            postInsetsMessage(port, clamped.first, clamped.second)
        }
    }

    fun attachInsetsExtension(
        tabId: String,
        session: GeckoSession,
    ) {
        mainThreadDispatcher.run {
            val attach: (WebExtension) -> Unit = { ext ->
                session.webExtensionController.setMessageDelegate(
                    ext,
                    object : WebExtension.MessageDelegate {
                        override fun onConnect(port: WebExtension.Port) {
                            insetsPorts[tabId] = port
                            lastSentInsets.remove(tabId)
                            port.setDelegate(
                                object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) = Unit

                                    override fun onDisconnect(disconnectedPort: WebExtension.Port) {
                                        if (insetsPorts.entries.removeIf { it.key == tabId && it.value === disconnectedPort }) {
                                            lastSentInsets.remove(tabId)
                                        }
                                    }
                                },
                            )
                            val (top, bottom) = currentInsets
                            if (top > 0 || bottom > 0) {
                                lastSentInsets[tabId] = top to bottom
                                postInsetsMessage(port, top, bottom)
                            }
                        }
                    },
                    INSETS_EXTENSION_NATIVE_APP,
                )
            }
            val existing = insetsExtension
            if (existing != null) {
                attach(existing)
            } else {
                pendingAttachments += attach
                if (!insetsExtensionRequested) {
                    insetsExtensionRequested = true
                    runtime.get().webExtensionController
                        .ensureBuiltIn(INSETS_EXTENSION_LOCATION, INSETS_EXTENSION_ID)
                        .accept(
                            { ext ->
                                if (ext != null) {
                                    insetsExtension = ext
                                    pendingAttachments.forEach { it(ext) }
                                    pendingAttachments.clear()
                                }
                            },
                            { error ->
                                android.util.Log.e("OopsInsets", "Failed to install oops_insets", error)
                            },
                        )
                }
            }
        }
    }

    fun removePort(tabId: String) {
        insetsPorts.remove(tabId)
        lastSentInsets.remove(tabId)
    }

    private fun postInsetsMessage(port: WebExtension.Port, topCssPx: Int, bottomCssPx: Int) {
        port.postMessage(
            JSONObject()
                .put("type", "insets")
                .put("top", topCssPx)
                .put("bottom", bottomCssPx),
        )
    }

    private companion object {
        const val INSETS_EXTENSION_LOCATION = "resource://android/assets/oops_insets/"
        const val INSETS_EXTENSION_ID = "oops-insets@common.oops"
        const val INSETS_EXTENSION_NATIVE_APP = "oopsInsets"
    }
}
