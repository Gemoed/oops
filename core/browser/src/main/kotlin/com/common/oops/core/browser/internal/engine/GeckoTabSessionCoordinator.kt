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

    fun prepareSpeculativeSession(
        isPrivate: Boolean,
        speculativeUrl: String? = null,
    ) {
        val token = speculativeSessionHolder.nextPrepareToken()
        runOnMainThread {
            speculativeSessionHolder.prepare(
                isPrivate = isPrivate,
                isDesktopMode = false,
                expectedToken = token,
            )
            if (!isPrivate && !speculativeUrl.isNullOrBlank()) {
                speculativeConnect(speculativeUrl)
            }
        }
    }

    fun clearSpeculativeSession() {
        speculativeSessionHolder.clear()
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
