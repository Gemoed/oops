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
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.model.browser.UrlAutocompleteResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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
        val strippedWww: String = rawHost.removePrefix("www."),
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
        val trimmed = input.lowercase()
        val hasWwwPrefix = trimmed.startsWith("www.")
        val normalized = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .let { if (hasWwwPrefix) it else it.removePrefix("www.") }
        if (normalized.length < 2 || normalized.contains('/')) return null

        val historyDomains = if (!useHistoryDomains) {
            emptyList()
        } else if (historyUrls.isNotEmpty()) {
            resolveCachedDomains(historyUrls)
        } else {
            preindexedHistoryDomains
        }

        val candidate = findFirstMatch(historyDomains, normalized, hasWwwPrefix)
            ?: findFirstMatch(INDEXED_TOP_DOMAINS, normalized, hasWwwPrefix)
            ?: return null

        val comparableCandidate = if (hasWwwPrefix) candidate.rawHost else candidate.strippedWww
        val suffix = comparableCandidate.removePrefix(normalized) + "/"
        return UrlAutocompleteResult(
            input = input,
            completedUrl = "https://$comparableCandidate/",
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

    private fun indexUrls(urls: Sequence<String>): List<IndexedDomain> = urls
        .mapNotNull(OopsUrlUtils::extractHost)
        .map { it.lowercase() }
        .distinct()
        .map { IndexedDomain(it) }
        .toList()

    private fun findFirstMatch(
        domains: List<IndexedDomain>,
        normalized: String,
        hasWwwPrefix: Boolean,
    ): IndexedDomain? {
        for (entry in domains) {
            val comparable = if (hasWwwPrefix) entry.rawHost else entry.strippedWww
            if (comparable.startsWith(normalized) && comparable.length > normalized.length) {
                return entry
            }
        }
        return null
    }

    private companion object {
        const val PREINDEX_HISTORY_LIMIT = 200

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
