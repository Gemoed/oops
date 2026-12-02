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
package com.common.lore.core.browser.internal.extensions

import android.content.Context
import android.view.View
import com.common.lore.core.browser.ExtensionSurfaceHost
import com.common.lore.core.browser.internal.DownloadHandoffHandler
import com.common.lore.core.browser.internal.DownloadUtils
import com.common.lore.core.browser.internal.InteractionQueue
import com.common.lore.core.browser.internal.LoreGeckoView
import com.common.lore.core.browser.internal.LorePermissionDelegate
import com.common.lore.core.browser.internal.LorePromptDelegate
import com.common.lore.core.browser.internal.PendingInteraction
import com.common.lore.core.browser.internal.SessionPermissionStore
import com.common.lore.core.model.browser.BrowserInteractionRequest
import dagger.Lazy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebResponse
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

internal class ExtensionSurfaceHostImpl(
    private val appContext: Context,
    private val runtime: Lazy<GeckoRuntime>,
    private val appScope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val downloadHandoffHandler: DownloadHandoffHandler,
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val onPopupSessionRequested: (extensionId: String) -> GeckoSession? = { null },
    private val onCloseRequested: (extensionId: String) -> Unit = {},
) : ExtensionSurfaceHost {

    private val interactionQueue = InteractionQueue()
    private val permissionStore = SessionPermissionStore()

    private val _canGoBack = MutableStateFlow(false)
    override val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    override val interactionRequest: StateFlow<BrowserInteractionRequest?> = interactionQueue.current

    private var activeSession: GeckoSession? = null
    private var activeExtensionId: String? = null
    private var loadedOptionsUrl: String? = null

    override fun createView(context: Context): View = LoreGeckoView(context)

    override fun attachPopupSession(view: View, extensionId: String) {
        val geckoView = view as? LoreGeckoView ?: return
        runOnMainThread {
            val session = if (activeExtensionId == extensionId && activeSession != null) {
                activeSession
            } else {
                closeActiveSession()
                onPopupSessionRequested(extensionId)?.also { newSession ->
                    activeExtensionId = extensionId
                    activeSession = newSession
                    configureSessionDelegates(newSession, extensionId)
                    if (!newSession.isOpen) {
                        newSession.open(runtime.get())
                    }
                }
            }
            if (session != null && geckoView.session !== session) {
                geckoView.releaseSession()
                geckoView.setSession(session)
            }
        }
    }

    override fun loadOptionsUrl(view: View, extensionId: String, url: String) {
        val geckoView = view as? LoreGeckoView ?: return
        runOnMainThread {
            val needsNew = activeExtensionId != extensionId || activeSession == null || loadedOptionsUrl != url
            val session = if (!needsNew) {
                activeSession!!
            } else {
                closeActiveSession()
                GeckoSession(
                    GeckoSessionSettings.Builder()
                        .usePrivateMode(false)
                        .build(),
                ).also { created ->
                    activeExtensionId = extensionId
                    loadedOptionsUrl = url
                    activeSession = created
                    configureSessionDelegates(created, extensionId)
                    created.open(runtime.get())
                    created.loadUri(url)
                }
            }
            if (geckoView.session !== session) {
                geckoView.releaseSession()
                geckoView.setSession(session)
            }
        }
    }

    override fun releaseView(view: View) {
        (view as? LoreGeckoView)?.releaseSession()
        runOnMainThread {
            closeActiveSession()
        }
    }

    override fun goBack() {
        runOnMainThread {
            activeSession?.goBack()
        }
    }

    fun closeSessionForExtension(extensionId: String) {
        runOnMainThread {
            if (activeExtensionId == extensionId) {
                closeActiveSession()
            }
        }
    }

    private fun closeActiveSession() {
        interactionQueue.clearAll()
        _canGoBack.value = false
        activeSession?.let { session ->
            if (session.isOpen) {
                session.close()
            }
        }
        activeSession = null
        activeExtensionId = null
        loadedOptionsUrl = null
    }

    private fun configureSessionDelegates(session: GeckoSession, extensionId: String) {
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                _canGoBack.value = canGoBack
            }
        }
        session.promptDelegate = LorePromptDelegate(
            appContext = appContext,
            appScope = appScope,
            ioDispatcher = ioDispatcher,
            interactionQueue = interactionQueue,
        )
        session.permissionDelegate = LorePermissionDelegate(
            appContext = appContext,
            permissionStore = permissionStore,
            interactionQueue = interactionQueue,
        )
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onCloseRequest(session: GeckoSession) {
                onCloseRequested(extensionId)
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val rawContentType = response.headerIgnoreCase("Content-Type")?.trim()
                val mimeType = DownloadUtils.sanitizeMimeType(rawContentType)
                val contentLength = response.headerIgnoreCase("Content-Length")?.trim()?.toLongOrNull()
                val contentDisposition = response.headerIgnoreCase("Content-Disposition")?.trim()
                val fileName = DownloadUtils.extractFileNameFromUrl(
                    contentDisposition = contentDisposition,
                    url = response.uri,
                    mimeType = mimeType,
                )
                val request = BrowserInteractionRequest.DownloadConfirmation(
                    requestId = UUID.randomUUID().toString(),
                    fileName = fileName,
                    url = response.uri,
                    mimeType = mimeType,
                    contentLengthBytes = contentLength,
                )
                val resolved = AtomicBoolean(false)
                interactionQueue.enqueue(
                    PendingInteraction.DownloadConfirmation(
                        request = request,
                        onResolve = { confirmed ->
                            if (!resolved.compareAndSet(false, true)) return@DownloadConfirmation
                            appScope.launch {
                                if (confirmed) {
                                    downloadHandoffHandler.startDownload(request, response)
                                } else {
                                    downloadHandoffHandler.discardDownload(response)
                                }
                            }
                        },
                    ),
                )
            }
        }
    }

    private fun WebResponse.headerIgnoreCase(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    override fun dismissScriptPrompt(requestId: String) = interactionQueue.takeIfMatches<PendingInteraction.ScriptAlert>(requestId) { it.dismiss() }

    override fun confirmScriptDialog(requestId: String, accepted: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.ScriptConfirm>(requestId) { it.resolve(accepted) }

    override fun submitScriptPrompt(requestId: String, value: String?) = interactionQueue.takeIfMatches<PendingInteraction.ScriptPrompt>(requestId) { it.resolve(value) }

    override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = interactionQueue.takeIfMatches<PendingInteraction.FileUpload>(requestId) { it.resolve(uriStrings) }

    override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = interactionQueue.takeIfMatches<PendingInteraction.OsPermission>(requestId) { it.resolve(grants) }

    override fun resolveSitePermission(requestId: String, allow: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.SitePermission>(requestId) { it.resolve(allow) }

    override fun resolveDownload(requestId: String, confirmed: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.DownloadConfirmation>(requestId) { it.resolve(confirmed) }
}
