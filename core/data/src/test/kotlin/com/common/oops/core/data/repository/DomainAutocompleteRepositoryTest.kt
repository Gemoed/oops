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
package com.common.oops.core.data.repository

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DomainAutocompleteRepositoryTest {

    private val repository = DomainAutocompleteRepository()

    @Test
    fun `autocomplete completes shipped domain prefix`() {
        val result = repository.autocomplete("moz")
        assertNotNull(result)
        assertEquals("https://mozilla.org/", result.completedUrl)
        assertEquals("illa.org/", result.completionSuffix)
    }

    @Test
    fun `autocomplete prioritizes history domain over shipped list`() {
        val result = repository.autocomplete(
            input = "ex",
            historyUrls = listOf("https://example.org/docs"),
        )
        assertNotNull(result)
        assertEquals("https://example.org/", result.completedUrl)
        assertEquals("ample.org/", result.completionSuffix)
    }

    @Test
    fun `autocomplete returns null for queries with spaces or single character`() {
        assertNull(repository.autocomplete("m"))
        assertNull(repository.autocomplete("hello world"))
    }

    @Test
    fun `autocomplete ignores history domains when useHistoryDomains is false`() {
        val result = repository.autocomplete(
            input = "privateonly",
            historyUrls = listOf("https://privateonly.example/"),
            useHistoryDomains = false,
        )
        assertNull(result)
    }
}
