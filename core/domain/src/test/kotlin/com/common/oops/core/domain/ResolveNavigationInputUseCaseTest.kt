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

import com.common.oops.core.model.browser.NavigationInput
import com.common.oops.core.model.data.SearchEngineId
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ResolveNavigationInputUseCaseTest {

    private val useCase = ResolveNavigationInputUseCase()

    @Test
    fun `blank input resolves to Empty`() {
        assertEquals(NavigationInput.Empty, useCase(""))
        assertEquals(NavigationInput.Empty, useCase("   \t\n  "))
    }

    @Test
    fun `bare domain prepends https`() {
        val result = assertIs<NavigationInput.Url>(useCase("example.org"))
        assertEquals("https://example.org", result.normalizedUrl)
    }

    @Test
    fun `explicit http and https schemes are preserved and lowercased`() {
        val httpResult = assertIs<NavigationInput.Url>(useCase("HTTP://example.org/path"))
        assertEquals("http://example.org/path", httpResult.normalizedUrl)

        val httpsResult = assertIs<NavigationInput.Url>(useCase("https://developer.android.com"))
        assertEquals("https://developer.android.com", httpsResult.normalizedUrl)
    }

    @Test
    fun `localhost with port normalizes to https`() {
        val result = assertIs<NavigationInput.Url>(useCase("localhost:8080/api"))
        assertEquals("https://localhost:8080/api", result.normalizedUrl)
    }

    @Test
    fun `about and non-http schemes are preserved`() {
        val aboutResult = assertIs<NavigationInput.Url>(useCase("about:config"))
        assertEquals("about:config", aboutResult.normalizedUrl)
    }

    @Test
    fun `spaces after authority in url are percent encoded`() {
        val result = assertIs<NavigationInput.Url>(useCase("example.org/my page?q=hello world"))
        assertEquals("https://example.org/my%20page?q=hello%20world", result.normalizedUrl)
    }

    @Test
    fun `search query builds google search url`() {
        val result = assertIs<NavigationInput.Search>(useCase("  kotlin coroutines  "))
        assertEquals("kotlin coroutines", result.query)
        assertEquals("https://www.google.com/search?q=kotlin%20coroutines", result.searchUrl)
    }

    @Test
    fun `single word without tld resolves to search`() {
        val result = assertIs<NavigationInput.Search>(useCase("weather"))
        assertEquals("weather", result.query)
        assertEquals("https://www.google.com/search?q=weather", result.searchUrl)
    }

    @Test
    fun `configured search engine and custom template govern search urls`() {
        val ddg = assertIs<NavigationInput.Search>(
            useCase("privacy", searchEngineId = SearchEngineId.DUCKDUCKGO),
        )
        assertEquals("https://duckduckgo.com/?q=privacy", ddg.searchUrl)

        val custom = assertIs<NavigationInput.Search>(
            useCase(
                rawInput = "android news",
                searchEngineId = SearchEngineId.CUSTOM,
                customSearchUrl = "https://search.example.org/?q=%s",
            ),
        )
        assertEquals("https://search.example.org/?q=android%20news", custom.searchUrl)
    }
}
