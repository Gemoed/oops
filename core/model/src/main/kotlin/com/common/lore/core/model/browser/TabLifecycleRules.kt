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
package com.common.lore.core.model.browser

/**
 * Pure lifecycle time boundaries shared across persistence cleanup (`:core:data`) and tab
 * partitioning (`:core:domain`).
 */
object TabLifecycleRules {
    const val ARCHIVE_INACTIVITY_MS: Long = 86_400_000L // 24 hours
    const val ARCHIVED_EXPIRATION_MS: Long = 2_592_000_000L // 30 days

    fun lastActiveTime(createdAtEpochMs: Long, lastAccessedAtEpochMs: Long): Long = maxOf(lastAccessedAtEpochMs, createdAtEpochMs)

    fun isExpired(
        createdAtEpochMs: Long,
        lastAccessedAtEpochMs: Long,
        isSelected: Boolean,
        nowEpochMs: Long,
    ): Boolean {
        if (isSelected) return false
        return nowEpochMs - lastActiveTime(createdAtEpochMs, lastAccessedAtEpochMs) > ARCHIVED_EXPIRATION_MS
    }
}
