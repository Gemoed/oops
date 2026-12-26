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
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

internal interface ForceDarkExtensionHandle {
    val isEnabled: Boolean
    val isAllowedInPrivateBrowsing: Boolean
}

internal interface ForceDarkExtensionTransport {
    fun ensureBuiltIn(onResult: (ForceDarkExtensionHandle?) -> Unit)
    fun findInstalled(onResult: (ForceDarkExtensionHandle?) -> Unit)
    fun enable(handle: ForceDarkExtensionHandle)
    fun disable(handle: ForceDarkExtensionHandle)
    fun allowInPrivateBrowsing(handle: ForceDarkExtensionHandle)
}

/**
 * Manages the bundled Dark Reader built-in WebExtension (`addon@darkreader.org`) for global
 * Force Dark Theme. Avoids installing or starting the extension while Force Dark Theme remains off.
 */
internal class GeckoForceDarkExtensionBridge internal constructor(
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val transport: ForceDarkExtensionTransport,
) {
    constructor(
        runtime: Lazy<GeckoRuntime>,
        mainThreadDispatcher: MainThreadDispatcher,
    ) : this(
        runOnMainThread = mainThreadDispatcher::run,
        transport = GeckoWebExtensionForceDarkTransport(runtime),
    )

    @Volatile
    private var latestEnabled: Boolean = false

    private var cachedHandle: ForceDarkExtensionHandle? = null
    private var requestInFlight = false

    @Volatile
    private var everInstalledOnProfile: Boolean = false

    internal fun hasEverInstalled(): Boolean = everInstalledOnProfile

    fun setEnabled(enabled: Boolean) {
        setEnabled(enabled = enabled, everInstalled = true)
    }

    /**
     * Applies Force Dark state while avoiding the cold-start `webExtensionController.list()` IPC
     * when the feature is disabled and has never been installed on this profile.
     */
    fun setEnabled(
        enabled: Boolean,
        everInstalled: Boolean,
    ) {
        latestEnabled = enabled
        if (enabled || everInstalled) {
            everInstalledOnProfile = true
        }
        if (!enabled && !everInstalled) {
            cachedHandle?.let { handle ->
                runOnMainThread { applyState(handle, false) }
            }
            return
        }
        runOnMainThread {
            val existing = cachedHandle
            if (existing != null) {
                applyState(existing, latestEnabled)
                return@runOnMainThread
            }
            if (requestInFlight) return@runOnMainThread
            if (enabled) {
                requestInFlight = true
                transport.ensureBuiltIn { handle ->
                    requestInFlight = false
                    if (handle != null) {
                        cachedHandle = handle
                        everInstalledOnProfile = true
                        applyState(handle, latestEnabled)
                    }
                }
            } else {
                // Avoid installing Dark Reader on cold start when Force Dark Theme is off,
                // while still disabling any extension left active from a prior session.
                requestInFlight = true
                transport.findInstalled { handle ->
                    requestInFlight = false
                    if (handle != null) {
                        cachedHandle = handle
                        everInstalledOnProfile = true
                        applyState(handle, latestEnabled)
                    } else if (latestEnabled) {
                        setEnabled(true)
                    }
                }
            }
        }
    }

    fun applyInitialConfig(
        forceDarkEnabled: Boolean,
        forceDarkEverInstalled: Boolean,
    ) = setEnabled(enabled = forceDarkEnabled, everInstalled = forceDarkEverInstalled)

    private fun applyState(handle: ForceDarkExtensionHandle, enabled: Boolean) {
        if (enabled) {
            if (!handle.isAllowedInPrivateBrowsing) {
                transport.allowInPrivateBrowsing(handle)
            }
            if (!handle.isEnabled) {
                transport.enable(handle)
            }
        } else if (handle.isEnabled) {
            transport.disable(handle)
        }
    }

    internal companion object {
        const val DARK_READER_LOCATION = "resource://android/assets/darkreader/"
        const val DARK_READER_EXTENSION_ID = "addon@darkreader.org"
    }
}

private class GeckoWebExtensionForceDarkHandle(
    val extension: WebExtension,
) : ForceDarkExtensionHandle {
    override val isEnabled: Boolean
        get() = extension.metaData.enabled

    override val isAllowedInPrivateBrowsing: Boolean
        get() = extension.metaData.allowedInPrivateBrowsing
}

private class GeckoWebExtensionForceDarkTransport(
    private val runtime: Lazy<GeckoRuntime>,
) : ForceDarkExtensionTransport {
    override fun ensureBuiltIn(onResult: (ForceDarkExtensionHandle?) -> Unit) {
        runtime.get().webExtensionController
            .ensureBuiltIn(
                GeckoForceDarkExtensionBridge.DARK_READER_LOCATION,
                GeckoForceDarkExtensionBridge.DARK_READER_EXTENSION_ID,
            )
            .accept(
                { ext -> onResult(ext?.let(::GeckoWebExtensionForceDarkHandle)) },
                { _ -> onResult(null) },
            )
    }

    override fun findInstalled(onResult: (ForceDarkExtensionHandle?) -> Unit) {
        runtime.get().webExtensionController
            .list()
            .accept(
                { extensions ->
                    val found = extensions
                        ?.firstOrNull { it.id == GeckoForceDarkExtensionBridge.DARK_READER_EXTENSION_ID }
                        ?.let(::GeckoWebExtensionForceDarkHandle)
                    onResult(found)
                },
                { _ -> onResult(null) },
            )
    }

    override fun enable(handle: ForceDarkExtensionHandle) {
        val ext = (handle as? GeckoWebExtensionForceDarkHandle)?.extension ?: return
        runtime.get().webExtensionController.enable(ext, WebExtensionController.EnableSource.USER)
    }

    override fun disable(handle: ForceDarkExtensionHandle) {
        val ext = (handle as? GeckoWebExtensionForceDarkHandle)?.extension ?: return
        runtime.get().webExtensionController.disable(ext, WebExtensionController.EnableSource.USER)
    }

    override fun allowInPrivateBrowsing(handle: ForceDarkExtensionHandle) {
        val ext = (handle as? GeckoWebExtensionForceDarkHandle)?.extension ?: return
        runtime.get().webExtensionController.setAllowedInPrivateBrowsing(ext, true)
    }
}
