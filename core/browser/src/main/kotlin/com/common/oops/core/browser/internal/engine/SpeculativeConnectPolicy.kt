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
package com.common.oops.core.browser.internal.engine

import com.common.oops.core.model.browser.SpeculativeIntent
import java.net.URI
import java.util.Locale

/**
 * Central policy gate for balanced, user-intent-driven speculative connections.
 *
 * Enforces single-candidate evaluation, normal-mode-only operation, http/https scheme
 * validation, per-origin deduplication cooldown, and policy-change invalidation.
 */
internal class SpeculativeConnectPolicy(
    private val cooldownMs: Long = DEFAULT_ORIGIN_COOLDOWN_MS,
    private val clockMs: () -> Long = System::currentTimeMillis,
) {
    data class Decision(
        val allowed: Boolean,
        val targetUrl: String? = null,
        val origin: String? = null,
        val reason: String = "",
    )

    private val lock = Any()
    private val lastAcceptedAtByOrigin = HashMap<String, Long>()

    @Volatile
    private var policyGeneration: Long = 0L

    fun currentGeneration(): Long = policyGeneration

    /** Evaluates [intent] without mutating cooldown state. */
    fun evaluate(
        intent: SpeculativeIntent,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): Decision {
        if (intent is SpeculativeIntent.PrewarmSession) {
            if (isPrivate != intent.isPrivate || isDesktopMode != intent.isDesktopMode) {
                return Decision(allowed = false, reason = "speculative session mode mismatch")
            }
            return Decision(allowed = true, reason = "matched speculative session mode")
        }
        if (isPrivate) {
            return Decision(allowed = false, reason = "private mode forbids speculative connections")
        }
        val url = intent.url?.trim().orEmpty()
        if (url.isEmpty()) {
            return Decision(allowed = false, reason = "missing speculative URL")
        }
        if (!SpeculativeIntent.isHttpOrHttpsUrl(url)) {
            return Decision(allowed = false, reason = "unsupported speculative URL scheme")
        }
        val origin = originOf(url) ?: return Decision(allowed = false, reason = "invalid speculative origin")
        val now = clockMs()
        val generation = policyGeneration
        synchronized(lock) {
            if (generation != policyGeneration) {
                return Decision(allowed = false, reason = "policy changed")
            }
            val last = lastAcceptedAtByOrigin[origin]
            if (last != null) {
                val elapsed = now - last
                if (elapsed in 0 until cooldownMs) {
                    return Decision(allowed = false, origin = origin, reason = "origin cooldown active")
                }
            }
        }
        return Decision(allowed = true, targetUrl = url, origin = origin)
    }

    /** Evaluates and, when allowed for a URL-bearing intent, records the origin cooldown stamp. */
    fun accept(
        intent: SpeculativeIntent,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): Decision {
        val decision = evaluate(intent, isPrivate, isDesktopMode)
        if (!decision.allowed || decision.origin == null) return decision
        val now = clockMs()
        val generation = policyGeneration
        synchronized(lock) {
            if (generation != policyGeneration) {
                return Decision(allowed = false, origin = decision.origin, reason = "policy changed")
            }
            lastAcceptedAtByOrigin[decision.origin] = now
        }
        return decision
    }

    fun isAllowed(
        intent: SpeculativeIntent,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): Boolean = evaluate(intent, isPrivate, isDesktopMode).allowed

    fun allow(
        intent: SpeculativeIntent,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): Boolean = isAllowed(intent, isPrivate, isDesktopMode)

    /** Convenience for URL string callers (e.g. legacy speculative URL argument). */
    fun acceptUrl(
        url: String,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
        intentFactory: (String) -> SpeculativeIntent = { SpeculativeIntent.SearchSuggestion(it) },
    ): Decision = accept(intentFactory(url), isPrivate, isDesktopMode)

    /** Clears cooldown state and invalidates in-flight decisions after policy changes. */
    fun onPolicyChanged() {
        synchronized(lock) {
            policyGeneration += 1L
            lastAcceptedAtByOrigin.clear()
        }
    }

    fun clear() {
        synchronized(lock) {
            lastAcceptedAtByOrigin.clear()
        }
    }

    companion object {
        const val DEFAULT_ORIGIN_COOLDOWN_MS = 2_000L

        fun originOf(url: String): String? {
            val trimmed = url.trim()
            if (!SpeculativeIntent.isHttpOrHttpsUrl(trimmed)) return null
            val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
            val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return null
            val host = parsed.host?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: return null
            val port = parsed.port
            val defaultPort = (scheme == "http" && port == 80) || (scheme == "https" && port == 443)
            return if (port > 0 && !defaultPort) "$scheme://$host:$port" else "$scheme://$host"
        }
    }
}
