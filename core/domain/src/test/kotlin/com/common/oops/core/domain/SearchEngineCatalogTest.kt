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
package com.common.oops.core.domain

import com.common.oops.core.model.data.SearchEngineId
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class SearchEngineCatalogTest {

    @Test
    fun `preset search engines format encoded queries accurately`() {
        assertEquals(
            "https://www.google.com/search?q=jetpack%20compose",
            SearchEngineCatalog.buildSearchUrl("jetpack compose", SearchEngineId.GOOGLE),
        )
        assertEquals(
            "https://duckduckgo.com/?q=jetpack%20compose",
            SearchEngineCatalog.buildSearchUrl("jetpack compose", SearchEngineId.DUCKDUCKGO),
        )
        assertEquals(
            "https://kagi.com/search?q=jetpack%20compose",
            SearchEngineCatalog.buildSearchUrl("jetpack compose", SearchEngineId.KAGI),
        )
        assertEquals(
            "https://search.brave.com/search?q=jetpack%20compose",
            SearchEngineCatalog.buildSearchUrl("jetpack compose", SearchEngineId.BRAVE),
        )
    }

    @Test
    fun `custom search validator rejects blank, bad scheme, missing placeholder, and malformed hosts`() {
        assertEquals(
            CustomSearchValidationResult.BlankOrMalformed,
            SearchEngineValidator.validateCustomTemplate("   "),
        )
        assertEquals(
            CustomSearchValidationResult.InvalidScheme,
            SearchEngineValidator.validateCustomTemplate("ftp://example.com/?q=%s"),
        )
        assertEquals(
            CustomSearchValidationResult.InvalidScheme,
            SearchEngineValidator.validateCustomTemplate("example.com/?q=%s"),
        )
        assertEquals(
            CustomSearchValidationResult.MissingPlaceholder,
            SearchEngineValidator.validateCustomTemplate("https://example.com/search?q=hello"),
        )
        assertEquals(
            CustomSearchValidationResult.BlankOrMalformed,
            SearchEngineValidator.validateCustomTemplate("https:///search?q=%s"),
        )
    }

    @Test
    fun `valid custom template normalizes scheme and formats queries`() {
        val result = assertIs<CustomSearchValidationResult.Valid>(
            SearchEngineValidator.validateCustomTemplate("  HTTPS://search.example.org/q?term=%s  "),
        )
        assertEquals("https://search.example.org/q?term=%s", result.normalizedTemplate)
        assertEquals(
            "https://search.example.org/q?term=oops%20browser",
            SearchEngineCatalog.buildSearchUrl(
                query = "oops browser",
                searchEngineId = SearchEngineId.CUSTOM,
                customSearchUrl = result.normalizedTemplate,
            ),
        )
    }

    @Test
    fun `faviconUrlFor derives favicon url for preset and custom search engines`() {
        assertEquals(
            "https://www.google.com/favicon.ico",
            SearchEngineCatalog.faviconUrlFor(SearchEngineId.GOOGLE),
        )
        assertEquals(
            "https://duckduckgo.com/favicon.ico",
            SearchEngineCatalog.faviconUrlFor(SearchEngineId.DUCKDUCKGO),
        )
        assertEquals(
            "https://search.example.org/favicon.ico",
            SearchEngineCatalog.faviconUrlFor(
                searchEngineId = SearchEngineId.CUSTOM,
                customSearchUrl = "https://search.example.org/q?term=%s",
            ),
        )
    }

    @Test
    fun `parseSearchUrl extracts decoded query for preset, regional, generic, and custom engines`() {
        val google = SearchEngineCatalog.parseSearchUrl(
            "https://www.google.com/search?q=hg+full+form&oq=hg+full+form",
        )
        assertEquals("hg full form", google?.query)
        assertEquals(SearchEngineId.GOOGLE, google?.searchEngineId)
        assertEquals("https://www.google.com/favicon.ico", google?.faviconUrl)

        val googleRegional = SearchEngineCatalog.parseSearchUrl(
            "https://www.google.co.in/search?q=kotlin%20coroutines",
        )
        assertEquals("kotlin coroutines", googleRegional?.query)
        assertEquals(SearchEngineId.GOOGLE, googleRegional?.searchEngineId)

        val ddg = SearchEngineCatalog.parseSearchUrl("https://duckduckgo.com/?q=privacy+browser&ia=web")
        assertEquals("privacy browser", ddg?.query)
        assertEquals(SearchEngineId.DUCKDUCKGO, ddg?.searchEngineId)

        val kagi = SearchEngineCatalog.parseSearchUrl("https://kagi.com/search?q=oops")
        assertEquals("oops", kagi?.query)
        assertEquals(SearchEngineId.KAGI, kagi?.searchEngineId)

        val brave = SearchEngineCatalog.parseSearchUrl("https://search.brave.com/search?q=android")
        assertEquals("android", brave?.query)
        assertEquals(SearchEngineId.BRAVE, brave?.searchEngineId)

        val bing = SearchEngineCatalog.parseSearchUrl("https://www.bing.com/search?q=compose+canvas")
        assertEquals("compose canvas", bing?.query)
        assertNull(bing?.searchEngineId)
        assertEquals("https://www.bing.com/favicon.ico", bing?.faviconUrl)

        val yahoo = SearchEngineCatalog.parseSearchUrl("https://search.yahoo.com/search?p=firefox+android")
        assertEquals("firefox android", yahoo?.query)
        assertNull(yahoo?.searchEngineId)

        val custom = SearchEngineCatalog.parseSearchUrl(
            url = "https://search.example.org/q?term=custom%20query&lang=en",
            searchEngineId = SearchEngineId.CUSTOM,
            customSearchUrl = "https://search.example.org/q?term=%s",
        )
        assertEquals("custom query", custom?.query)
        assertEquals(SearchEngineId.CUSTOM, custom?.searchEngineId)

        val customPath = SearchEngineCatalog.parseSearchUrl(
            url = "https://search.example.org/search/kotlin%20multiplatform",
            searchEngineId = SearchEngineId.CUSTOM,
            customSearchUrl = "https://search.example.org/search/%s",
        )
        assertEquals("kotlin multiplatform", customPath?.query)
        assertEquals(SearchEngineId.CUSTOM, customPath?.searchEngineId)
    }

    @Test
    fun `parseSearchUrl returns null for search homepages, subdomains, and regular websites`() {
        assertNull(SearchEngineCatalog.parseSearchUrl("https://www.google.com/"))
        assertNull(SearchEngineCatalog.parseSearchUrl("https://www.google.com/search?q="))
        assertNull(SearchEngineCatalog.parseSearchUrl("https://docs.google.com/document/d/123"))
        assertNull(SearchEngineCatalog.parseSearchUrl("https://kotlinlang.org/docs/home.html"))
        assertNull(SearchEngineCatalog.parseSearchUrl("not a url"))
    }
}
