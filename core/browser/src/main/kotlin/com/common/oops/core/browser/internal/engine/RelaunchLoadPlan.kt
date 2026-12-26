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
package com.common.oops.core.browser.internal.engine

import com.common.oops.core.model.browser.SpeculativeIntent

/**
 * Atomic cold-relaunch plan for a persisted normal-mode tab: show cached preview immediately,
 * restore history when valid, and issue exactly one immediate full live load with
 * [org.mozilla.geckoview.GeckoSession.LOAD_FLAGS_NONE].
 */
internal data class RelaunchLoadPlan(
    val tabId: String,
    val targetUrl: String,
    val serializedSessionState: String?,
    val thumbnailPath: String?,
    val shouldRestoreHistory: Boolean,
    val shouldIssueImmediateLiveLoad: Boolean,
    val originToPreconnect: String?,
) {
    val loadFlags: Int get() = LIVE_LOAD_FLAGS

    companion object {
        /** Never `BYPASS_CACHE`: valid HTTP cached assets accelerate completion. */
        const val LIVE_LOAD_FLAGS = org.mozilla.geckoview.GeckoSession.LOAD_FLAGS_NONE

        fun create(
            tabId: String,
            targetUrl: String,
            serializedSessionState: String?,
            thumbnailPath: String?,
            isPrivate: Boolean,
            validateSessionState: (String) -> Boolean = GeckoSessionStatePolicy::hasRestorableContent,
        ): RelaunchLoadPlan? {
            if (isPrivate || tabId.isBlank()) return null
            val url = targetUrl.trim()
            if (!SpeculativeIntent.isHttpOrHttpsUrl(url)) return null
            val usableState = serializedSessionState
                ?.takeIf { it.isNotBlank() && validateSessionState(it) }
            val origin = SpeculativeConnectPolicy.originOf(url)
            return RelaunchLoadPlan(
                tabId = tabId,
                targetUrl = url,
                serializedSessionState = usableState,
                thumbnailPath = thumbnailPath?.takeIf { it.isNotBlank() },
                shouldRestoreHistory = usableState != null,
                // Match Firefox `CreateEngineSessionMiddleware`: when a valid persisted
                // SessionState is restored, let `restoreState` load the current entry and preserve
                // history + scroll position instead of issuing a competing live `load()`.
                shouldIssueImmediateLiveLoad = usableState == null,
                originToPreconnect = origin,
            )
        }
    }
}
