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

import com.common.oops.core.model.browser.FindInPageState
import org.junit.Test
import kotlin.test.assertEquals

class FindInPageStatusFormatterTest {

    @Test
    fun `inactive state produces no status`() {
        val state = FindInPageState(
            isActive = false,
            query = "compose",
            currentMatch = 1,
            totalMatches = 4,
        )

        assertEquals(FindInPageStatus.None, FindInPageStatusFormatter.format(state))
    }

    @Test
    fun `blank query produces no count status even while active`() {
        for (query in listOf("", "   ", "\t\n")) {
            val state = FindInPageState(
                isActive = true,
                query = query,
                currentMatch = 0,
                totalMatches = 0,
            )

            assertEquals(FindInPageStatus.None, FindInPageStatusFormatter.format(state))
        }
    }

    @Test
    fun `nonblank query with zero total matches reports no matches`() {
        val state = FindInPageState(
            isActive = true,
            query = "missing",
            currentMatch = 0,
            totalMatches = 0,
        )

        assertEquals(FindInPageStatus.NoMatches, FindInPageStatusFormatter.format(state))
    }

    @Test
    fun `nonblank query with matches converts zero-based current match to one-based display`() {
        val state = FindInPageState(
            isActive = true,
            query = "compose",
            currentMatch = 2,
            totalMatches = 7,
        )

        assertEquals(
            FindInPageStatus.Matches(current = 3, total = 7),
            FindInPageStatusFormatter.format(state),
        )
    }

    @Test
    fun `first match displays one based index and clamps out of range current match`() {
        assertEquals(
            FindInPageStatus.Matches(current = 1, total = 2),
            FindInPageStatusFormatter.format(
                FindInPageState(isActive = true, query = "a", currentMatch = 0, totalMatches = 2),
            ),
        )
        assertEquals(
            FindInPageStatus.Matches(current = 2, total = 2),
            FindInPageStatusFormatter.format(
                FindInPageState(isActive = true, query = "a", currentMatch = 9, totalMatches = 2),
            ),
        )
    }
}
