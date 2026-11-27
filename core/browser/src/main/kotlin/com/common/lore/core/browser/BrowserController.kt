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

import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Public engine-agnostic contract for controlling the active single-session browser.
 */
interface BrowserController {
    val sessionState: StateFlow<BrowserSessionState>
    val interactionRequest: StateFlow<BrowserInteractionRequest?>
    val externalUriEvents: Flow<BrowserExternalUriEvent>
    val userMessages: Flow<String>

    fun loadUrl(url: String)
    fun reload()
    fun stopLoading()
    fun goBack()
    fun goForward()
    fun exitFullscreen()

    /**
     * Asks the underlying engine session whether the webpage consumes back navigation.
     */
    suspend fun processBackPressed(): Boolean

    fun dismissScriptPrompt(requestId: String)
    fun confirmScriptDialog(requestId: String, accepted: Boolean)
    fun submitScriptPrompt(requestId: String, value: String?)
    fun resolveFileUpload(requestId: String, uriStrings: List<String>)
    fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>)
    fun resolveSitePermission(requestId: String, allow: Boolean)
    fun resolveDownload(requestId: String, confirmed: Boolean)
}
