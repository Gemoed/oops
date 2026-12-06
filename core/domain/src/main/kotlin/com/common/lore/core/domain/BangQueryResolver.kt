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

import com.common.lore.core.model.data.ActiveBangSelection
import com.common.lore.core.model.data.BangCatalogSnapshot
import com.common.lore.core.model.data.BangCatalogSource
import com.common.lore.core.model.data.BangShortcut
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

/**
 * Pure domain resolver for Helium-compatible `!bang` shortcuts, porting `SplitKeywordFromInput`,
 * `{searchTerms}` substitution, empty-query origin fallback, and prefix/site-name suggestions.
 */
object BangQueryResolver {
    private val FEATURED_TRIGGERS = listOf(
        "w",
        "yt",
        "gh",
        "ddg",
        "chatgpt",
        "claude",
        "perplexity",
        "gemini",
    )

    data class ExtractedBang(
        val shortcut: BangShortcut,
        val remainingQuery: String,
    )

    /**
     * Scans `!` tokens left-to-right (at index 0 or immediately preceded by Unicode whitespace)
     * and returns the first token present in [catalog.byTrigger] along with the cleaned remaining
     * query. Unmatched `!` tokens are preserved untouched.
     */
    fun extractBang(
        rawInput: String,
        catalog: BangCatalogSnapshot,
    ): ExtractedBang? {
        if (catalog.source == BangCatalogSource.DISABLED || catalog.byTrigger.isEmpty()) {
            return null
        }
        val length = rawInput.length
        var index = 0
        while (index < length) {
            if (rawInput[index] == '!' && (index == 0 || rawInput[index - 1].isWhitespace())) {
                var end = index + 1
                while (end < length && !rawInput[end].isWhitespace()) {
                    end++
                }
                if (end > index + 1) {
                    val candidateTrigger = rawInput.substring(index + 1, end).lowercase(Locale.ROOT)
                    val shortcut = catalog.byTrigger[candidateTrigger]
                    if (shortcut != null) {
                        val remaining = stripMatchedToken(rawInput, index, end)
                        return ExtractedBang(shortcut = shortcut, remainingQuery = remaining)
                    }
                }
                index = end
            } else {
                index++
            }
        }
        return null
    }

    /**
     * Detects when the user just confirmed a leading `!trigger ` (e.g. `"!w "` or `"!w kotlin"`)
     * to convert the prefix into an inline [ActiveBangSelection] chip.
     */
    fun extractLeadingActivatedBang(
        rawInput: String,
        catalog: BangCatalogSnapshot,
    ): ExtractedBang? {
        if (catalog.source == BangCatalogSource.DISABLED || catalog.byTrigger.isEmpty()) {
            return null
        }
        val trimmedStart = rawInput.trimStart()
        if (!trimmedStart.startsWith('!')) return null
        val firstWhitespace = trimmedStart.indexOfFirst { it.isWhitespace() }
        if (firstWhitespace <= 1) return null
        val trigger = trimmedStart.substring(1, firstWhitespace).lowercase(Locale.ROOT)
        val shortcut = catalog.byTrigger[trigger] ?: return null
        val remaining = trimmedStart.substring(firstWhitespace + 1)
        return ExtractedBang(shortcut = shortcut, remainingQuery = remaining)
    }

    /**
     * Resolves the destination URL for [shortcut] and [remainingQuery]. When [remainingQuery] is
     * blank, returns the origin homepage (`scheme://host[:port]/`) so empty-query bangs never
     * submit unreplaced placeholders.
     */
    fun buildTargetUrl(
        shortcut: BangShortcut,
        remainingQuery: String,
    ): String {
        val trimmedQuery = remainingQuery.trim()
        if (trimmedQuery.isEmpty()) {
            return extractOriginUrl(shortcut.templateUrl)
        }
        val encoded = URLEncoder.encode(trimmedQuery, Charsets.UTF_8.name()).replace("+", "%20")
        return when {
            shortcut.templateUrl.contains("{{{s}}}") ->
                shortcut.templateUrl.replace("{{{s}}}", encoded)

            shortcut.templateUrl.contains("{searchTerms}") ->
                shortcut.templateUrl.replace("{searchTerms}", encoded)

            shortcut.templateUrl.contains("%s") ->
                shortcut.templateUrl.replace("%s", encoded)

            else -> shortcut.templateUrl
        }
    }

    @Volatile
    private var cachedIndexCatalog: BangCatalogSnapshot? = null

