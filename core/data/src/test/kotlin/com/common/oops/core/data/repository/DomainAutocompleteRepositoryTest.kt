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

    @Test
    fun `autocomplete strips m and mobile subdomains and preserves explicit prefix matches`() {
        val strippedMobile = repository.autocomplete(
            input = "twit",
            historyUrls = listOf("https://mobile.twitter.com/explore"),
        )
        assertNotNull(strippedMobile)
        assertEquals("https://twitter.com/", strippedMobile.completedUrl)
        assertEquals("ter.com/", strippedMobile.completionSuffix)

        val strippedM = repository.autocomplete(
            input = "fac",
            historyUrls = listOf("https://m.facebook.com/home"),
        )
        assertNotNull(strippedM)
        assertEquals("https://facebook.com/", strippedM.completedUrl)
        assertEquals("ebook.com/", strippedM.completionSuffix)

        val explicitM = repository.autocomplete(
            input = "m.fac",
            historyUrls = listOf("https://m.facebook.com/home"),
        )
        assertNotNull(explicitM)
        assertEquals("https://m.facebook.com/", explicitM.completedUrl)
        assertEquals("ebook.com/", explicitM.completionSuffix)
    }

    @Test
    fun `autocomplete matches host port and path segments`() {
        val pathMatch = repository.autocomplete(
            input = "github.com/us",
            historyUrls = listOf("https://github.com/user/repo"),
        )
        assertNotNull(pathMatch)
        assertEquals("https://github.com/user/repo", pathMatch.completedUrl)
        assertEquals("er/repo", pathMatch.completionSuffix)

        val portMatch = repository.autocomplete(
            input = "example.org:80",
            historyUrls = listOf("https://example.org:8080/docs"),
        )
        assertNotNull(portMatch)
        assertEquals("https://example.org:8080/", portMatch.completedUrl)
        assertEquals("80/", portMatch.completionSuffix)
    }
}
