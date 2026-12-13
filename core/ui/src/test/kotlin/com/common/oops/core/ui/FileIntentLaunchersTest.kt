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
package com.common.oops.core.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class FileIntentLaunchersTest {

    @Test
    fun `getSafeContentType preserves explicit non-generic mimeType`() {
        assertThat(getSafeContentType("application/pdf", "doc.bin")).isEqualTo("application/pdf")
        assertThat(getSafeContentType("image/png", "photo")).isEqualTo("image/png")
    }

    @Test
    fun `getSafeContentType falls back to extension lookup and then wildcard`() {
        val lookup: (String) -> String? = { ext ->
            if (ext == "pdf") "application/pdf" else null
        }
        assertThat(getSafeContentType(null, "report.pdf", lookup)).isEqualTo("application/pdf")
        assertThat(getSafeContentType("application/octet-stream", "report.pdf", lookup))
            .isEqualTo("application/pdf")
        assertThat(getSafeContentType(null, "noextension", lookup)).isEqualTo("*/*")
        assertThat(getSafeContentType("application/octet-stream", "unknown.oopsbin", lookup))
            .isEqualTo("*/*")
        assertThat(getSafeContentType("*/*", "unknown", lookup)).isEqualTo("*/*")
    }

    @Test
    fun `formatDownloadDateLabel formats same-year and cross-year dates`() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 13, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sameYear = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 10, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val previousYear = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2025, Calendar.NOVEMBER, 5, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertThat(formatDownloadDateLabel(sameYear, { cal.clone() as Calendar }, Locale.US))
            .isEqualTo("Dec 10")
        assertThat(formatDownloadDateLabel(previousYear, { cal.clone() as Calendar }, Locale.US))
            .isEqualTo("Nov 5, 2025")
    }
}
