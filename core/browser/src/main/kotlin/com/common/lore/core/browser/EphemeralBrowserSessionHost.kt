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
package com.common.lore.core.browser

import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import kotlinx.coroutines.flow.StateFlow

/**
 * Lightweight, single-session browser host for isolated ephemeral previews (such as the
 * onboarding `!bangs` demo) that must not pollute user tabs, history, or persisted snapshots.
 */
interface EphemeralBrowserSessionHost {
    val surfaceHost: BrowserSurfaceHost
    val navigationState: StateFlow<ActiveTabNavigationState>
    val progressState: StateFlow<ActiveTabProgressState>

    fun loadUrl(url: String)
    fun reload()
    fun goBack()
    fun close()
}
