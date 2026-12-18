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

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ActiveBrowserViewportRefreshStateTest {

    @Test
    fun `loading progress marks saw loading without clearing refresh`() {
        val decision = ActiveBrowserViewportRefreshState.evaluateProgress(
            sawLoading = false,
            isLoading = true,
            progress = 40,
        )

        assertTrue(decision.sawLoading)
        assertFalse(decision.shouldClearRefreshing)
    }

    @Test
    fun `idle progress after loading clears refresh`() {
        val decision = ActiveBrowserViewportRefreshState.evaluateProgress(
            sawLoading = true,
            isLoading = false,
            progress = 100,
        )

        assertFalse(decision.sawLoading)
        assertTrue(decision.shouldClearRefreshing)
    }

    @Test
    fun `progress reaching 100 after loading clears refresh`() {
        val decision = ActiveBrowserViewportRefreshState.evaluateProgress(
            sawLoading = true,
            isLoading = true,
            progress = 100,
        )

        assertFalse(decision.sawLoading)
        assertTrue(decision.shouldClearRefreshing)
    }

    @Test
    fun `idle progress before any loading does not clear refresh`() {
        val decision = ActiveBrowserViewportRefreshState.evaluateProgress(
            sawLoading = false,
            isLoading = false,
            progress = 100,
        )

        assertFalse(decision.sawLoading)
        assertFalse(decision.shouldClearRefreshing)
    }

    @Test
    fun `error clears refresh and error-free state keeps it`() {
        assertTrue(ActiveBrowserViewportRefreshState.shouldClearOnError(hasError = true))
        assertFalse(ActiveBrowserViewportRefreshState.shouldClearOnError(hasError = false))
    }

    @Test
    fun `timeout clears refresh at three seconds`() {
        assertEquals(3_000L, ActiveBrowserViewportRefreshState.REFRESH_TIMEOUT_MS)
        assertFalse(ActiveBrowserViewportRefreshState.shouldClearOnTimeout(elapsedMs = 2_999L))
        assertTrue(ActiveBrowserViewportRefreshState.shouldClearOnTimeout(elapsedMs = 3_000L))
        assertTrue(ActiveBrowserViewportRefreshState.shouldClearOnTimeout(elapsedMs = 4_500L))
    }

    @Test
    fun `tab change resets refresh state`() {
        assertTrue(ActiveBrowserViewportRefreshState.shouldResetOnTabChange("tab-1", "tab-2"))
        assertTrue(ActiveBrowserViewportRefreshState.shouldResetOnTabChange("tab-1", null))
        assertFalse(ActiveBrowserViewportRefreshState.shouldResetOnTabChange("tab-1", "tab-1"))
        assertFalse(ActiveBrowserViewportRefreshState.shouldResetOnTabChange(null, null))
    }
}
