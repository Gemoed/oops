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

import com.common.lore.core.browser.internal.delegates.LoreProgressDelegate
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoreProgressPolicyTest {

    @Test
    fun `about blank and empty urls never initiate spurious loading`() {
        assertTrue(LoreProgressDelegate.shouldIgnorePageStart(null))
        assertTrue(LoreProgressDelegate.shouldIgnorePageStart(""))
        assertTrue(LoreProgressDelegate.shouldIgnorePageStart("   "))
        assertTrue(LoreProgressDelegate.shouldIgnorePageStart("about:blank"))
        assertTrue(LoreProgressDelegate.shouldIgnoreProgressChange(null))
        assertTrue(LoreProgressDelegate.shouldIgnoreProgressChange("about:blank"))
    }

    @Test
    fun `real web urls allow loading start progress and completion recording`() {
        assertFalse(LoreProgressDelegate.shouldIgnorePageStart("https://example.org"))
        assertFalse(LoreProgressDelegate.shouldIgnoreProgressChange("https://example.org"))
        assertTrue(
            LoreProgressDelegate.shouldRecordCompletedPage(
                pageLoadingUrl = "https://example.org",
                currentTabUrl = "https://example.org",
                success = true,
            ),
        )
    }

    @Test
    fun `about blank or failed loads never record history or snapshots`() {
        assertFalse(
            LoreProgressDelegate.shouldRecordCompletedPage(
                pageLoadingUrl = "about:blank",
                currentTabUrl = "https://example.org",
                success = true,
            ),
        )
        assertFalse(
            LoreProgressDelegate.shouldRecordCompletedPage(
                pageLoadingUrl = "https://example.org",
                currentTabUrl = "about:blank",
                success = true,
            ),
        )
        assertFalse(
            LoreProgressDelegate.shouldRecordCompletedPage(
                pageLoadingUrl = "https://example.org",
                currentTabUrl = "https://example.org",
                success = false,
            ),
        )
    }

    @Test
    fun `initial progress floor is 25 and initial about-blank page stop is suppressed`() {
        kotlin.test.assertEquals(25, LoreProgressDelegate.PROGRESS_START)
        assertTrue(LoreProgressDelegate.shouldIgnorePageStop(isInitialLoad = true, pageLoadingUrl = "about:blank"))
        assertFalse(LoreProgressDelegate.shouldIgnorePageStop(isInitialLoad = false, pageLoadingUrl = "about:blank"))
        assertFalse(LoreProgressDelegate.shouldIgnorePageStop(isInitialLoad = true, pageLoadingUrl = "https://example.org"))
    }
}
