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

import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import java.util.concurrent.ConcurrentHashMap

internal class GeckoZoomExtensionBridge(
    private val sessionBridge: GeckoSessionBridge,
) {
    private val zoomPorts = ConcurrentHashMap<String, WebExtension.Port>()

    fun setZoomPercent(tabId: String, zoomPercent: Int) {
        val clamped = zoomPercent.coerceIn(30, 300)
        val port = zoomPorts[tabId]
        if (port != null) {
            sessionBridge.sendZoomPercent(port, clamped)
        }
    }

    fun setStatusBarInsetPx(tabId: String, insetPx: Int) {
        val port = zoomPorts[tabId]
        if (port != null) {
            sessionBridge.sendStatusBarInsetPx(port, insetPx)
        }
    }

    fun attachZoomExtension(
        tabId: String,
        session: GeckoSession,
        getCurrentZoom: () -> Int,
        getCurrentStatusBarInsetPx: () -> Int,
    ) {
        sessionBridge.attachZoomExtension(
            session = session,
            onPortConnected = { port ->
                zoomPorts[tabId] = port
                getCurrentZoom() to getCurrentStatusBarInsetPx()
            },
            onPortDisconnected = { disconnectedPort ->
                zoomPorts.entries.removeIf { it.key == tabId && it.value === disconnectedPort }
            },
        )
    }

    fun removePort(tabId: String) {
        zoomPorts.remove(tabId)
    }
}
