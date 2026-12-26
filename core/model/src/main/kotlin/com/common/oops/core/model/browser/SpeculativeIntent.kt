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
package com.common.oops.core.model.browser

/**
 * Typed, single-candidate user-intent signal for balanced speculative pre-warming.
 *
 * Callers emit at most one winning/top candidate in normal mode. URL-bearing intents must
 * be dropped when the active session is private; private-mode isolation is enforced again
 * at the browser engine/coordinator boundary.
 */
sealed interface SpeculativeIntent {
    val url: String? get() = null

    data class RelaunchOrigin(override val url: String) : SpeculativeIntent

    data class SearchSuggestion(override val url: String) : SpeculativeIntent

    data class InlineAutocomplete(override val url: String) : SpeculativeIntent

    data class BookmarkOrHistoryTopHit(override val url: String) : SpeculativeIntent

    data class ClipboardUrl(override val url: String) : SpeculativeIntent

    data class PrewarmSession(
        val isPrivate: Boolean,
        val isDesktopMode: Boolean,
    ) : SpeculativeIntent

    companion object {
        fun isHttpOrHttpsUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
            val parsed = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
            val scheme = parsed.scheme?.lowercase() ?: return false
            if (scheme != "http" && scheme != "https") return false
            return !parsed.host.isNullOrBlank()
        }
    }
}
