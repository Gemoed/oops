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

import java.net.URI
import java.util.Locale

object OopsUrlUtils {

    fun extractHost(url: String): String? = try {
        URI(url).host?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    fun extractDisplayHost(url: String): String {
        val host = extractHost(url) ?: url
        return if (host.startsWith("www.", ignoreCase = true)) {
            host.substring(4)
        } else {
            host
        }
    }

    fun isHttpOrHttpsUrl(url: String): Boolean = url.startsWith("http://", ignoreCase = true) ||
        url.startsWith("https://", ignoreCase = true)

    fun sanitizeWebUrl(
        raw: String,
        allowImplicitHttps: Boolean = true,
    ): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null

        val colonIndex = trimmed.indexOf(':')
        val slashIndex = trimmed.indexOf('/')
        val hasExplicitScheme = colonIndex > 0 && (slashIndex < 0 || colonIndex < slashIndex)

        if (hasExplicitScheme) {
            if (!isHttpOrHttpsUrl(trimmed)) return null
            val schemeEnd = trimmed.indexOf("://")
            if (schemeEnd <= 0) return null
            val normalized = trimmed.substring(0, schemeEnd).lowercase(Locale.ROOT) +
                trimmed.substring(schemeEnd)
            val host = extractHost(normalized) ?: return null
            return if (host.isNotBlank()) normalized else null
        }

        if (!allowImplicitHttps) return null
        val withScheme = "https://$trimmed"
        val host = extractHost(withScheme) ?: return null
        return if (host.isNotBlank()) withScheme else null
    }

    fun deriveDefaultFaviconUrl(pageUrl: String): String? {
        val host = extractHost(pageUrl) ?: return null
        return "https://$host/favicon.ico"
    }

    /**
     * Substitutes search-engine or bang template placeholders (`{{{s}}}`, `{searchTerms}`, `%s`)
     * with [replacement]. Set [firstMatchOnly] to `true` when building user query URLs so an
     * encoded replacement cannot affect subsequent placeholders; set to `false` when probing a
     * template's origin or validity.
     */
    fun substituteSearchTemplate(
        templateUrl: String,
        replacement: String,
        firstMatchOnly: Boolean = false,
    ): String {
        if (!firstMatchOnly) {
            return templateUrl
                .replace("{{{s}}}", replacement)
                .replace("{searchTerms}", replacement)
                .replace("%s", replacement)
        }
        return when {
            templateUrl.contains("{{{s}}}") -> templateUrl.replace("{{{s}}}", replacement)
            templateUrl.contains("{searchTerms}") -> templateUrl.replace("{searchTerms}", replacement)
            templateUrl.contains("%s") -> templateUrl.replace("%s", replacement)
            else -> templateUrl
        }
    }

    /**
     * Derives the default favicon URL for a search/bang URL template (which may contain
     * `{searchTerms}`, `{{{s}}}`, or `%s` placeholders).
     */
    fun deriveFaviconUrlFromTemplate(templateUrl: String): String? = deriveDefaultFaviconUrl(
        substituteSearchTemplate(templateUrl, replacement = "x"),
    )
}
