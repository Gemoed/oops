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
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
internal class GeckoBrowserController @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val runtime: Lazy<GeckoRuntime>,
    @ApplicationScope private val appScope: CoroutineScope,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
    private val downloadHandoffHandler: DownloadHandoffHandler,
) : BrowserController {

    private val _sessionState = MutableStateFlow(BrowserSessionState())
    override val sessionState: StateFlow<BrowserSessionState> = _sessionState.asStateFlow()

    private val interactionQueue = InteractionQueue()
    override val interactionRequest: StateFlow<BrowserInteractionRequest?> = interactionQueue.current

    private val _externalUriEvents = MutableSharedFlow<BrowserExternalUriEvent>(extraBufferCapacity = 16)
    override val externalUriEvents: Flow<BrowserExternalUriEvent> = _externalUriEvents.asSharedFlow()

    private val _userMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val userMessages: Flow<String> = _userMessages.asSharedFlow()

    private val sessionPermissionStore = SessionPermissionStore()

    @Volatile
    private var geckoSession: GeckoSession? = null

    @Volatile
    internal var isInitialLoad: Boolean = true

    @Volatile
    internal var pageLoadingUrl: String? = null

    private fun ensureSession(): GeckoSession {
        val existing = geckoSession
        if (existing != null) {
            if (!existing.isOpen) {
                existing.open(runtime.get())
            }
            return existing
        }
        return synchronized(this) {
            geckoSession ?: GeckoSession().also { created ->
                attachDelegates(created)
                created.open(runtime.get())
                geckoSession = created
            }
        }
    }

    private fun attachDelegates(session: GeckoSession) {
        session.navigationDelegate = LoreNavigationDelegate(
            controller = this,
            sessionState = _sessionState,
            externalUriEvents = _externalUriEvents,
        )
        session.progressDelegate = LoreProgressDelegate(
            controller = this,
            sessionState = _sessionState,
        )
        session.contentDelegate = LoreContentDelegate(
            sessionState = _sessionState,
            appScope = appScope,
            interactionQueue = interactionQueue,
            downloadHandoffHandler = downloadHandoffHandler,
            userMessages = _userMessages,
            onReopenSession = { crashedSession, lastUrl ->
                interactionQueue.clearAll()
                crashedSession.open(runtime.get())
                if (lastUrl.isNotBlank()) {
                    crashedSession.loadUri(lastUrl)
                }
            },
        )
        session.promptDelegate = LorePromptDelegate(
            appContext = appContext,
            appScope = appScope,
            ioDispatcher = ioDispatcher,
            interactionQueue = interactionQueue,
        )
        session.permissionDelegate = LorePermissionDelegate(
            appContext = appContext,
            permissionStore = sessionPermissionStore,
            interactionQueue = interactionQueue,
        )
    }

    internal fun attachView(view: LoreGeckoView) {
        val session = ensureSession()
        if (view.session !== session) {
            view.releaseSession()
            view.setSession(session)
        }
    }

    override fun loadUrl(url: String) {
        if (url.isBlank()) return
        isInitialLoad = false
        _sessionState.update { it.copy(error = null) }
        ensureSession().loadUri(url)
    }

    override fun reload() {
        val failingUrl = _sessionState.value.error?.failingUrl
        if (!failingUrl.isNullOrBlank()) {
            loadUrl(failingUrl)
            return
        }
        _sessionState.update { it.copy(error = null) }
        ensureSession().reload()
    }

    override fun stopLoading() {
        ensureSession().stop()
    }

    override fun goBack() {
        ensureSession().goBack()
    }

    override fun goForward() {
        ensureSession().goForward()
    }

    override fun exitFullscreen() {
        ensureSession().exitFullScreen()
    }

    override suspend fun processBackPressed(): Boolean {
        val session = geckoSession ?: return false
        return suspendCancellableCoroutine { continuation ->
            session.processBackPressed().accept(
                { handled ->
                    if (continuation.isActive) {
                        continuation.resume(handled == true)
                    }
                },
                {
                    if (continuation.isActive) {
                        continuation.resume(false)
                    }
                },
            )
        }
    }

    override fun dismissScriptPrompt(requestId: String) {
        interactionQueue.takeIfMatches<PendingInteraction.ScriptAlert>(requestId) { it.dismiss() }
    }

    override fun confirmScriptDialog(requestId: String, accepted: Boolean) {
        interactionQueue.takeIfMatches<PendingInteraction.ScriptConfirm>(requestId) {
            it.resolve(accepted)
        }
    }

    override fun submitScriptPrompt(requestId: String, value: String?) {
        interactionQueue.takeIfMatches<PendingInteraction.ScriptPrompt>(requestId) {
            it.resolve(value)
        }
    }

    override fun resolveFileUpload(requestId: String, uriStrings: List<String>) {
        interactionQueue.takeIfMatches<PendingInteraction.FileUpload>(requestId) {
            it.resolve(uriStrings)
        }
    }

    override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) {
        interactionQueue.takeIfMatches<PendingInteraction.OsPermission>(requestId) {
            it.resolve(grants)
        }
    }

    override fun resolveSitePermission(requestId: String, allow: Boolean) {
        interactionQueue.takeIfMatches<PendingInteraction.SitePermission>(requestId) {
            it.resolve(allow)
        }
    }

    override fun resolveDownload(requestId: String, confirmed: Boolean) {
        interactionQueue.takeIfMatches<PendingInteraction.DownloadConfirmation>(requestId) {
            it.resolve(confirmed)
        }
    }
}
