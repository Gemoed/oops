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
package com.common.oops.core.browser.internal.engine

import android.content.Context
import android.view.View
import com.common.oops.core.browser.BrowserSurfaceHost
import com.common.oops.core.browser.internal.view.OopsGeckoView
import com.common.oops.core.model.browser.SpeculativeIntent
import dagger.Lazy
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import java.lang.ref.WeakReference

internal class GeckoTabSessionCoordinator(
    private val runtime: Lazy<GeckoRuntime>,
    private val speculativeSessionHolder: SpeculativeSessionHolder<GeckoSession>,
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val getSession: (String) -> GeckoSession?,
    private val speculativeConnect: (String) -> Unit = {},
    private val speculativeConnectIntent: ((SpeculativeIntent, Boolean, Boolean) -> Boolean)? = null,
) : BrowserSurfaceHost {

    @Volatile
    private var attachedViewRef: WeakReference<OopsGeckoView>? = null

    override fun createView(context: Context): View = OopsGeckoView(context)

    override fun applyFirstPaintCover(view: View, colorArgb: Int) {
        (view as? OopsGeckoView)?.applyFirstPaintCover(colorArgb)
    }

    override fun releaseView(view: View) {
        val geckoView = view as? OopsGeckoView ?: return
        if (attachedViewRef?.get() === geckoView) {
            geckoView.releaseSession()
            attachedViewRef = null
        }
    }

    override fun setCornerRadiusPx(view: View, radiusPx: Float) {
        (view as? OopsGeckoView)?.setCornerRadiusPx(radiusPx)
    }

    override fun setDynamicToolbarMaxHeightPx(view: View, heightPx: Int) {
        (view as? OopsGeckoView)?.updateDynamicToolbarMaxHeight(heightPx)
    }

    override fun setVerticalClippingPx(view: View, clippingPx: Int) {
        (view as? OopsGeckoView)?.updateVerticalClipping(clippingPx)
    }

    override fun attachView(view: View, selectedTabId: String?) {
        val geckoView = view as? OopsGeckoView ?: return
        attachedViewRef = WeakReference(geckoView)

        if (selectedTabId == null) {
            if (geckoView.session != null) {
                geckoView.releaseSession()
            }
            return
        }
        val session = getSession(selectedTabId)
        if (session == null) {
            if (geckoView.session != null) {
                geckoView.releaseSession()
            }
            return
        }
        if (geckoView.session !== session) {
            geckoView.releaseSession()
            geckoView.setSession(session)
        }
    }

    fun syncAttachedView(selectedTabId: String?) {
        val view = attachedViewRef?.get() ?: return
        runOnMainThread {
            attachView(view, selectedTabId)
        }
    }

    fun detachViewIfShowing(session: GeckoSession) {
        val view = attachedViewRef?.get() ?: return
        runOnMainThread {
            if (view.session === session) {
                view.releaseSession()
            }
        }
    }

    fun getAttachedView(): OopsGeckoView? = attachedViewRef?.get()

    fun hideSoftKeyboardIfFocused(tabId: String) {
        val view = attachedViewRef?.get() ?: return
        val session = getSession(tabId) ?: return
        if (view.session === session) {
            view.hideSoftKeyboardIfFocused()
        }
    }

    fun prepareSpeculativeSession(
        isPrivate: Boolean,
        speculativeUrl: String? = null,
    ) {
        handleSpeculativeIntent(
            intent = SpeculativeIntent.PrewarmSession(isPrivate = isPrivate, isDesktopMode = false),
            isPrivate = isPrivate,
        )
        if (!isPrivate && !speculativeUrl.isNullOrBlank()) {
            handleSpeculativeIntent(
                intent = SpeculativeIntent.SearchSuggestion(speculativeUrl),
                isPrivate = isPrivate,
            )
        }
    }

    /**
     * Routes a single typed candidate through hard private-mode rejection before preparing a
     * session or warming a connection. URL-bearing intents never run in private mode.
     */
    fun handleSpeculativeIntent(
        intent: SpeculativeIntent,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): Boolean {
        if (intent is SpeculativeIntent.PrewarmSession) {
            if (isPrivate != intent.isPrivate || isDesktopMode != intent.isDesktopMode) return false
            val token = speculativeSessionHolder.nextPrepareToken()
            runOnMainThread {
                speculativeSessionHolder.prepare(
                    isPrivate = intent.isPrivate,
                    isDesktopMode = intent.isDesktopMode,
                    expectedToken = token,
                )
            }
            return true
        }
        if (isPrivate) return false
        val url = intent.url?.trim().orEmpty()
        if (url.isEmpty() || !SpeculativeIntent.isHttpOrHttpsUrl(url)) return false
        val intentCallback = speculativeConnectIntent
        if (intentCallback != null) {
            return intentCallback.invoke(intent, isPrivate, isDesktopMode)
        }
        runOnMainThread {
            speculativeConnect(url)
        }
        return true
    }

    fun clearSpeculativeSession() {
        speculativeSessionHolder.onPolicyChanged()
    }

    fun consumeSpeculativeSession(isPrivate: Boolean, isDesktopMode: Boolean): GeckoSession? = speculativeSessionHolder.consumeIfMatches(isPrivate, isDesktopMode)

    fun closeSessionSafely(session: GeckoSession) {
        runOnMainThread {
            if (session.isOpen) {
                session.close()
            }
        }
    }
}
