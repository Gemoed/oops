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
import com.common.lore.core.model.data.SearchEngineId
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

/**
 * Search query and originating engine metadata extracted from a search results URL.
 */
data class ParsedSearchUrl(
    val query: String,
    val searchEngineId: SearchEngineId?,
    val faviconUrl: String,
)

/**
 * Validation outcome for a user-supplied custom search engine URL template.
 */
sealed interface CustomSearchValidationResult {
    data class Valid(val normalizedTemplate: String) : CustomSearchValidationResult
    data object BlankOrMalformed : CustomSearchValidationResult
    data object InvalidScheme : CustomSearchValidationResult
    data object MissingPlaceholder : CustomSearchValidationResult
}

/**
 * Validates custom `%s` search URL templates.
 */
object SearchEngineValidator {
    const val QUERY_PLACEHOLDER = "%s"

    fun validateCustomTemplate(rawTemplate: String): CustomSearchValidationResult {
        val trimmed = rawTemplate.trim()
        if (trimmed.isEmpty()) {
            return CustomSearchValidationResult.BlankOrMalformed
        }
        val schemeSplit = trimmed.indexOf("://")
        if (schemeSplit <= 0) {
            return CustomSearchValidationResult.InvalidScheme
        }
        val scheme = trimmed.substring(0, schemeSplit).lowercase()
        if (scheme != "http" && scheme != "https") {
            return CustomSearchValidationResult.InvalidScheme
        }
        if (!trimmed.contains(QUERY_PLACEHOLDER)) {
            return CustomSearchValidationResult.MissingPlaceholder
        }
        val probe = trimmed.replace(QUERY_PLACEHOLDER, "test")
        val uri = runCatching { URI(probe) }.getOrNull()
            ?: return CustomSearchValidationResult.BlankOrMalformed
        if (uri.host.isNullOrBlank()) {
            return CustomSearchValidationResult.BlankOrMalformed
        }
        val normalized = scheme + trimmed.substring(schemeSplit)
        return CustomSearchValidationResult.Valid(normalized)
    }
}

/**
 * Built-in search engine URL templates and query URL builder.
 */
object SearchEngineCatalog {
    private val presetTemplates = mapOf(
        SearchEngineId.GOOGLE to "https://www.google.com/search?q=%s",
        SearchEngineId.DUCKDUCKGO to "https://duckduckgo.com/?q=%s",
        SearchEngineId.KAGI to "https://kagi.com/search?q=%s",
        SearchEngineId.BRAVE to "https://search.brave.com/search?q=%s",
        SearchEngineId.PERPLEXITY to "https://www.perplexity.ai/search?q=%s",
    )

    fun templateFor(
        searchEngineId: SearchEngineId,
        customSearchUrl: String = "",
    ): String {
        if (searchEngineId == SearchEngineId.CUSTOM) {
            val validation = SearchEngineValidator.validateCustomTemplate(customSearchUrl)
            if (validation is CustomSearchValidationResult.Valid) {
                return validation.normalizedTemplate
            }
        }
        return presetTemplates[searchEngineId] ?: presetTemplates.getValue(SearchEngineId.GOOGLE)
    }

