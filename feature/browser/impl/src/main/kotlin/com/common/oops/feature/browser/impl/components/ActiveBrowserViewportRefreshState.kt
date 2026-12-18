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
package com.common.oops.feature.browser.impl.components

/**
 * Pure pull-to-refresh state decisions for `ActiveBrowserViewport.isUserPullRefreshing`
 * per `data-model.md` §7: reset on refresh completion, error, tab change, or the 3000ms timeout.
 */
internal data class PullToRefreshProgressDecision(
    val sawLoading: Boolean,
    val shouldClearRefreshing: Boolean,
)

internal object ActiveBrowserViewportRefreshState {
    const val REFRESH_TIMEOUT_MS = 3_000L

    fun evaluateProgress(
        sawLoading: Boolean,
        isLoading: Boolean,
        progress: Int,
    ): PullToRefreshProgressDecision {
        val nowSawLoading = sawLoading || (isLoading && progress < 100)
        val shouldClear = nowSawLoading && (!isLoading || progress >= 100)
        return PullToRefreshProgressDecision(
            sawLoading = if (shouldClear) false else nowSawLoading,
            shouldClearRefreshing = shouldClear,
        )
    }

    fun shouldClearOnError(hasError: Boolean): Boolean = hasError

    fun shouldClearOnTimeout(elapsedMs: Long): Boolean = elapsedMs >= REFRESH_TIMEOUT_MS

    fun shouldResetOnTabChange(previousTabId: String?, currentTabId: String?): Boolean = previousTabId != currentTabId
}