    @Volatile
    private var cachedPrefixIndex: BangPrefixIndex? = null

    private class BangPrefixIndex(shortcuts: List<BangShortcut>) {
        private val byOneChar: Map<Char, List<BangShortcut>>
        private val byTwoChars: Map<String, List<BangShortcut>>

        init {
            val oneCharMap = HashMap<Char, MutableList<BangShortcut>>(64)
            val twoCharMap = HashMap<String, MutableList<BangShortcut>>(512)
            for (shortcut in shortcuts) {
                val trigger = shortcut.trigger
                val siteLower = shortcut.siteName.lowercase(Locale.ROOT)
                val firstChars = HashSet<Char>(4)
                val twoCharPrefixes = HashSet<String>(4)

                if (trigger.isNotEmpty()) {
                    firstChars.add(trigger[0])
                    if (trigger.length >= 2) {
                        twoCharPrefixes.add(trigger.substring(0, 2))
                    }
                }
                var wordStart = true
                for (i in siteLower.indices) {
                    val ch = siteLower[i]
                    if (ch == ' ' || ch == '-' || ch == '_') {
                        wordStart = true
                    } else if (wordStart) {
                        firstChars.add(ch)
                        if (i + 1 < siteLower.length && siteLower[i + 1] != ' ' && siteLower[i + 1] != '-' && siteLower[i + 1] != '_') {
                            twoCharPrefixes.add(siteLower.substring(i, i + 2))
                        }
                        wordStart = false
                    }
                }

                for (c in firstChars) {
                    oneCharMap.getOrPut(c) { ArrayList() }.add(shortcut)
                }
                for (p in twoCharPrefixes) {
                    twoCharMap.getOrPut(p) { ArrayList() }.add(shortcut)
                }
            }
            byOneChar = oneCharMap
            byTwoChars = twoCharMap
        }

        fun candidatesFor(prefix: String): List<BangShortcut> {
            if (prefix.length >= 2) {
                return byTwoChars[prefix.substring(0, 2)].orEmpty()
            }
            if (prefix.length == 1) {
                return byOneChar[prefix[0]].orEmpty()
            }
            return emptyList()
        }
    }

    private fun indexFor(catalog: BangCatalogSnapshot): BangPrefixIndex {
        val existingCatalog = cachedIndexCatalog
        val existingIndex = cachedPrefixIndex
        if (existingCatalog === catalog && existingIndex != null) {
            return existingIndex
        }
        val built = BangPrefixIndex(catalog.shortcuts)
        cachedIndexCatalog = catalog
        cachedPrefixIndex = built
        return built
    }

    /**
     * Suggests matching `!bang` shortcuts when the active token starts with `!`.
     */
    fun suggestBangs(
        rawQuery: String,
        catalog: BangCatalogSnapshot,
        limit: Int = DEFAULT_SUGGESTION_LIMIT,
    ): List<BangShortcut> {
        if (limit <= 0 || catalog.source == BangCatalogSource.DISABLED || catalog.shortcuts.isEmpty()) {
            return emptyList()
        }
        val prefix = extractActiveBangPrefix(rawQuery) ?: return emptyList()
        if (prefix.isEmpty()) {
            return featuredSuggestions(catalog, limit)
        }

        val candidates = indexFor(catalog).candidatesFor(prefix)
        if (candidates.isEmpty()) return emptyList()

        val exactMatches = ArrayList<BangShortcut>()
        val prefixMatches = ArrayList<BangShortcut>()
        val siteNameMatches = ArrayList<BangShortcut>()
        val seenKeys = HashSet<Pair<String, String>>()

        fun addUnique(target: MutableList<BangShortcut>, shortcut: BangShortcut) {
            val key = shortcut.siteName.lowercase(Locale.ROOT) to shortcut.trigger
            if (seenKeys.add(key)) {
                target.add(shortcut)
            }
        }

        for (shortcut in candidates) {
            val trigger = shortcut.trigger
            val siteLower = shortcut.siteName.lowercase(Locale.ROOT)
            when {
                trigger == prefix -> addUnique(exactMatches, shortcut)
                trigger.startsWith(prefix) -> addUnique(prefixMatches, shortcut)
                matchesSiteNamePrefix(siteLower, prefix) -> addUnique(siteNameMatches, shortcut)
            }
        }

        val combined = ArrayList<BangShortcut>(limit)
        for (list in listOf(exactMatches, prefixMatches, siteNameMatches)) {
            for (item in list) {
                combined.add(item)
                if (combined.size >= limit) return combined
            }
        }
        return combined
    }