    fun buildSearchUrl(
        query: String,
        searchEngineId: SearchEngineId = SearchEngineId.GOOGLE,
        customSearchUrl: String = "",
    ): String {
        val template = templateFor(searchEngineId, customSearchUrl)
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name()).replace("+", "%20")
        return template.replace(SearchEngineValidator.QUERY_PLACEHOLDER, encoded)
    }

    fun faviconUrlFor(
        searchEngineId: SearchEngineId,
        customSearchUrl: String = "",
    ): String {
        val template = templateFor(searchEngineId, customSearchUrl)
        val probe = template.replace(SearchEngineValidator.QUERY_PLACEHOLDER, "test")
        return LoreUrlUtils.deriveDefaultFaviconUrl(probe)
            ?: "https://www.google.com/favicon.ico"
    }

    /**
     * Parses [url] against the configured custom template and known search engine formats
     * (following Firefox for Android's search-term extraction rules).
     *
     * Returns `null` when [url] is not a search results URL or contains no non-blank query term.
     */
    fun parseSearchUrl(
        url: String,
        searchEngineId: SearchEngineId = SearchEngineId.GOOGLE,
        customSearchUrl: String = "",
    ): ParsedSearchUrl? {
        if (!LoreUrlUtils.isHttpOrHttpsUrl(url)) return null
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val rawHost = uri.host?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: return null
        val normalizedHost = rawHost.removePrefix("www.")
        val path = uri.path.orEmpty().ifEmpty { "/" }.trimEnd('/').ifEmpty { "/" }
        val rawQuery = uri.rawQuery.orEmpty()

        if (searchEngineId == SearchEngineId.CUSTOM) {
            parseAgainstCustomTemplate(
                uri = uri,
                normalizedHost = normalizedHost,
                path = path,
                rawQuery = rawQuery,
                customSearchUrl = customSearchUrl,
            )?.let { return it }
        }

        if (rawQuery.isBlank()) return null

        val knownMatch = matchKnownSearchEngine(normalizedHost = normalizedHost, path = path)
        if (knownMatch != null) {
            for (paramName in knownMatch.queryParams) {
                val decoded = extractQueryParam(rawQuery = rawQuery, paramName = paramName)
                if (!decoded.isNullOrBlank()) {
                    val favicon = knownMatch.engineId?.let { faviconUrlFor(it) }
                        ?: LoreUrlUtils.deriveDefaultFaviconUrl(url)
                        ?: "https://$rawHost/favicon.ico"
                    return ParsedSearchUrl(
                        query = decoded,
                        searchEngineId = knownMatch.engineId,
                        faviconUrl = favicon,
                    )
                }
            }
        }
        return null
    }

    private fun parseAgainstCustomTemplate(
        uri: URI,
        normalizedHost: String,
        path: String,
        rawQuery: String,
        customSearchUrl: String,
    ): ParsedSearchUrl? {
        val valid = SearchEngineValidator.validateCustomTemplate(customSearchUrl)
            as? CustomSearchValidationResult.Valid ?: return null
        val sentinel = "__LORE_SEARCH_TERM__"
        val probeUri = runCatching {
            URI(valid.normalizedTemplate.replace(SearchEngineValidator.QUERY_PLACEHOLDER, sentinel))
        }.getOrNull() ?: return null
        val templateHost = probeUri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return null
        if (normalizedHost != templateHost) return null
        val templatePath = probeUri.path.orEmpty().ifEmpty { "/" }.trimEnd('/').ifEmpty { "/" }

        val templateQuery = probeUri.rawQuery.orEmpty()
        val queryParamName = templateQuery
            .split('&')
            .firstNotNullOfOrNull { pair ->
                val eq = pair.indexOf('=')
                if (eq > 0 && pair.substring(eq + 1) == sentinel) {
                    pair.substring(0, eq)
                } else {
                    null
                }
            }

        val rawExtracted = if (queryParamName != null) {
            if (path != templatePath) return null
            extractQueryParam(rawQuery = rawQuery, paramName = queryParamName)
        } else if (templatePath.contains(sentinel)) {
            extractPathParam(actualPath = path, templatePath = templatePath, sentinel = sentinel)
        } else {
            null
        }
        val extractedQuery = rawExtracted?.takeIf { it.isNotBlank() } ?: return null

        return ParsedSearchUrl(
            query = extractedQuery,
            searchEngineId = SearchEngineId.CUSTOM,
            faviconUrl = LoreUrlUtils.deriveDefaultFaviconUrl(uri.toString())
                ?: faviconUrlFor(SearchEngineId.CUSTOM, customSearchUrl),
        )
    }

    private fun extractPathParam(
        actualPath: String,
        templatePath: String,
        sentinel: String,
    ): String? {
        val sentinelIndex = templatePath.indexOf(sentinel)
        if (sentinelIndex < 0) return null
        val prefix = templatePath.substring(0, sentinelIndex)
        val suffix = templatePath.substring(sentinelIndex + sentinel.length)
        if (!actualPath.startsWith(prefix) || !actualPath.endsWith(suffix)) return null
        val rawValue = actualPath.substring(prefix.length, actualPath.length - suffix.length)
        if (rawValue.isBlank() || (suffix.isEmpty() && rawValue.contains('/'))) return null
        return runCatching {
            URLDecoder.decode(rawValue, Charsets.UTF_8.name())
        }.getOrElse { rawValue.replace('+', ' ') }.trim()
    }

    private fun matchKnownSearchEngine(
        normalizedHost: String,
        path: String,
    ): KnownSearchEngineSpec? = when {
        GOOGLE_HOST_REGEX.matches(normalizedHost) && (path == "/search" || path == "/") ->
            KnownSearchEngineSpec(SearchEngineId.GOOGLE, listOf("q"))

        (normalizedHost == "duckduckgo.com" || normalizedHost == "html.duckduckgo.com" || normalizedHost == "lite.duckduckgo.com") &&
            (path == "/" || path == "/html" || path == "/lite") ->
            KnownSearchEngineSpec(SearchEngineId.DUCKDUCKGO, listOf("q"))

        normalizedHost == "kagi.com" && path == "/search" ->
            KnownSearchEngineSpec(SearchEngineId.KAGI, listOf("q"))

        normalizedHost == "search.brave.com" && (path == "/search" || path == "/images" || path == "/news" || path == "/videos") ->
            KnownSearchEngineSpec(SearchEngineId.BRAVE, listOf("q"))

        normalizedHost == "perplexity.ai" && (path == "/search" || path.startsWith("/search/")) ->
            KnownSearchEngineSpec(SearchEngineId.PERPLEXITY, listOf("q"))

        normalizedHost == "bing.com" && path == "/search" ->
            KnownSearchEngineSpec(null, listOf("q"))

        (normalizedHost == "search.yahoo.com" || normalizedHost.endsWith(".search.yahoo.com")) && path.startsWith("/search") ->
            KnownSearchEngineSpec(null, listOf("p"))

        normalizedHost == "ecosia.org" && path == "/search" ->
            KnownSearchEngineSpec(null, listOf("q"))

        normalizedHost == "startpage.com" && (path == "/sp/search" || path == "/do/search") ->
            KnownSearchEngineSpec(null, listOf("query", "q"))

        normalizedHost == "qwant.com" && path == "/" ->
            KnownSearchEngineSpec(null, listOf("q"))

        else -> null
    }

    private fun extractQueryParam(
        rawQuery: String,
        paramName: String,
    ): String? {
        for (segment in rawQuery.split('&')) {
            if (segment.isEmpty()) continue
            val eqIndex = segment.indexOf('=')
            val key = if (eqIndex >= 0) segment.substring(0, eqIndex) else segment
            if (key != paramName) continue
            val rawValue = if (eqIndex >= 0) segment.substring(eqIndex + 1) else ""
            val decoded = runCatching {
                URLDecoder.decode(rawValue, Charsets.UTF_8.name())
            }.getOrElse { rawValue.replace('+', ' ') }
            return decoded.trim()
        }
        return null
    }

    private data class KnownSearchEngineSpec(
        val engineId: SearchEngineId?,
        val queryParams: List<String>,
    )

    private val GOOGLE_HOST_REGEX = Regex("""^google\.[a-z]{2,3}(\.[a-z]{2})?$""")
}
