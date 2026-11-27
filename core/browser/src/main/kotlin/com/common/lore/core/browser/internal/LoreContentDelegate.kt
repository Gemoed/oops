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

import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebResponse
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

internal class LoreContentDelegate(
    private val sessionState: MutableStateFlow<BrowserSessionState>,
    private val appScope: CoroutineScope,
    private val interactionQueue: InteractionQueue,
    private val downloadHandoffHandler: DownloadHandoffHandler,
    private val userMessages: MutableSharedFlow<String>,
    private val onReopenSession: (GeckoSession, lastUrl: String) -> Unit,
) : GeckoSession.ContentDelegate {

    override fun onTitleChange(session: GeckoSession, title: String?) {
        sessionState.update { it.copy(title = title.orEmpty()) }
    }

    override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
        sessionState.update { it.copy(isFullscreen = fullScreen) }
    }

    override fun onCrash(session: GeckoSession) {
        val lastUrl = sessionState.value.currentUrl
        sessionState.update { it.copy(isLoading = false, isFullscreen = false) }
        onReopenSession(session, lastUrl)
    }

    override fun onKill(session: GeckoSession) {
        val lastUrl = sessionState.value.currentUrl
        sessionState.update { it.copy(isLoading = false, isFullscreen = false) }
        onReopenSession(session, lastUrl)
    }

    override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
        val rawContentType = response.headerIgnoreCase("Content-Type")?.trim()
        val mimeType = DownloadUtils.sanitizeMimeType(rawContentType)
        val contentLength = response.headerIgnoreCase("Content-Length")?.trim()?.toLongOrNull()
        val contentDisposition = response.headerIgnoreCase("Content-Disposition")?.trim()
        val fileName = DownloadUtils.extractFileNameFromUrl(
            contentDisposition = contentDisposition,
            url = response.uri,
            mimeType = mimeType,
        )

        val request = BrowserInteractionRequest.DownloadConfirmation(
            requestId = UUID.randomUUID().toString(),
            fileName = fileName,
            url = response.uri,
            mimeType = mimeType,
            contentLengthBytes = contentLength,
        )
        val resolved = AtomicBoolean(false)

        interactionQueue.enqueue(
            PendingInteraction.DownloadConfirmation(
                request = request,
                onResolve = { confirmed ->
                    if (!resolved.compareAndSet(false, true)) return@DownloadConfirmation
                    appScope.launch {
                        if (confirmed) {
                            val result = downloadHandoffHandler.startDownload(request, response)
                            val message = result.getOrElse { "Download failed" }
                            userMessages.tryEmit(message)
                        } else {
                            downloadHandoffHandler.discardDownload(response)
                        }
                    }
                },
            ),
        )
    }

    private fun WebResponse.headerIgnoreCase(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
}
