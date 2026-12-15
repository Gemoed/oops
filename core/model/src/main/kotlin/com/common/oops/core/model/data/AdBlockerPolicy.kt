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
package com.common.oops.core.model.data

/**
 * Immutable ad-blocker policy synchronized between user preferences and the browser engine.
 */
data class AdBlockerPolicy(
    val globalEnabled: Boolean = true,
    val allowlistedHosts: Set<String> = emptySet(),
    val enabledOverrideHosts: Set<String> = emptySet(),
) {
    /**
     * Returns whether ad blocking is active for [host] under this policy.
     */
    fun isBlockingEnabledForHost(host: String): Boolean {
        val normalizedHost = normalizeHost(host)
        if (normalizedHost.isBlank()) return globalEnabled
        return if (globalEnabled) {
            normalizedHost !in allowlistedHosts
        } else {
            normalizedHost in enabledOverrideHosts
        }
    }

    /**
     * Returns a copy of this policy with per-site ad blocking updated for [host].
     */
    fun withSiteEnabled(host: String, enabled: Boolean): AdBlockerPolicy {
        val normalizedHost = normalizeHost(host)
        if (normalizedHost.isBlank()) return this
        return if (globalEnabled) {
            val updated = if (enabled) allowlistedHosts - normalizedHost else allowlistedHosts + normalizedHost
            copy(allowlistedHosts = updated)
        } else {
            val updated = if (enabled) enabledOverrideHosts + normalizedHost else enabledOverrideHosts - normalizedHost
            copy(enabledOverrideHosts = updated)
        }
    }

    companion object {
        /**
         * Normalizes a host string for case-insensitive allowlist/override matching.
         */
        fun normalizeHost(host: String): String = host.trim().lowercase()
    }
}
