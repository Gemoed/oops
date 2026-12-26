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
package com.common.oops.core.browser.internal.delegates

import android.os.Trace
import com.common.oops.core.browser.internal.controller.GeckoBrowserController
import com.common.oops.core.browser.internal.downloads.DownloadHandoffHandler
import com.common.oops.core.browser.internal.downloads.DownloadUtils
import com.common.oops.core.browser.internal.security.SessionPermissionStore
import com.common.oops.core.browser.internal.state.PendingInteraction
import com.common.oops.core.browser.internal.state.TabScopedInteractionQueue
import com.common.oops.core.model.browser.BrowserInteractionRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebResponse
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

internal class OopsContentDelegate(
    private val tabId: String,
    private val controller: GeckoBrowserController,
    private val appScope: CoroutineScope,
    private val interactionQueue: TabScopedInteractionQueue,
    private val downloadHandoffHandler: DownloadHandoffHandler,
    private val userMessages: MutableSharedFlow<String>,
    private val onSessionCrashed: (tabId: String) -> Unit,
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
        Trace.beginSection("Oops:first_visible_content")
        try {
            val pageUrl = controller.pageLoadingUrl(tabId)
                ?.takeIf { it.isNotBlank() }
                ?: controller.currentUrlForTab(tabId)
            if (pageUrl.isNotBlank() && pageUrl != ABOUT_BLANK) {
                controller.markFirstFramePainted(tabId)
            }
        } finally {
            Trace.endSection()
        }
    }

    override fun onWebAppManifest(session: GeckoSession, manifest: JSONObject) {
        val currentUrl = controller.currentUrlForTab(tabId)
        val iconSrc = ContextElementMapper.extractManifestIconUrl(
            manifest = manifest,
            baseUrl = currentUrl,
        ) ?: return
        val defaultFavicon = OopsNavigationDelegate.deriveDefaultFaviconUrl(currentUrl)
        controller.updateTabRecord(tabId) { record ->
            val currentFavicon = record.faviconUrl
            if (currentFavicon.isNullOrBlank() || currentFavicon == defaultFavicon) {
                record.copy(faviconUrl = iconSrc)
            } else {
                record
            }
        }
    }

    override fun onCrash(session: GeckoSession) {
        controller.updateTabSessionState(tabId) { it.copy(isLoading = false, isFullscreen = false, isCrashed = true) }
        onSessionCrashed(tabId)
    }

    override fun onKill(session: GeckoSession) {
        controller.updateTabSessionState(tabId) { it.copy(isLoading = false, isFullscreen = false, isCrashed = true) }
        onSessionCrashed(tabId)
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
        val target = ContextElementMapper.toContextMenuTargetOrNull(
            tabId = tabId,
            isPrivate = controller.isTabPrivate(tabId),
            currentUrl = controller.currentUrlForTab(tabId),
            element = element,
            screenX = screenX,
            screenY = screenY,
        ) ?: return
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

        val currentOrigin = SessionPermissionStore.extractOrigin(controller.currentUrlForTab(tabId))
        interactionQueue.enqueue(
            interaction = PendingInteraction.DownloadConfirmation(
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
            tabId = tabId,
            origin = currentOrigin,
            cleanup = {
                if (resolved.compareAndSet(false, true)) {
                    runCatching { response.body?.close() }
                }
            },
        )
    }

    private fun WebResponse.headerIgnoreCase(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    private companion object {
        const val ABOUT_BLANK = "about:blank"
    }
}
