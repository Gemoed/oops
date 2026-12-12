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
package com.common.oops.core.browser.internal.state

import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.model.browser.VisitedPageEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession

internal class GeckoHistoryEmitter(
    private val visitedPagesFlow: MutableSharedFlow<VisitedPageEvent>,
    private val lookupVisitedUrls: ((List<String>) -> List<Boolean>)? = null,
) {
    fun emitVisitedPageIfNormal(url: String, title: String, isPrivate: Boolean) {
        if (isPrivate) return
        if (!OopsUrlUtils.isHttpOrHttpsUrl(url)) return
        visitedPagesFlow.tryEmit(
            VisitedPageEvent(
                url = url,
                title = title,
                visitedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    fun shouldRecordVisit(
        url: String,
        isPrivate: Boolean,
        flags: Int,
        appRedirectUrl: String?,
    ): Boolean {
        if (isPrivate) return false
        if ((flags and GeckoSession.HistoryDelegate.VISIT_TOP_LEVEL) == 0) return false
        if ((flags and GeckoSession.HistoryDelegate.VISIT_UNRECOVERABLE_ERROR) != 0) return false
        if ((flags and REDIRECT_SOURCE_FLAGS) != 0) return false
        if (!appRedirectUrl.isNullOrEmpty() && url == appRedirectUrl) return false
        return OopsUrlUtils.isHttpOrHttpsUrl(url)
    }

    fun createHistoryDelegate(
        isPrivate: () -> Boolean,
        currentTitle: () -> String,
        appRedirectUrl: () -> String?,
        onHistoryStateChanged: (canGoBack: Boolean, canGoForward: Boolean) -> Unit = { _, _ -> },
    ): GeckoSession.HistoryDelegate = object : GeckoSession.HistoryDelegate {
        override fun onVisited(
            session: GeckoSession,
            url: String,
            lastVisitedURL: String?,
            flags: Int,
        ): GeckoResult<Boolean> {
            val privateMode = isPrivate()
            if (!shouldRecordVisit(url, privateMode, flags, appRedirectUrl())) {
                return GeckoResult.fromValue(false)
            }
            emitVisitedPageIfNormal(
                url = url,
                title = currentTitle(),
                isPrivate = false,
            )
            return GeckoResult.fromValue(true)
        }

        override fun getVisited(
            session: GeckoSession,
            urls: Array<out String>,
        ): GeckoResult<BooleanArray>? {
            if (isPrivate()) return GeckoResult.fromValue(null)
            val lookup = lookupVisitedUrls ?: return GeckoResult.fromValue(null)
            return GeckoResult.fromValue(lookup(urls.toList()).toBooleanArray())
        }

        override fun onHistoryStateChange(
            session: GeckoSession,
            historyList: GeckoSession.HistoryDelegate.HistoryList,
        ) {
            val currentIdx = historyList.currentIndex
            onHistoryStateChanged(
                currentIdx > 0,
                currentIdx >= 0 && currentIdx < historyList.size - 1,
            )
        }
    }

    private companion object {
        const val REDIRECT_SOURCE_FLAGS =
            GeckoSession.HistoryDelegate.VISIT_REDIRECT_SOURCE or
                GeckoSession.HistoryDelegate.VISIT_REDIRECT_SOURCE_PERMANENT
    }
}
