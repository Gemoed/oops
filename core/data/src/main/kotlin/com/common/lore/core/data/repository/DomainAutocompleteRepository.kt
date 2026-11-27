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
package com.common.lore.core.data.repository

import com.common.lore.core.model.browser.UrlAutocompleteResult
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves inline domain autocompletion from visited history URLs and bundled top domains.
 */
@Singleton
class DomainAutocompleteRepository @Inject constructor() {
    fun autocomplete(
        input: String,
        historyUrls: List<String> = emptyList(),
    ): UrlAutocompleteResult? {
        if (input.isEmpty() || input.contains(' ')) return null
        val trimmed = input.lowercase()
        val hasWwwPrefix = trimmed.startsWith("www.")
        val normalized = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .let { if (hasWwwPrefix) it else it.removePrefix("www.") }
        if (normalized.length < 2 || normalized.contains('/')) return null

        val historyDomains = historyUrls.asSequence()
            .mapNotNull(::extractHost)
            .distinct()

        val candidate = (historyDomains + TOP_DOMAINS.asSequence())
            .firstOrNull { domain ->
                val comparable = if (hasWwwPrefix) domain else domain.removePrefix("www.")
                comparable.startsWith(normalized) && comparable.length > normalized.length
            } ?: return null

        val comparableCandidate = if (hasWwwPrefix) candidate else candidate.removePrefix("www.")
        val suffix = comparableCandidate.removePrefix(normalized) + "/"
        return UrlAutocompleteResult(
            input = input,
            completedUrl = "https://$comparableCandidate/",
            completionSuffix = suffix,
        )
    }

    private fun extractHost(url: String): String? = runCatching {
        URI(url).host?.lowercase()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private companion object {
        val TOP_DOMAINS = listOf(
            "google.com",
            "youtube.com",
            "wikipedia.org",
            "github.com",
            "mozilla.org",
            "reddit.com",
            "stackoverflow.com",
            "duckduckgo.com",
            "kagi.com",
            "brave.com",
            "amazon.com",
            "nytimes.com",
            "developer.android.com",
            "kotlinlang.org",
            "archive.org",
            "mozilla.cloudflare-dns.com",
            "openstreetmap.org",
            "proton.me",
            "signal.org",
        )
    }
}
