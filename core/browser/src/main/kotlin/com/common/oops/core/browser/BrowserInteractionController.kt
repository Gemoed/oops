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
package com.common.oops.core.browser

import com.common.oops.core.model.browser.BrowserExternalUriEvent
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.model.browser.ContextMenuTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Engine-agnostic contract for active-tab web prompts, permissions, downloads, context menus, and
 * external URI dispatches.
 */
interface BrowserInteractionController {
    val interactionRequest: StateFlow<BrowserInteractionRequest?>
    val contextMenuRequest: StateFlow<ContextMenuTarget?>
        get() = EmptyContextMenuFlow
    val externalUriEvents: Flow<BrowserExternalUriEvent>
    val userMessages: Flow<String>

    fun dismissScriptPrompt(requestId: String)

    fun confirmScriptDialog(requestId: String, accepted: Boolean)

    fun submitScriptPrompt(requestId: String, value: String?)

    fun resolveChoicePrompt(requestId: String, selectedIds: List<String>?) = Unit

    fun resolveDateTimePrompt(requestId: String, value: String?) = Unit

    fun resolveColorPrompt(requestId: String, color: String?) = Unit

    fun resolveAuthPrompt(requestId: String, username: String?, password: String?) = Unit

    fun resolveFileUpload(requestId: String, uriStrings: List<String>)

    fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>)

    fun resolveSitePermission(requestId: String, allow: Boolean)

    fun resolveDownload(requestId: String, confirmed: Boolean)

    fun dismissContextMenu() = Unit

    fun startDownloadFromUrl(url: String, fileName: String? = null, isPrivate: Boolean) = Unit

    private companion object {
        val EmptyContextMenuFlow = MutableStateFlow<ContextMenuTarget?>(null)
    }
}
