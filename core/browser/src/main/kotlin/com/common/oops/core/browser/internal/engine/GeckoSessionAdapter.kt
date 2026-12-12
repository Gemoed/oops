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

import dagger.Lazy
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings

internal class GeckoSessionAdapter(
    val session: GeckoSession,
    private val runtime: Lazy<GeckoRuntime>,
) : EngineSessionAdapter {

    override val isOpen: Boolean
        get() = session.isOpen

    override val isPrivate: Boolean
        get() = session.settings.usePrivateMode

    override val finder: EngineFinderAdapter by lazy(LazyThreadSafetyMode.NONE) {
        GeckoFinderAdapter(session)
    }

    override fun open() {
        if (!session.isOpen) {
            session.open(runtime.get())
        }
    }

    override fun close() {
        if (session.isOpen) {
            session.close()
        }
    }

    override fun loadUri(uri: String) {
        session.loadUri(uri)
    }

    override fun reload() {
        session.reload()
    }

    override fun stop() {
        session.stop()
    }

    override fun goBack() {
        session.goBack()
    }

    override fun goForward() {
        session.goForward()
    }

    override fun exitFullScreen() {
        session.exitFullScreen()
    }

    override fun restoreState(serializedState: String): Boolean {
        val parsed = GeckoSession.SessionState.fromString(serializedState) ?: return false
        session.restoreState(parsed)
        return true
    }

    override fun flushSessionState() {
        if (session.isOpen) {
            session.flushSessionState()
        }
    }

    override fun setPriorityHint(priority: EngineSessionAdapter.Priority) {
        val hint = when (priority) {
            EngineSessionAdapter.Priority.HIGH -> GeckoSession.PRIORITY_HIGH
            EngineSessionAdapter.Priority.DEFAULT -> GeckoSession.PRIORITY_DEFAULT
        }
        session.setPriorityHint(hint)
    }

    override fun containsFormData(onResult: (Boolean) -> Unit) {
        session.containsFormData().accept(
            { hasData -> onResult(hasData == true) },
            { onResult(false) },
        )
    }

    override fun setDesktopMode(enabled: Boolean) {
        session.settings.userAgentMode = if (enabled) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        session.settings.viewportMode = if (enabled) {
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }
    }

    override fun setTabActive(active: Boolean) {
        runtime.get().webExtensionController.setTabActive(session, active)
    }

    override fun setTrackingProtectionEnabled(enabled: Boolean) {
        session.settings.useTrackingProtection = enabled
    }

    override fun rawSessionOrNull(): GeckoSession = session
}