    /**
     * Returns `true` when remote OpenSearch suggestions MUST be suppressed to prevent leaking
     * `!bang` shortcuts or private bang queries to the default search engine.
     */
    fun shouldSuppressOpenSearch(
        rawQuery: String,
        activeBang: ActiveBangSelection?,
        catalog: BangCatalogSnapshot,
    ): Boolean {
        if (activeBang != null) return true
        if (catalog.source == BangCatalogSource.DISABLED) return false
        if (rawQuery.trimStart().startsWith('!')) return true
        if (extractActiveBangPrefix(rawQuery) != null) return true
        return extractBang(rawQuery, catalog) != null
    }

    /**
     * Strips the active `!prefix` token (leading or trailing) when a user taps a bang suggestion
     * so only the remaining query terms remain in the input field beside the active bang chip.
     */
    fun stripActiveBangToken(rawQuery: String): String {
        val trimmedStart = rawQuery.trimStart()
        if (trimmedStart.isEmpty()) return ""
        val lastWhitespaceIndex = trimmedStart.indexOfLast { it.isWhitespace() }
        val activeToken = if (lastWhitespaceIndex == -1) {
            trimmedStart
        } else {
            trimmedStart.substring(lastWhitespaceIndex + 1)
        }
        if (!activeToken.startsWith('!')) return rawQuery
        return if (lastWhitespaceIndex == -1) {
            ""
        } else {
            trimmedStart.substring(0, lastWhitespaceIndex + 1)
        }
    }

    internal fun extractActiveBangPrefix(rawQuery: String): String? {
        val trimmedStart = rawQuery.trimStart()
        if (trimmedStart.isEmpty()) return null
        val lastWhitespaceIndex = trimmedStart.indexOfLast { it.isWhitespace() }
        val activeToken = if (lastWhitespaceIndex == -1) {
            trimmedStart
        } else {
            trimmedStart.substring(lastWhitespaceIndex + 1)
        }
        if (!activeToken.startsWith('!')) return null
        return activeToken.substring(1).lowercase(Locale.ROOT)
    }

    private fun featuredSuggestions(
        catalog: BangCatalogSnapshot,
        limit: Int,
    ): List<BangShortcut> {
        val result = ArrayList<BangShortcut>(limit)
        val seenSites = HashSet<String>()
        for (trigger in FEATURED_TRIGGERS) {
            val shortcut = catalog.byTrigger[trigger] ?: continue
            if (seenSites.add(shortcut.siteName.lowercase(Locale.ROOT))) {
                result.add(shortcut)
                if (result.size >= limit) return result
            }
        }
        for (shortcut in catalog.shortcuts) {
            if (seenSites.add(shortcut.siteName.lowercase(Locale.ROOT))) {
                result.add(shortcut)
                if (result.size >= limit) return result
            }
        }
        return result
    }

    private fun matchesSiteNamePrefix(siteLower: String, prefix: String): Boolean {
        if (siteLower.startsWith(prefix)) return true
        val words = siteLower.split(' ', '-', '_')
        return words.any { it.startsWith(prefix) }
    }

    private fun stripMatchedToken(
        rawInput: String,
        bangStart: Int,
        bangEnd: Int,
    ): String {
        val before = rawInput.substring(0, bangStart)
        val after = rawInput.substring(bangEnd)
        val cleanedAfter = if (after.isNotEmpty() && after[0].isWhitespace()) {
            after.substring(1).trimStart()
        } else {
            after
        }
        val cleanedBefore = if (
            cleanedAfter.isEmpty() &&
            before.isNotEmpty() &&
            before.last().isWhitespace()
        ) {
            before.dropLast(1)
        } else {
            before
        }
        return (cleanedBefore + cleanedAfter).trim()
    }

    private fun extractOriginUrl(templateUrl: String): String {
        val probe = templateUrl
            .replace("{{{s}}}", "x")
            .replace("{searchTerms}", "x")
            .replace("%s", "x")
        val uri = runCatching { URI(probe) }.getOrNull()
        if (uri != null && !uri.scheme.isNullOrBlank() && !uri.authority.isNullOrBlank()) {
            return "${uri.scheme}://${uri.authority}/"
        }
        return templateUrl
    }

    const val DEFAULT_SUGGESTION_LIMIT = 8
}
