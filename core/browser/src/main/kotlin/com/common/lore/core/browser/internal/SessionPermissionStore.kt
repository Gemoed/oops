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
package com.common.lore.core.browser.internal

import com.common.lore.core.model.browser.PermissionDecision
import com.common.lore.core.model.browser.SitePermissionType
import java.net.URI
import java.util.concurrent.ConcurrentHashMap

internal data class SitePermissionKey(
    val origin: String,
    val type: SitePermissionType,
)

/**
 * In-memory session-scoped store caching per-origin site permission decisions until app exit.
 */
internal class SessionPermissionStore {

    private val decisions = ConcurrentHashMap<SitePermissionKey, PermissionDecision>()

    fun getDecision(origin: String, type: SitePermissionType): PermissionDecision? = decisions[SitePermissionKey(origin, type)]

    fun getGroupDecision(origin: String, types: Set<SitePermissionType>): PermissionDecision? {
        if (types.isEmpty()) return null
        val mapped = types.map { decisions[SitePermissionKey(origin, it)] }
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
    ) {
        types.forEach { type ->
            decisions[SitePermissionKey(origin, type)] = decision
        }
    }

    fun removeDecision(origin: String, type: SitePermissionType) {
        decisions.remove(SitePermissionKey(origin, type))
    }

    fun clear() {
        decisions.clear()
    }

    companion object {
        fun extractOrigin(uri: String?): String {
            if (uri.isNullOrBlank()) return ""
            return runCatching {
                val parsed = URI(uri)
                val scheme = parsed.scheme
                val host = parsed.host
                if (!scheme.isNullOrBlank() && !host.isNullOrBlank()) {
                    if (parsed.port != -1) "$scheme://$host:${parsed.port}" else "$scheme://$host"
                } else {
                    uri
                }
            }.getOrDefault(uri)
        }
    }
}
