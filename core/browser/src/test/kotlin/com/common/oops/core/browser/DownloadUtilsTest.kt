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

import com.common.oops.core.browser.internal.downloads.DownloadUtils
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DownloadUtilsTest {

    @Test
    fun `sanitizeMimeType strips parameters and trims whitespace`() {
        assertEquals("application/pdf", DownloadUtils.sanitizeMimeType(" application/pdf; qs=0.001 "))
        assertEquals("text/plain", DownloadUtils.sanitizeMimeType("text/plain"))
        assertNull(DownloadUtils.sanitizeMimeType(null))
        assertNull(DownloadUtils.sanitizeMimeType("   "))
    }

    @Test
    fun `extractFileNameFromUrl prefers quoted Content-Disposition filename`() {
        val fileName = DownloadUtils.extractFileNameFromUrl(
            contentDisposition = "attachment; filename=\"annual report.pdf\"",
            url = "https://example.org/download?id=123",
            mimeType = "application/pdf",
        )
        assertEquals("annual report.pdf", fileName)
    }

    @Test
    fun `extractFileNameFromUrl decodes RFC 5987 utf-8 filename`() {
        val fileName = DownloadUtils.extractFileNameFromUrl(
            contentDisposition = "attachment; filename*=utf-8''hello%20world.txt",
            url = "https://example.org/blob",
            mimeType = "text/plain",
        )
        assertEquals("hello world.txt", fileName)
    }

    @Test
    fun `extractFileNameFromUrl falls back to URL path segment`() {
        val fileName = DownloadUtils.extractFileNameFromUrl(
            contentDisposition = null,
            url = "https://example.org/files/archive%20v2.zip?token=abc",
            mimeType = "application/zip",
        )
        assertEquals("archive v2.zip", fileName)
    }

    @Test
    fun `extractFileNameFromUrl falls back to default name with mime extension for blob urls`() {
        val fileName = DownloadUtils.extractFileNameFromUrl(
            contentDisposition = null,
            url = "blob:https://example.org/1234-5678",
            mimeType = "application/pdf",
        )
        assertEquals("downloadfile.pdf", fileName)
    }
}
