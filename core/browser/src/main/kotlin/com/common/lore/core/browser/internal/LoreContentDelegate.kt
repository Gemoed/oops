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
import com.common.lore.core.model.browser.ContextElementType
import com.common.lore.core.model.browser.ContextMenuTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebResponse
import java.net.URI
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

internal class LoreContentDelegate(
    private val tabId: String,
    private val controller: GeckoBrowserController,
    private val appScope: CoroutineScope,
    private val interactionQueue: InteractionQueue,
    private val downloadHandoffHandler: DownloadHandoffHandler,
    private val userMessages: MutableSharedFlow<String>,
    private val onReopenSession: (tabId: String, crashedSession: GeckoSession, lastUrl: String) -> Unit,
) : GeckoSession.ContentDelegate {

    override fun onTitleChange(session: GeckoSession, title: String?) {
        val cleanTitle = title.orEmpty()
        controller.updateTabSessionState(tabId) { it.copy(title = cleanTitle) }
        val currentUrl = controller.currentUrlForTab(tabId)
        if (cleanTitle.isNotBlank() && currentUrl.isNotBlank()) {
            controller.emitVisitedPageIfNormal(tabId, currentUrl, cleanTitle)
        }
    }

    override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
        controller.updateTabSessionState(tabId) { it.copy(isFullscreen = fullScreen) }
    }

    override fun onFirstContentfulPaint(session: GeckoSession) {
        val pageUrl = controller.pageLoadingUrl(tabId)
            ?.takeIf { it.isNotBlank() }
            ?: controller.currentUrlForTab(tabId)
        if (pageUrl.isNotBlank() && pageUrl != ABOUT_BLANK) {
            controller.markFirstFramePainted(tabId)
        }
    }

    override fun onWebAppManifest(session: GeckoSession, manifest: JSONObject) {
        val iconSrc = extractManifestIconUrl(
            manifest = manifest,
            baseUrl = controller.currentUrlForTab(tabId),
        ) ?: return
        controller.updateTabRecord(tabId) { it.copy(faviconUrl = iconSrc) }
    }

    override fun onCrash(session: GeckoSession) {
        val lastUrl = controller.currentUrlForTab(tabId)
        controller.updateTabSessionState(tabId) { it.copy(isLoading = false, isFullscreen = false) }
        onReopenSession(tabId, session, lastUrl)
    }

    override fun onKill(session: GeckoSession) {
        val lastUrl = controller.currentUrlForTab(tabId)
        controller.updateTabSessionState(tabId) { it.copy(isLoading = false, isFullscreen = false) }
        onReopenSession(tabId, session, lastUrl)
    }

    override fun onCookieBannerDetected(session: GeckoSession) {
        controller.onCookieBannerDetected(tabId)
    }

    override fun onCookieBannerHandled(session: GeckoSession) {
        controller.onCookieBannerHandled(tabId)
    }

    override fun onContextMenu(
        session: GeckoSession,
        screenX: Int,
        screenY: Int,
        element: GeckoSession.ContentDelegate.ContextElement,
    ) {
        val rawLinkUrl = element.linkUri?.takeIf { it.isNotBlank() }
        val srcUrl = element.srcUri?.takeIf { it.isNotBlank() }
        if (rawLinkUrl == null && srcUrl == null) return

        val candidateUri = rawLinkUrl ?: srcUrl
        val elementType = when {
            element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO && srcUrl != null ->
                ContextElementType.VIDEO

            element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_AUDIO && srcUrl != null ->
                ContextElementType.AUDIO

            element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE && rawLinkUrl != null && srcUrl != null ->
                ContextElementType.LINKED_IMAGE

            element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE && srcUrl != null ->
                ContextElementType.IMAGE

            candidateUri != null && candidateUri.startsWith("mailto:", ignoreCase = true) ->
                ContextElementType.EMAIL

            candidateUri != null && (
                candidateUri.startsWith("tel:", ignoreCase = true) ||
                    candidateUri.startsWith("geo:", ignoreCase = true)
                ) -> return

            candidateUri != null -> ContextElementType.LINK_ONLY

            else -> return
        }
        val linkUrl = when (elementType) {
            ContextElementType.EMAIL,
            ContextElementType.LINK_ONLY,
            ContextElementType.LINKED_IMAGE,
            -> candidateUri

            ContextElementType.IMAGE,
            ContextElementType.VIDEO,
            ContextElementType.AUDIO,
            -> rawLinkUrl
        }
        val titleOrAlt = (element.title ?: element.altText)
            ?.take(MAX_CONTEXT_TEXT_LENGTH)
            ?.takeIf { it.isNotBlank() }
        val linkText = element.linkText
            ?.take(MAX_CONTEXT_TEXT_LENGTH)
            ?.takeIf { it.isNotBlank() }
        val target = ContextMenuTarget(
            requestId = UUID.randomUUID().toString(),
            tabId = tabId,
            isPrivate = controller.isTabPrivate(tabId),
            elementType = elementType,
            pageUrl = element.baseUri ?: controller.currentUrlForTab(tabId),
            linkUrl = linkUrl,
            linkText = linkText,
            srcUrl = srcUrl,
            titleOrAlt = titleOrAlt,
            screenX = screenX,
            screenY = screenY,
        )
        controller.onContextMenuRequested(target)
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
                            val result = downloadHandoffHandler.startDownload(
                                request = request,
                                response = response,
                                isPrivate = controller.isTabPrivate(tabId),
                                emitEvent = controller::emitDownloadEvent,
                            )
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

    private fun extractManifestIconUrl(manifest: JSONObject, baseUrl: String): String? {
        val icons = manifest.optJSONArray("icons") ?: return null
        for (i in 0 until icons.length()) {
            val src = icons.optJSONObject(i)?.optString("src").orEmpty().trim()
            if (src.isEmpty()) continue
            val resolved = runCatching {
                if (baseUrl.isNotBlank()) URI(baseUrl).resolve(src).toString() else src
            }.getOrNull()
            if (!resolved.isNullOrBlank()) return resolved
        }
        return null
    }

    private fun WebResponse.headerIgnoreCase(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    private companion object {
        const val ABOUT_BLANK = "about:blank"
        const val MAX_CONTEXT_TEXT_LENGTH = 2500
    }
}
