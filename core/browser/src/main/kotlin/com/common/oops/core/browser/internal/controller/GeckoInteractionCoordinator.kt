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
package com.common.oops.core.browser.internal.controller

import com.common.oops.core.browser.BrowserInteractionController
import com.common.oops.core.browser.internal.downloads.DownloadHandoffHandler
import com.common.oops.core.browser.internal.state.PendingInteraction
import com.common.oops.core.browser.internal.state.TabScopedInteractionQueue
import com.common.oops.core.model.browser.BrowserDownloadEvent
import com.common.oops.core.model.browser.BrowserExternalUriEvent
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.model.browser.ContextMenuTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Direct [BrowserInteractionController] coordinator handling web prompts, OS/site permissions,
 * downloads, context menus, and external URI dispatches without facade pass-throughs.
 */
internal class GeckoInteractionCoordinator(
    private val stateHolder: GeckoTabStateHolder,
    private val interactionQueue: TabScopedInteractionQueue,
    private val downloadHandoffHandler: DownloadHandoffHandler,
) : BrowserInteractionController {

    override val interactionRequest: StateFlow<BrowserInteractionRequest?> = interactionQueue.current
    override val contextMenuRequest: StateFlow<ContextMenuTarget?> =
        stateHolder.contextMenuRequestFlow.asStateFlow()
    override val externalUriEvents: Flow<BrowserExternalUriEvent> =
        stateHolder.externalUriEventsFlow.asSharedFlow()
    override val userMessages: Flow<String> = stateHolder.userMessagesFlow.asSharedFlow()

    override fun dismissContextMenu() {
        stateHolder.contextMenuRequestFlow.value = null
    }

    override fun startDownloadFromUrl(url: String, fileName: String?, isPrivate: Boolean) {
        if (url.isNotBlank()) {
            downloadHandoffHandler.enqueueDirectUrl(url, fileName, isPrivate, ::emitDownloadEvent)
        }
    }

    internal fun emitDownloadEvent(event: BrowserDownloadEvent) = downloadHandoffHandler.emit(event)

    override fun dismissScriptPrompt(requestId: String) = interactionQueue.takeIfMatches<PendingInteraction.ScriptAlert>(requestId) { it.dismiss() }

    override fun confirmScriptDialog(requestId: String, accepted: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.ScriptConfirm>(requestId) { it.resolve(accepted) }

    override fun submitScriptPrompt(requestId: String, value: String?) = interactionQueue.takeIfMatches<PendingInteraction.ScriptPrompt>(requestId) { it.resolve(value) }

    override fun resolveChoicePrompt(requestId: String, selectedIds: List<String>?) = interactionQueue.takeIfMatches<PendingInteraction.ChoicePrompt>(requestId) { it.resolve(selectedIds) }

    override fun resolveDateTimePrompt(requestId: String, value: String?) = interactionQueue.takeIfMatches<PendingInteraction.DateTimePrompt>(requestId) { it.resolve(value) }

    override fun resolveColorPrompt(requestId: String, color: String?) = interactionQueue.takeIfMatches<PendingInteraction.ColorPrompt>(requestId) { it.resolve(color) }

    override fun resolveAuthPrompt(requestId: String, username: String?, password: String?) = interactionQueue.takeIfMatches<PendingInteraction.AuthPrompt>(requestId) {
        it.resolve(username, password)
    }

    override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = interactionQueue.takeIfMatches<PendingInteraction.FileUpload>(requestId) { it.resolve(uriStrings) }

    override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = interactionQueue.takeIfMatches<PendingInteraction.OsPermission>(requestId) { it.resolve(grants) }

    override fun resolveSitePermission(requestId: String, allow: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.SitePermission>(requestId) { it.resolve(allow) }

    override fun resolveDownload(requestId: String, confirmed: Boolean) = interactionQueue.takeIfMatches<PendingInteraction.DownloadConfirmation>(requestId) { it.resolve(confirmed) }
}
