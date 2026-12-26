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

import org.junit.Test
import org.mozilla.geckoview.GeckoSession
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RelaunchLoadPlanTest {
    @Test
    fun `normal relaunch issues single live load with NONE and preserves valid history state`() {
        val plan = RelaunchLoadPlan.create(
            tabId = "tab-1",
            targetUrl = "https://example.com/page",
            serializedSessionState = "{\"url\":\"https://example.com/page\"}",
            thumbnailPath = "/cache/tab-1.jpg",
            isPrivate = false,
        )
        assertNotNull(plan)
        assertEquals("tab-1", plan.tabId)
        assertEquals("https://example.com/page", plan.targetUrl)
        assertTrue(plan.shouldRestoreHistory)
        assertTrue(plan.shouldIssueImmediateLiveLoad)
        assertEquals("/cache/tab-1.jpg", plan.thumbnailPath)
        assertEquals("https://example.com", plan.originToPreconnect)
        assertEquals(GeckoSession.LOAD_FLAGS_NONE, plan.loadFlags)
    }

    @Test
    fun `invalid or missing serialized state skips history restore but still loads live`() {
        val plan = RelaunchLoadPlan.create(
            tabId = "tab-1",
            targetUrl = "https://example.com/page",
            serializedSessionState = "   ",
            thumbnailPath = null,
            isPrivate = false,
        )
        assertNotNull(plan)
        assertFalse(plan.shouldRestoreHistory)
        assertTrue(plan.shouldIssueImmediateLiveLoad)
        assertNull(plan.serializedSessionState)
        assertNull(plan.thumbnailPath)
    }

    @Test
    fun `private mode tabs never produce a relaunch plan`() {
        assertNull(
            RelaunchLoadPlan.create(
                tabId = "private-tab",
                targetUrl = "https://example.com/",
                serializedSessionState = "state",
                thumbnailPath = "/cache/private.jpg",
                isPrivate = true,
            ),
        )
    }

    @Test
    fun `non-http urls and blank ids are rejected`() {
        for (url in listOf("", "about:blank", "javascript:alert(1)", "file:///tmp/a", "ftp://example.com")) {
            assertNull(
                RelaunchLoadPlan.create(
                    tabId = "tab-1",
                    targetUrl = url,
                    serializedSessionState = null,
                    thumbnailPath = null,
                    isPrivate = false,
                ),
                url,
            )
        }
        assertNull(
            RelaunchLoadPlan.create(
                tabId = " ",
                targetUrl = "https://example.com",
                serializedSessionState = null,
                thumbnailPath = null,
                isPrivate = false,
            ),
        )
    }

    @Test
    fun `custom validator controls history restore decision`() {
        val plan = RelaunchLoadPlan.create(
            tabId = "tab-1",
            targetUrl = "https://example.com/",
            serializedSessionState = "corrupt",
            thumbnailPath = null,
            isPrivate = false,
            validateSessionState = { false },
        )
        assertNotNull(plan)
        assertFalse(plan.shouldRestoreHistory)
        assertTrue(plan.shouldIssueImmediateLiveLoad)
        assertNull(plan.originToPreconnect?.takeIf { it.contains("bad") })
    }
}
