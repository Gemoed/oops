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
package com.common.lore.core.common.url

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoreUrlUtilsTest {

    @Test
    fun extractHost_returnsCorrectHost() {
        assertEquals("example.com", LoreUrlUtils.extractHost("https://example.com/path"))
        assertEquals("www.example.com", LoreUrlUtils.extractHost("http://www.example.com/"))
        assertNull(LoreUrlUtils.extractHost("invalid-url"))
    }

    @Test
    fun extractDisplayHost_stripsWww() {
        assertEquals("example.com", LoreUrlUtils.extractDisplayHost("https://www.example.com/path"))
        assertEquals("example.com", LoreUrlUtils.extractDisplayHost("https://example.com/path"))
        assertEquals("invalid-url", LoreUrlUtils.extractDisplayHost("invalid-url"))
    }

    @Test
    fun isHttpOrHttpsUrl_returnsCorrectBoolean() {
        assertTrue(LoreUrlUtils.isHttpOrHttpsUrl("https://example.com"))
        assertTrue(LoreUrlUtils.isHttpOrHttpsUrl("http://example.com"))
        assertTrue(LoreUrlUtils.isHttpOrHttpsUrl("HTTPS://example.com"))
        assertFalse(LoreUrlUtils.isHttpOrHttpsUrl("ftp://example.com"))
        assertFalse(LoreUrlUtils.isHttpOrHttpsUrl("about:blank"))
    }

    @Test
    fun sanitizeWebUrl_validatesAndNormalizesScheme() {
        assertEquals("https://example.com", LoreUrlUtils.sanitizeWebUrl("https://example.com"))
        assertEquals("https://Example.COM/path?q=1", LoreUrlUtils.sanitizeWebUrl("HTTPS://Example.COM/path?q=1"))
        assertEquals("http://example.com", LoreUrlUtils.sanitizeWebUrl("HTTP://example.com"))
        assertEquals("https://example.com", LoreUrlUtils.sanitizeWebUrl("example.com"))
        assertNull(LoreUrlUtils.sanitizeWebUrl("example.com", allowImplicitHttps = false))
        assertNull(LoreUrlUtils.sanitizeWebUrl("javascript:alert(1)"))
        assertNull(LoreUrlUtils.sanitizeWebUrl("file:///etc/passwd"))
        assertNull(LoreUrlUtils.sanitizeWebUrl("https:///no-host"))
        assertNull(LoreUrlUtils.sanitizeWebUrl("  "))
    }

    @Test
    fun deriveDefaultFaviconUrl_returnsCorrectUrl() {
        assertEquals("https://example.com/favicon.ico", LoreUrlUtils.deriveDefaultFaviconUrl("https://example.com/path"))
        assertEquals("https://www.example.com/favicon.ico", LoreUrlUtils.deriveDefaultFaviconUrl("http://www.example.com/"))
        assertNull(LoreUrlUtils.deriveDefaultFaviconUrl("invalid-url"))
    }
}
