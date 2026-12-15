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
package com.common.oops.core.data.repository

import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.model.browser.UrlAutocompleteResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.net.URI
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves inline domain autocompletion from pre-indexed visited history domains and bundled
 * top domains without running `URI(url)` across all history rows on each keystroke.
 */
@Singleton
class DomainAutocompleteRepository private constructor(
    historyRepository: HistoryRepository?,
    ioDispatcher: CoroutineDispatcher?,
    appScope: CoroutineScope?,
    preindexEnabled: Boolean,
) {
    private data class IndexedDomain(
        val rawHost: String,
        val strippedHost: String = stripCommonSubdomains(rawHost),
        val portSuffix: String = "",
        val rawAuthority: String = rawHost + portSuffix,
        val strippedAuthority: String = strippedHost + portSuffix,
        val rawAuthorityAndPath: String = rawAuthority,
        val strippedAuthorityAndPath: String = strippedAuthority,
        val scheme: String = "https",
    )

    @Inject
    constructor(
        historyRepository: HistoryRepository,
        @Dispatcher(OopsDispatchers.IO) ioDispatcher: CoroutineDispatcher,
        @ApplicationScope appScope: CoroutineScope,
    ) : this(
        historyRepository = historyRepository,
        ioDispatcher = ioDispatcher,
        appScope = appScope,
        preindexEnabled = true,
    )

    constructor() : this(
        historyRepository = null,
        ioDispatcher = null,
        appScope = null,
        preindexEnabled = false,
    )

    private class HistoryDomainCache(
        val sourceUrls: List<String>,
        val extractedDomains: List<IndexedDomain>,
    )

    @Volatile
    private var preindexedHistoryDomains: List<IndexedDomain> = emptyList()

    @Volatile
    private var historyDomainCache: HistoryDomainCache? = null

    init {
        if (historyRepository != null && ioDispatcher != null && appScope != null) {
            appScope.launch {
                historyRepository.observeHistory(query = "", limit = PREINDEX_HISTORY_LIMIT)
                    .map { entries ->
                        indexUrls(entries.asSequence().map { it.url })
                    }
                    .flowOn(ioDispatcher)
                    .collect { indexed ->
                        preindexedHistoryDomains = indexed
                    }
            }
        }
    }

    fun autocomplete(
        input: String,
        historyUrls: List<String> = emptyList(),
        useHistoryDomains: Boolean = true,
    ): UrlAutocompleteResult? {
        if (input.isEmpty() || input.contains(' ')) return null
        val trimmed = input.lowercase(Locale.US)
        val sansScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
        val hasExplicitSubdomain = COMMON_SUBDOMAINS.any { sansScheme.startsWith(it) }
        val normalized = if (hasExplicitSubdomain) {
            sansScheme
        } else {
            stripCommonSubdomains(sansScheme)
        }
        if (normalized.length < 2) return null

        val hasPathQuery = normalized.contains('/')
        val hasPortQuery = !hasPathQuery && normalized.contains(':')

        val historyDomains = if (!useHistoryDomains) {
            emptyList()
        } else if (historyUrls.isNotEmpty()) {
            resolveCachedDomains(historyUrls)
        } else {
            preindexedHistoryDomains
        }

        val candidate = findFirstMatch(
            domains = historyDomains,
            normalized = normalized,
            hasExplicitSubdomain = hasExplicitSubdomain,
            hasPathQuery = hasPathQuery,
            hasPortQuery = hasPortQuery,
        ) ?: findFirstMatch(
            domains = INDEXED_TOP_DOMAINS,
            normalized = normalized,
            hasExplicitSubdomain = hasExplicitSubdomain,
            hasPathQuery = hasPathQuery,
            hasPortQuery = hasPortQuery,
        ) ?: return null

        val comparableCandidate = candidate.comparableValue(
            useRaw = hasExplicitSubdomain,
            hasPathQuery = hasPathQuery,
            hasPortQuery = hasPortQuery,
        )
        val trailingSlash = if (hasPathQuery) "" else "/"
        val suffix = comparableCandidate.removePrefix(normalized) + trailingSlash
        return UrlAutocompleteResult(
            input = input,
            completedUrl = "${candidate.scheme}://$comparableCandidate$trailingSlash",
            completionSuffix = suffix,
        )
    }

    private fun resolveCachedDomains(historyUrls: List<String>): List<IndexedDomain> {
        val current = historyDomainCache
        if (current != null && current.sourceUrls == historyUrls) {
            return current.extractedDomains
        }
        val indexed = indexUrls(historyUrls.asSequence())
        historyDomainCache = HistoryDomainCache(
            sourceUrls = historyUrls,
            extractedDomains = indexed,
        )
        return indexed
    }

    private fun indexUrls(urls: Sequence<String>): List<IndexedDomain> {
        val seenSegments = HashSet<String>()
        val result = mutableListOf<IndexedDomain>()
        for (raw in urls) {
            val indexed = parseIndexedDomain(raw) ?: continue
            val dedupKey = "${indexed.rawAuthorityAndPath}|${indexed.scheme}"
            if (seenSegments.add(dedupKey)) {
                result += indexed
            }
        }
        return result
    }

    private fun findFirstMatch(
        domains: List<IndexedDomain>,
        normalized: String,
        hasExplicitSubdomain: Boolean,
        hasPathQuery: Boolean,
        hasPortQuery: Boolean,
    ): IndexedDomain? {
        for (entry in domains) {
            val comparable = entry.comparableValue(
                useRaw = hasExplicitSubdomain,
                hasPathQuery = hasPathQuery,
                hasPortQuery = hasPortQuery,
            )
            if (comparable.startsWith(normalized) && comparable.length > normalized.length) {
                return entry
            }
        }
        return null
    }

    private fun IndexedDomain.comparableValue(
        useRaw: Boolean,
        hasPathQuery: Boolean,
        hasPortQuery: Boolean,
    ): String = when {
        hasPathQuery -> if (useRaw) rawAuthorityAndPath else strippedAuthorityAndPath
        hasPortQuery -> if (useRaw) rawAuthority else strippedAuthority
        else -> if (useRaw) rawHost else strippedHost
    }

    private fun parseIndexedDomain(rawUrl: String): IndexedDomain? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.US)?.takeIf { it == "http" || it == "https" } ?: "https"
        val host = uri.host?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: return null
        val stripped = stripCommonSubdomains(host)
        val portSuffix = if (uri.port > 0) ":${uri.port}" else ""
        val path = uri.rawPath?.takeIf { it.isNotEmpty() && it != "/" }.orEmpty()
        val rawAuthority = host + portSuffix
        val strippedAuthority = stripped + portSuffix
        return IndexedDomain(
            rawHost = host,
            strippedHost = stripped,
            portSuffix = portSuffix,
            rawAuthority = rawAuthority,
            strippedAuthority = strippedAuthority,
            rawAuthorityAndPath = rawAuthority + path,
            strippedAuthorityAndPath = strippedAuthority + path,
            scheme = scheme,
        )
    }

    private companion object {
        const val PREINDEX_HISTORY_LIMIT = 200
        val COMMON_SUBDOMAINS = listOf("www.", "mobile.", "m.")

        fun stripCommonSubdomains(host: String): String {
            for (prefix in COMMON_SUBDOMAINS) {
                if (host.startsWith(prefix) && host.length > prefix.length) {
                    return host.substring(prefix.length)
                }
            }
            return host
        }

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

        val INDEXED_TOP_DOMAINS = TOP_DOMAINS.map { IndexedDomain(it) }
    }
}
