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

import org.mozilla.geckoview.GeckoSession

internal class LoreProgressDelegate(
    private val tabId: String,
    private val controller: GeckoBrowserController,
) : GeckoSession.ProgressDelegate {

    override fun onPageStart(session: GeckoSession, url: String) {
        controller.setPageLoadingUrl(tabId, url)
        if (shouldIgnorePageStart(url)) return

        controller.updateTabSessionState(tabId) { state ->
            state.copy(
                isLoading = true,
                progress = PROGRESS_START,
                error = null,
            )
        }
    }

    override fun onProgressChange(session: GeckoSession, progress: Int) {
        if (shouldIgnoreProgressChange(controller.pageLoadingUrl(tabId))) return

        controller.updateTabSessionState(tabId) { state ->
            state.copy(progress = progress.coerceIn(0, PROGRESS_STOP))
        }
    }

    override fun onPageStop(session: GeckoSession, success: Boolean) {
        val pageUrl = controller.pageLoadingUrl(tabId)
        val hasRealPage = !shouldIgnorePageStart(pageUrl)

        controller.updateTabSessionState(tabId) { state ->
            state.copy(
                isLoading = false,
                progress = PROGRESS_STOP,
                hasPaintedFirstFrame = if (success && hasRealPage) true else state.hasPaintedFirstFrame,
            )
        }
        val currentUrl = controller.currentUrlForTab(tabId)
        if (shouldRecordCompletedPage(pageLoadingUrl = pageUrl, currentTabUrl = currentUrl, success = success)) {
            controller.markFirstFramePainted(tabId)
            val currentTitle = controller.currentTitleForTab(tabId)
            controller.emitVisitedPageIfNormal(tabId, currentUrl, currentTitle)
            controller.captureThumbnailIfSelected(tabId)
        }
    }

    override fun onSecurityChange(
        session: GeckoSession,
        securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
    ) {
        if (controller.isInitialLoad(tabId) && securityInfo.origin?.startsWith(MOZ_NULL_PRINCIPAL) == true) {
            return
        }

        controller.updateTabSessionState(tabId) { state ->
            state.copy(isSecure = securityInfo.isSecure)
        }
        controller.onSecurityChanged(tabId, securityInfo)
    }

    override fun onSessionStateChange(
        session: GeckoSession,
        sessionState: GeckoSession.SessionState,
    ) {
        val serialized = sessionState.toString()
        controller.updateSerializedSessionState(tabId, serialized)
    }

    internal companion object {
        const val ABOUT_BLANK = "about:blank"
        const val MOZ_NULL_PRINCIPAL = "moz-nullprincipal:"
        const val PROGRESS_START = 1
        const val PROGRESS_STOP = 100

        fun shouldIgnorePageStart(url: String?): Boolean = url.isNullOrBlank() || url == ABOUT_BLANK

        fun shouldIgnoreProgressChange(pageLoadingUrl: String?): Boolean = pageLoadingUrl.isNullOrBlank() || pageLoadingUrl == ABOUT_BLANK

        fun shouldRecordCompletedPage(
            pageLoadingUrl: String?,
            currentTabUrl: String?,
            success: Boolean,
        ): Boolean = success &&
            !shouldIgnorePageStart(pageLoadingUrl) &&
            !shouldIgnorePageStart(currentTabUrl)
    }
}
