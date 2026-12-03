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

import android.net.Uri
import com.common.lore.core.model.browser.BrowserError
import com.common.lore.core.model.browser.BrowserErrorType
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebRequestError
import java.util.Locale

internal class LoreNavigationDelegate(
    private val tabId: String,
    private val controller: GeckoBrowserController,
    private val externalUriEvents: MutableSharedFlow<BrowserExternalUriEvent>,
) : GeckoSession.NavigationDelegate {

    override fun onLocationChange(
        session: GeckoSession,
        url: String?,
        perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
        hasUserGesture: Boolean,
    ) {
        if (url == null) return
        if (controller.isInitialLoad(tabId) && url == ABOUT_BLANK) return

        controller.markNonInitialLoad(tabId)
        val defaultFavicon = deriveDefaultFaviconUrl(url)
        var urlChanged = false
        controller.updateTabRecord(tabId) { record ->
            val previousUrl = record.sessionState.currentUrl
            urlChanged = previousUrl != url
            val currentHost = Uri.parse(previousUrl).host
            val newHost = Uri.parse(url).host
            val nextFavicon = if (currentHost != null && currentHost == newHost && !record.faviconUrl.isNullOrBlank()) {
                record.faviconUrl
            } else {
                defaultFavicon
            }
            record.copy(
                faviconUrl = nextFavicon,
                sessionState = record.sessionState.copy(
                    currentUrl = url,
                    title = if (urlChanged) "" else record.sessionState.title,
                    error = null,
                    findInPage = if (urlChanged) FindInPageMapper.cleared() else record.sessionState.findInPage,
                ),
            )
        }
        if (urlChanged) {
            controller.clearFinderForTab(tabId)
            controller.emitVisitedPageIfNormal(tabId, url, "")
        }
        controller.onLocationSecurityUpdated(tabId, url, perms)
    }

    override fun onLoadRequest(
        session: GeckoSession,
        request: GeckoSession.NavigationDelegate.LoadRequest,
    ): GeckoResult<AllowOrDeny> {
        val scheme = Uri.parse(request.uri).scheme?.lowercase(Locale.ROOT)
        if (scheme != null && scheme !in BROWSER_SCHEMES) {
            externalUriEvents.tryEmit(
                BrowserExternalUriEvent(
                    uri = request.uri,
                    isPrivate = controller.isTabPrivate(tabId),
                ),
            )
            return GeckoResult.deny()
        }
        if (request.uri != ABOUT_BLANK) {
            controller.markNonInitialLoad(tabId)
        }
        return GeckoResult.allow()
    }

    override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
        controller.updateTabSessionState(tabId) { it.copy(canGoBack = canGoBack) }
    }

    override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
        controller.updateTabSessionState(tabId) { it.copy(canGoForward = canGoForward) }
    }

    override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession> {
        if (uri.isNotBlank()) {
            val scheme = Uri.parse(uri).scheme?.lowercase(Locale.ROOT)
            if (scheme != null && scheme !in BROWSER_SCHEMES) {
                externalUriEvents.tryEmit(
                    BrowserExternalUriEvent(
                        uri = uri,
                        isPrivate = controller.isTabPrivate(tabId),
                    ),
                )
                return GeckoResult.fromValue(null)
            }
        }
        val childSession = controller.openChildTabFromNewSession(
            parentTabId = tabId,
            initialUrl = uri,
        )
        return GeckoResult.fromValue(childSession)
    }

    override fun onLoadError(
        session: GeckoSession,
        uri: String?,
        error: WebRequestError,
    ): GeckoResult<String> {
        val errorType = mapErrorType(error.code)
        controller.updateTabSessionState(tabId) { state ->
            val failingUrl = uri ?: state.currentUrl
            state.copy(
                isLoading = false,
                hasPaintedFirstFrame = true,
                error = BrowserError(
                    failingUrl = failingUrl,
                    type = errorType,
                    detail = "Code ${error.code}",
                ),
            )
        }
        return GeckoResult.fromValue(null)
    }

    private fun deriveDefaultFaviconUrl(url: String): String? {
        val parsed = Uri.parse(url)
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "http" && scheme != "https") return null
        val authority = parsed.encodedAuthority ?: return null
        return "$scheme://$authority/favicon.ico"
    }

    private fun mapErrorType(code: Int): BrowserErrorType = when (code) {
        WebRequestError.ERROR_OFFLINE -> BrowserErrorType.OFFLINE

        WebRequestError.ERROR_UNKNOWN_HOST,
        WebRequestError.ERROR_UNKNOWN_PROXY_HOST,
        -> BrowserErrorType.UNKNOWN_HOST

        WebRequestError.ERROR_NET_TIMEOUT,
        WebRequestError.ERROR_NET_INTERRUPT,
        WebRequestError.ERROR_NET_RESET,
        -> BrowserErrorType.TIMEOUT

        WebRequestError.ERROR_CONNECTION_REFUSED,
        WebRequestError.ERROR_PROXY_CONNECTION_REFUSED,
        WebRequestError.ERROR_PORT_BLOCKED,
        -> BrowserErrorType.CONNECTION_REFUSED

        WebRequestError.ERROR_HTTPS_ONLY -> BrowserErrorType.HTTPS_ONLY

        WebRequestError.ERROR_SECURITY_SSL,
        WebRequestError.ERROR_SECURITY_BAD_CERT,
        WebRequestError.ERROR_BAD_HSTS_CERT,
        WebRequestError.ERROR_SAFEBROWSING_MALWARE_URI,
        WebRequestError.ERROR_SAFEBROWSING_UNWANTED_URI,
        WebRequestError.ERROR_SAFEBROWSING_HARMFUL_URI,
        WebRequestError.ERROR_SAFEBROWSING_PHISHING_URI,
        -> BrowserErrorType.SECURITY

        WebRequestError.ERROR_MALFORMED_URI -> BrowserErrorType.MALFORMED_URI

        WebRequestError.ERROR_UNKNOWN_PROTOCOL -> BrowserErrorType.UNSUPPORTED_PROTOCOL

        else -> BrowserErrorType.UNKNOWN
    }

    private companion object {
        const val ABOUT_BLANK = "about:blank"
        val BROWSER_SCHEMES = setOf(
            "http",
            "https",
            "about",
            "data",
            "blob",
            "javascript",
            "view-source",
            "moz-extension",
        )
    }
}
