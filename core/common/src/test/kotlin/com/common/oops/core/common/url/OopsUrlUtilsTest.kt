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
package com.common.oops.core.common.url

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OopsUrlUtilsTest {

    @Test
    fun extractHost_returnsCorrectHost() {
        assertEquals("example.com", OopsUrlUtils.extractHost("https://example.com/path"))
        assertEquals("www.example.com", OopsUrlUtils.extractHost("http://www.example.com/"))
        assertNull(OopsUrlUtils.extractHost("invalid-url"))
    }

    @Test
    fun extractDisplayHost_stripsWww() {
        assertEquals("example.com", OopsUrlUtils.extractDisplayHost("https://www.example.com/path"))
        assertEquals("example.com", OopsUrlUtils.extractDisplayHost("https://example.com/path"))
        assertEquals("invalid-url", OopsUrlUtils.extractDisplayHost("invalid-url"))
    }

    @Test
    fun isHttpOrHttpsUrl_returnsCorrectBoolean() {
        assertTrue(OopsUrlUtils.isHttpOrHttpsUrl("https://example.com"))
        assertTrue(OopsUrlUtils.isHttpOrHttpsUrl("http://example.com"))
        assertTrue(OopsUrlUtils.isHttpOrHttpsUrl("HTTPS://example.com"))
        assertFalse(OopsUrlUtils.isHttpOrHttpsUrl("ftp://example.com"))
        assertFalse(OopsUrlUtils.isHttpOrHttpsUrl("about:blank"))
    }

    @Test
    fun sanitizeWebUrl_validatesAndNormalizesScheme() {
        assertEquals("https://example.com", OopsUrlUtils.sanitizeWebUrl("https://example.com"))
        assertEquals("https://Example.COM/path?q=1", OopsUrlUtils.sanitizeWebUrl("HTTPS://Example.COM/path?q=1"))
        assertEquals("http://example.com", OopsUrlUtils.sanitizeWebUrl("HTTP://example.com"))
        assertEquals("https://example.com", OopsUrlUtils.sanitizeWebUrl("example.com"))
        assertNull(OopsUrlUtils.sanitizeWebUrl("example.com", allowImplicitHttps = false))
        assertNull(OopsUrlUtils.sanitizeWebUrl("javascript:alert(1)"))
        assertNull(OopsUrlUtils.sanitizeWebUrl("file:///etc/passwd"))
        assertNull(OopsUrlUtils.sanitizeWebUrl("https:///no-host"))
        assertNull(OopsUrlUtils.sanitizeWebUrl("  "))
    }

    @Test
    fun deriveDefaultFaviconUrl_returnsCorrectUrl() {
        assertEquals("https://example.com/favicon.ico", OopsUrlUtils.deriveDefaultFaviconUrl("https://example.com/path"))
        assertEquals("https://www.example.com/favicon.ico", OopsUrlUtils.deriveDefaultFaviconUrl("http://www.example.com/"))
        assertNull(OopsUrlUtils.deriveDefaultFaviconUrl("invalid-url"))
    }
}
