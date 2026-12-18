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

import com.common.oops.core.model.browser.BrowserErrorType
import org.mozilla.geckoview.WebRequestError

/**
 * Maps all 28 GeckoView [WebRequestError] constants matching Firefox for Android's
 * `GeckoEngineSession.geckoErrorToErrorType`.
 */
internal object WebRequestErrorMapper {

    fun mapErrorType(code: Int): BrowserErrorType = when (code) {
        WebRequestError.ERROR_OFFLINE -> BrowserErrorType.OFFLINE

        WebRequestError.ERROR_UNKNOWN_HOST,
        WebRequestError.ERROR_UNKNOWN_PROXY_HOST,
        -> BrowserErrorType.UNKNOWN_HOST

        WebRequestError.ERROR_NET_TIMEOUT,
        WebRequestError.ERROR_NET_INTERRUPT,
        WebRequestError.ERROR_NET_RESET,
        WebRequestError.ERROR_REDIRECT_LOOP,
        -> BrowserErrorType.TIMEOUT

        WebRequestError.ERROR_CONNECTION_REFUSED,
        WebRequestError.ERROR_PROXY_CONNECTION_REFUSED,
        WebRequestError.ERROR_PORT_BLOCKED,
        WebRequestError.ERROR_UNKNOWN_SOCKET_TYPE,
        -> BrowserErrorType.CONNECTION_REFUSED

        WebRequestError.ERROR_HTTPS_ONLY -> BrowserErrorType.HTTPS_ONLY

        WebRequestError.ERROR_SECURITY_SSL,
        WebRequestError.ERROR_SECURITY_BAD_CERT,
        WebRequestError.ERROR_BAD_HSTS_CERT,
        WebRequestError.ERROR_SAFEBROWSING_MALWARE_URI,
        WebRequestError.ERROR_SAFEBROWSING_UNWANTED_URI,
        WebRequestError.ERROR_SAFEBROWSING_HARMFUL_URI,
        WebRequestError.ERROR_SAFEBROWSING_PHISHING_URI,
        WebRequestError.ERROR_UNSAFE_CONTENT_TYPE,
        -> BrowserErrorType.SECURITY

        WebRequestError.ERROR_MALFORMED_URI,
        WebRequestError.ERROR_FILE_NOT_FOUND,
        WebRequestError.ERROR_FILE_ACCESS_DENIED,
        WebRequestError.ERROR_CORRUPTED_CONTENT,
        WebRequestError.ERROR_INVALID_CONTENT_ENCODING,
        WebRequestError.ERROR_CONTENT_CRASHED,
        -> BrowserErrorType.MALFORMED_URI

        WebRequestError.ERROR_UNKNOWN_PROTOCOL -> BrowserErrorType.UNSUPPORTED_PROTOCOL

        WebRequestError.ERROR_UNKNOWN -> BrowserErrorType.UNKNOWN

        else -> BrowserErrorType.UNKNOWN
    }
}
