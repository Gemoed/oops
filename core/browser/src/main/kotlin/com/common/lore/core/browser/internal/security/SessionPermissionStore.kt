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
package com.common.lore.core.browser.internal.security

import com.common.lore.core.model.browser.PermissionDecision
import com.common.lore.core.model.browser.SitePermissionType
import java.net.URI
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory session-scoped store partitioning per-origin site permission decisions by
 * `(origin, type, isPrivate)` with fail-closed origin normalization.
 */
internal class SessionPermissionStore {

    private val records = ConcurrentHashMap<SitePermissionKey, SessionPermissionRecord>()

    fun getDecision(
        origin: String,
        type: SitePermissionType,
        isPrivate: Boolean = false,
    ): PermissionDecision? {
        val normalized = extractOrigin(origin)
        if (normalized.isEmpty()) return null
        return records[SitePermissionKey(normalized, type, isPrivate)]?.decision
    }

    fun getGroupDecision(
        origin: String,
        types: Set<SitePermissionType>,
        isPrivate: Boolean = false,
    ): PermissionDecision? {
        if (types.isEmpty()) return null
        val normalized = extractOrigin(origin)
        if (normalized.isEmpty()) return null
        val mapped = types.map { records[SitePermissionKey(normalized, it, isPrivate)]?.decision }
        if (mapped.any { it == PermissionDecision.DENY }) {
            return PermissionDecision.DENY
        }
        if (mapped.all { it == PermissionDecision.ALLOW }) {
            return PermissionDecision.ALLOW
        }
        return null
    }

    fun setDecisions(
        origin: String,
        types: Set<SitePermissionType>,
        decision: PermissionDecision,
        isPrivate: Boolean = false,
        isTemporary: Boolean = false,
    ) {
        val normalized = extractOrigin(origin)
        if (normalized.isEmpty()) return
        types.forEach { type ->
            records[SitePermissionKey(normalized, type, isPrivate)] = SessionPermissionRecord(
                origin = normalized,
                type = type,
                isPrivate = isPrivate,
                decision = decision,
                isTemporary = isTemporary,
            )
        }
    }

    fun removeDecision(
        origin: String,
        type: SitePermissionType,
        isPrivate: Boolean = false,
    ) {
        val normalized = extractOrigin(origin)
        if (normalized.isEmpty()) return
        records.remove(SitePermissionKey(normalized, type, isPrivate))
    }

    fun clearTemporaryPermissions(isPrivate: Boolean? = null) {
        records.entries.removeIf { (_, record) ->
            record.isTemporary && (isPrivate == null || record.isPrivate == isPrivate)
        }
    }

    fun clearPrivateSessionPermissions() {
        records.entries.removeIf { (_, record) -> record.isPrivate }
    }

    fun clear() {
        records.clear()
    }

    companion object {
        private val SUPPORTED_ORIGIN_SCHEMES = setOf("http", "https")

        /**
         * Normalizes [uri] into a canonical lowercase `scheme://host[:port]` origin, failing
         * closed (returning `""`) for opaque, non-HTTP(S), or hostless URLs.
         */
        fun extractOrigin(uri: String?): String {
            if (uri.isNullOrBlank()) return ""
            return runCatching {
                val parsed = URI(uri.trim())
                val scheme = parsed.scheme?.lowercase(Locale.ROOT)?.takeIf { it in SUPPORTED_ORIGIN_SCHEMES }
                    ?: return ""
                val host = parsed.host?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
                    ?: return ""
                if (parsed.port != -1) "$scheme://$host:${parsed.port}" else "$scheme://$host"
            }.getOrDefault("")
        }
    }
}
