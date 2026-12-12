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
package com.common.oops.feature.browser.impl

import com.common.oops.core.browser.BrowserInteractionController
import com.common.oops.core.model.browser.BrowserInteractionRequest

/**
 * Dismisses whichever engine modal [BrowserInteractionRequest] is currently active.
 */
internal fun BrowserInteractionController.dismissActiveInteractionRequest() {
    val request = interactionRequest.value ?: return
    when (request) {
        is BrowserInteractionRequest.ScriptAlert ->
            dismissScriptPrompt(request.requestId)

        is BrowserInteractionRequest.ScriptConfirm ->
            confirmScriptDialog(request.requestId, accepted = false)

        is BrowserInteractionRequest.ScriptPrompt ->
            submitScriptPrompt(request.requestId, value = null)

        is BrowserInteractionRequest.ChoicePrompt ->
            resolveChoicePrompt(request.requestId, selectedIds = null)

        is BrowserInteractionRequest.DateTimePrompt ->
            resolveDateTimePrompt(request.requestId, value = null)

        is BrowserInteractionRequest.ColorPrompt ->
            resolveColorPrompt(request.requestId, color = null)

        is BrowserInteractionRequest.AuthPrompt ->
            resolveAuthPrompt(request.requestId, username = null, password = null)

        is BrowserInteractionRequest.FileUpload ->
            resolveFileUpload(request.requestId, uriStrings = emptyList())

        is BrowserInteractionRequest.OsPermission ->
            resolveOsPermission(request.requestId, grants = emptyMap())

        is BrowserInteractionRequest.SitePermission ->
            resolveSitePermission(request.requestId, allow = false)

        is BrowserInteractionRequest.DownloadConfirmation ->
            resolveDownload(request.requestId, confirmed = false)
    }
}
