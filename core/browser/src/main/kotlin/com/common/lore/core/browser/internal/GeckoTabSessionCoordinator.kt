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
import android.view.View
import com.common.lore.core.browser.BrowserSurfaceHost
import dagger.Lazy
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import java.lang.ref.WeakReference

internal class GeckoTabSessionCoordinator(
    private val runtime: Lazy<GeckoRuntime>,
    private val speculativeSessionHolder: SpeculativeSessionHolder<GeckoSession>,
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val getSession: (String) -> GeckoSession?,
    private val onInteractionClear: () -> Unit,
    private val onTopStatusBarInsetChanged: (Int) -> Unit = {},
) : BrowserSurfaceHost {

    @Volatile
    private var attachedViewRef: WeakReference<LoreGeckoView>? = null

    override fun createView(context: Context): View = LoreGeckoView(context)

    override fun applyFirstPaintCover(view: View, colorArgb: Int) {
        (view as? LoreGeckoView)?.applyFirstPaintCover(colorArgb)
    }

    override fun releaseView(view: View) {
        (view as? LoreGeckoView)?.releaseSession()
    }

    override fun setTopStatusBarInsetPx(view: View, insetPx: Int) {
        onTopStatusBarInsetChanged(insetPx.coerceAtLeast(0))
    }

    override fun setBackdropSamplingEnabled(view: View, enabled: Boolean) {
        (view as? LoreGeckoView)?.setBackdropSamplingEnabled(enabled)
    }

    override fun setDynamicToolbarMaxHeightPx(view: View, heightPx: Int) {
        (view as? LoreGeckoView)?.updateDynamicToolbarMaxHeight(heightPx)
    }

    override fun setVerticalClippingPx(view: View, clippingPx: Int) {
        (view as? LoreGeckoView)?.updateVerticalClipping(clippingPx)
    }

    override fun attachView(view: View, selectedTabId: String?) {
        val geckoView = view as? LoreGeckoView ?: return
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

    fun getAttachedView(): LoreGeckoView? = attachedViewRef?.get()

    fun prepareSpeculativeSession(isPrivate: Boolean) {
        val token = speculativeSessionHolder.nextPrepareToken()
        runOnMainThread {
            speculativeSessionHolder.prepare(
                isPrivate = isPrivate,
                isDesktopMode = false,
                expectedToken = token,
            )
        }
    }

    fun clearSpeculativeSession() {
        speculativeSessionHolder.clear()
    }

    fun consumeSpeculativeSession(isPrivate: Boolean, isDesktopMode: Boolean): GeckoSession? = speculativeSessionHolder.consumeIfMatches(isPrivate, isDesktopMode)

    fun reopenCrashedSession(
        crashedSession: GeckoSession,
        lastUrl: String,
        onAwaitingExternalOpenCleared: () -> Unit,
    ) {
        onInteractionClear()
        onAwaitingExternalOpenCleared()
        crashedSession.open(runtime.get())
        if (lastUrl.isNotBlank()) crashedSession.loadUri(lastUrl)
    }

    fun closeSessionSafely(session: GeckoSession) {
        runOnMainThread {
            if (session.isOpen) {
                session.close()
            }
        }
    }
}
