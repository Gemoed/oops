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
import android.net.Uri
import android.view.View
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.browser.EphemeralBrowserSessionHost
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import dagger.Lazy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import java.lang.ref.WeakReference
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private const val EPHEMERAL_TAB_ID = "ephemeral-onboarding-demo"
private val ALLOWED_EPHEMERAL_SCHEMES = setOf("http", "https")

/**
 * GeckoView-backed [EphemeralBrowserSessionHost] managing a single isolated private [GeckoSession]
 * for transient onboarding demos without touching [GeckoBrowserController] or persisted tab state.
 */
@Singleton
internal class GeckoEphemeralBrowserSessionHost @Inject constructor(
    private val runtime: Lazy<GeckoRuntime>,
) : EphemeralBrowserSessionHost {

    private val _navigationState = MutableStateFlow(
        ActiveTabNavigationState(
            tabId = EPHEMERAL_TAB_ID,
            isPrivate = true,
        ),
    )
    override val navigationState: StateFlow<ActiveTabNavigationState> = _navigationState.asStateFlow()

    private val _progressState = MutableStateFlow(
        ActiveTabProgressState(tabId = EPHEMERAL_TAB_ID),
    )
    override val progressState: StateFlow<ActiveTabProgressState> = _progressState.asStateFlow()

    private var session: GeckoSession? = null
    private var attachedViewRef: WeakReference<LoreGeckoView>? = null

    override val surfaceHost: BrowserSurfaceHost = object : BrowserSurfaceHost {
        override fun createView(context: Context): View = LoreGeckoView(context)

        override fun applyFirstPaintCover(view: View, colorArgb: Int) {
            (view as? LoreGeckoView)?.applyFirstPaintCover(colorArgb)
        }

        override fun attachView(view: View, selectedTabId: String?) {
            val geckoView = view as? LoreGeckoView ?: return
            attachedViewRef = WeakReference(geckoView)
            val activeSession = session
            if (activeSession == null) {
                if (geckoView.session != null) {
                    geckoView.releaseSession()
                }
                return
            }
            if (geckoView.session !== activeSession) {
                geckoView.setSession(activeSession)
            }
        }

        override fun releaseView(view: View) {
            (view as? LoreGeckoView)?.releaseSession()
        }

        override fun setCornerRadiusPx(view: View, radiusPx: Float) {
            (view as? LoreGeckoView)?.setCornerRadiusPx(radiusPx)
        }

        override fun setScrollOnlyMode(view: View, scrollOnly: Boolean) {
            (view as? LoreGeckoView)?.setScrollOnlyMode(scrollOnly)
        }
    }

    override fun loadUrl(url: String) {
        if (url.isBlank()) return
        val activeSession = ensureSession()
        _navigationState.update { it.copy(url = url) }
        activeSession.loadUri(url)
    }

    override fun reload() {
        session?.reload()
    }

    override fun goBack() {
        session?.goBack()
    }

    override fun close() {
        attachedViewRef?.get()?.let { view ->
            if (view.session != null) {
                view.releaseSession()
            }
        }
        attachedViewRef = null
        session?.close()
        session = null
        _navigationState.value = ActiveTabNavigationState(
            tabId = EPHEMERAL_TAB_ID,
            isPrivate = true,
        )
        _progressState.value = ActiveTabProgressState(tabId = EPHEMERAL_TAB_ID)
    }

    private fun ensureSession(): GeckoSession {
        session?.let { existing ->
            attachToCurrentView(existing)
            return existing
        }

        val created = GeckoSession(
            GeckoSessionSettings.Builder()
                .usePrivateMode(true)
                .build(),
        ).apply {
            navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onLocationChange(
                    session: GeckoSession,
                    url: String?,
                    perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                    hasUserGesture: Boolean,
                ) {
                    val resolved = url ?: return
                    _navigationState.update { it.copy(url = resolved) }
                }

                override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                    _navigationState.update { it.copy(canGoBack = canGoBack) }
                }

                override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                    _navigationState.update { it.copy(canGoForward = canGoForward) }
                }

                override fun onLoadRequest(
                    session: GeckoSession,
                    request: GeckoSession.NavigationDelegate.LoadRequest,
                ): GeckoResult<AllowOrDeny> {
                    val scheme = Uri.parse(request.uri).scheme?.lowercase(Locale.ROOT)
                    val isAllowedScheme = scheme in ALLOWED_EPHEMERAL_SCHEMES
                    val isNewWindow = request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW
                    return if (!isAllowedScheme || isNewWindow || request.hasUserGesture) {
                        GeckoResult.deny()
                    } else {
                        GeckoResult.allow()
                    }
                }

                override fun onNewSession(
                    session: GeckoSession,
                    uri: String,
                ): GeckoResult<GeckoSession> = GeckoResult.fromValue(null)
            }

            permissionDelegate = object : GeckoSession.PermissionDelegate {
                override fun onAndroidPermissionsRequest(
                    session: GeckoSession,
                    permissions: Array<out String>?,
                    callback: GeckoSession.PermissionDelegate.Callback,
                ) {
                    callback.reject()
                }

                override fun onContentPermissionRequest(
                    session: GeckoSession,
                    perm: GeckoSession.PermissionDelegate.ContentPermission,
                ): GeckoResult<Int> = GeckoResult.fromValue(
                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY,
                )

                override fun onMediaPermissionRequest(
                    session: GeckoSession,
                    uri: String,
                    video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                    audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                    callback: GeckoSession.PermissionDelegate.MediaCallback,
                ) {
                    callback.reject()
                }
            }

            promptDelegate = object : GeckoSession.PromptDelegate {
                override fun onAlertPrompt(
                    session: GeckoSession,
                    prompt: GeckoSession.PromptDelegate.AlertPrompt,
                ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> = GeckoResult.fromValue(prompt.dismiss())

                override fun onButtonPrompt(
                    session: GeckoSession,
                    prompt: GeckoSession.PromptDelegate.ButtonPrompt,
                ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> = GeckoResult.fromValue(prompt.dismiss())

                override fun onTextPrompt(
                    session: GeckoSession,
                    prompt: GeckoSession.PromptDelegate.TextPrompt,
                ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> = GeckoResult.fromValue(prompt.dismiss())

                override fun onFilePrompt(
                    session: GeckoSession,
                    prompt: GeckoSession.PromptDelegate.FilePrompt,
                ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> = GeckoResult.fromValue(prompt.dismiss())

                override fun onChoicePrompt(
                    session: GeckoSession,
                    prompt: GeckoSession.PromptDelegate.ChoicePrompt,
                ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> = GeckoResult.fromValue(prompt.dismiss())

                override fun onAuthPrompt(
                    session: GeckoSession,
                    prompt: GeckoSession.PromptDelegate.AuthPrompt,
                ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> = GeckoResult.fromValue(prompt.dismiss())

                override fun onPopupPrompt(
                    session: GeckoSession,
                    prompt: GeckoSession.PromptDelegate.PopupPrompt,
                ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> = GeckoResult.fromValue(prompt.dismiss())
            }

            progressDelegate = object : GeckoSession.ProgressDelegate {
                override fun onPageStart(session: GeckoSession, url: String) {
                    _navigationState.update { it.copy(url = url) }
                    _progressState.update {
                        it.copy(
                            isLoading = true,
                            progress = 10,
                            hasPaintedFirstFrame = false,
                        )
                    }
                }

                override fun onProgressChange(session: GeckoSession, progress: Int) {
                    _progressState.update { it.copy(progress = progress.coerceIn(0, 100)) }
                }

                override fun onPageStop(session: GeckoSession, success: Boolean) {
                    _progressState.update {
                        it.copy(
                            isLoading = false,
                            progress = if (success) 100 else 0,
                        )
                    }
                }

                override fun onSecurityChange(
                    session: GeckoSession,
                    securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
                ) {
                    _navigationState.update { it.copy(isSecure = securityInfo.isSecure) }
                }
            }

            contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onTitleChange(session: GeckoSession, title: String?) {
                    _navigationState.update { it.copy(title = title.orEmpty()) }
                }

                override fun onFirstContentfulPaint(session: GeckoSession) {
                    _progressState.update {
                        it.copy(
                            hasPaintedFirstFrame = true,
                            pagePaintSequence = it.pagePaintSequence + 1,
                        )
                    }
                }
            }
        }

        created.open(runtime.get())
        session = created
        attachToCurrentView(created)
        return created
    }

    private fun attachToCurrentView(activeSession: GeckoSession) {
        val view = attachedViewRef?.get() ?: return
        if (view.session !== activeSession) {
            view.setSession(activeSession)
        }
    }
}
