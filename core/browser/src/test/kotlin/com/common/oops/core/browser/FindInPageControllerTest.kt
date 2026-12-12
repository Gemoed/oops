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
package com.common.oops.core.browser

import com.common.oops.core.browser.internal.finder.FindInPageMapper
import com.common.oops.core.model.browser.FindInPageState
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FindInPageControllerTest {

    @Test
    fun `openBar activates finder and startSearch resets counters`() {
        val opened = FindInPageMapper.openBar(FindInPageState())
        assertTrue(opened.isActive)
        assertEquals(0, opened.currentMatch)
        assertEquals(0, opened.totalMatches)

        val searching = FindInPageMapper.startSearch("compose")
        assertTrue(searching.isActive)
        assertEquals("compose", searching.query)
    }

    @Test
    fun `applyResult maps 0-based activeMatchOrdinal, zero matches, and cleared resets state`() {
        val active = FindInPageMapper.startSearch("compose")
        val matched = FindInPageMapper.applyResult(active, "compose", currentOrdinal = 3, totalMatches = 8)
        assertEquals(2, matched.currentMatch)
        assertEquals(8, matched.totalMatches)

        val noMatches = FindInPageMapper.applyResult(active, "missing", currentOrdinal = 0, totalMatches = 0)
        assertEquals(0, noMatches.currentMatch)
        assertEquals(0, noMatches.totalMatches)

        val cleared = FindInPageMapper.cleared()
        assertFalse(cleared.isActive)
        assertEquals("", cleared.query)
        assertEquals(0, cleared.currentMatch)
        assertEquals(0, cleared.totalMatches)
    }
}
