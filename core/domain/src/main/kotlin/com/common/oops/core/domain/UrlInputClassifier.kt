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

import java.net.URLEncoder
import java.util.Locale
import java.util.regex.Pattern

/**
 * Pure Kotlin/JVM URL vs. search classifier adapted from Mozilla's `URLStringUtils`.
 */
internal object UrlInputClassifier {

    private const val SCHEME_SEPARATOR = "://"
    private const val HTTP_PREFIX = "http://"
    private const val HTTPS_PREFIX = "https://"
    private const val GOOGLE_SEARCH_PREFIX = "https://www.google.com/search?q="
    private val tailDelimiters = charArrayOf('/', '?', '#')

    // Uses Unicode letter/digit classes so it behaves identically on JVM unit tests and Android.
    private val urlLenientPattern: Pattern = Pattern.compile(
        "^\\s*([\\p{L}\\p{N}_]+-+)*[\\p{L}\\p{N}_\\[]+(://[/]*|:|\\.)([\\p{L}\\p{N}_]+-+)*[\\p{L}\\p{N}_\\[:]+([\\S&&[^\\p{L}\\p{N}_-]]\\S*)?\\s*$",
    )

    private val possiblyHostPort: Pattern = Pattern.compile(
        "^[a-z0-9-]+(\\.[a-z0-9-]+)*:[0-9]{1,5}([/?#]|$)",
        Pattern.CASE_INSENSITIVE,
    )

    private val ipv4Like = Regex("(\\d{1,3}\\.){2,3}\\d{1,3}")

    private val explicitSchemePattern = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):(.*)$")

    fun isUrlLike(input: String): Boolean = urlLenientPattern.matcher(input).matches() || isHttpOrHttpsUrlLike(input)

    private fun isHttpOrHttpsUrlLike(input: String): Boolean {
        val trimmedInput = input.trim()
        val authority = trimmedInput.substring(0, authorityLength(trimmedInput))
        if (' ' in authority || !urlLenientPattern.matcher(trimmedInput.replace(" ", "%20")).matches()) {
            return false
        }

        val schemeEnd = authority.indexOf(SCHEME_SEPARATOR)
        if (schemeEnd >= 0) {
            val scheme = authority.substring(0, schemeEnd)
            return scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)
        }

        return authority.startsWith('[') ||
            possiblyHostPort.matcher(trimmedInput).find() ||
            (':' !in authority && (ipv4Like.matches(authority) || hasQueryOrFragmentAfterSlash(trimmedInput)))
    }

    private fun hasQueryOrFragmentAfterSlash(input: String): Boolean {
        val slash = input.indexOf('/')
        return slash != -1 && input.indexOfAny(charArrayOf('?', '#'), slash) != -1
    }

    fun toNormalizedUrl(input: String): String {
        val trimmed = input.trim()
        val schemeAdjusted = normalizeScheme(trimmed)
        return encodeSpacesAfterAuthority(schemeAdjusted)
    }

    private fun normalizeScheme(trimmed: String): String {
        if (possiblyHostPort.matcher(trimmed).find()) {
            return "$HTTPS_PREFIX$trimmed"
        }
        val match = explicitSchemePattern.matchEntire(trimmed) ?: return "$HTTPS_PREFIX$trimmed"
        val scheme = match.groupValues[1].lowercase(Locale.ROOT)
        val rest = match.groupValues[2]
        return "$scheme:$rest"
    }

    fun encodeSpacesAfterAuthority(url: String): String {
        if (!url.startsWith(HTTP_PREFIX, ignoreCase = true) &&
            !url.startsWith(HTTPS_PREFIX, ignoreCase = true)
        ) {
            return url
        }
        val tailStart = authorityLength(url)
        return url.substring(0, tailStart) + url.substring(tailStart).replace(" ", "%20")
    }

    private fun authorityLength(url: String): Int {
        val schemeEnd = url.indexOf(SCHEME_SEPARATOR)
        val hasScheme = schemeEnd != -1 && url.indexOfAny(tailDelimiters) !in 0 until schemeEnd
        val start = if (hasScheme) schemeEnd + SCHEME_SEPARATOR.length else 0
        val tailStart = url.indexOfAny(tailDelimiters, start)
        return if (tailStart == -1) url.length else tailStart
    }

    fun buildGoogleSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name()).replace("+", "%20")
        return "$GOOGLE_SEARCH_PREFIX$encoded"
    }
}
