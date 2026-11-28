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

import com.common.lore.core.model.data.SearchEngineId
import java.net.URI
import java.net.URLEncoder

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
        val uri = runCatching { URI(probe) }.getOrNull()
        val scheme = uri?.scheme?.takeIf { it.isNotBlank() } ?: "https"
        val authority = uri?.authority?.takeIf { it.isNotBlank() }
        return if (authority != null) {
            "$scheme://$authority/favicon.ico"
        } else {
            "https://www.google.com/favicon.ico"
        }
    }
}
