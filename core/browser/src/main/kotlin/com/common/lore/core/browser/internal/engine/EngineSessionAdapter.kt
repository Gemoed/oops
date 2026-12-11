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
package com.common.lore.core.browser.internal.engine

import org.mozilla.geckoview.GeckoSession

/**
 * Gateway wrapping [GeckoSession] operations so lifecycle, navigation, and suspension logic can
 * be unit tested deterministically on the JVM without native Gecko `.so` binaries.
 */
internal interface EngineSessionAdapter {
    enum class Priority {
        HIGH,
        DEFAULT,
    }

    val isOpen: Boolean
    val isPrivate: Boolean
    val finder: EngineFinderAdapter

    fun open()

    fun close()

    fun loadUri(uri: String)

    fun reload()

    fun stop()

    fun goBack()

    fun goForward()

    fun exitFullScreen()

    fun restoreState(serializedState: String): Boolean

    fun flushSessionState()

    fun setPriorityHint(priority: Priority)

    fun containsFormData(onResult: (Boolean) -> Unit)

    fun setDesktopMode(enabled: Boolean)

    fun setTabActive(active: Boolean)

    fun setTrackingProtectionEnabled(enabled: Boolean)

    fun rawSessionOrNull(): GeckoSession?
}
