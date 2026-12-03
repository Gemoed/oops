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
package com.common.lore.core.domain

import com.common.lore.core.common.url.LoreUrlUtils
import java.net.URI
import java.util.Locale

object DohUrlValidator {
    private const val RFC_8484_TEMPLATE_SUFFIX = "{?dns}"

    fun isValidHttpsDohUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false

        val withoutTemplate = if (trimmed.endsWith(RFC_8484_TEMPLATE_SUFFIX, ignoreCase = true)) {
            trimmed.dropLast(RFC_8484_TEMPLATE_SUFFIX.length)
        } else {
            trimmed
        }
        val normalizedProbe = "https://" + withoutTemplate.substring("https://".length)
        val uri = runCatching { URI(normalizedProbe) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (!uri.rawUserInfo.isNullOrEmpty()) return false
        val host = uri.host?.takeIf { it.isNotBlank() } ?: LoreUrlUtils.extractHost(normalizedProbe)
        return !host.isNullOrBlank() && !host.any { it.isWhitespace() }
    }

    fun normalizeHttpsDohUrl(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.startsWith("https://", ignoreCase = true)) {
            "https://" + trimmed.substring("https://".length)
        } else {
            trimmed.lowercase(Locale.ROOT)
        }
    }
}
