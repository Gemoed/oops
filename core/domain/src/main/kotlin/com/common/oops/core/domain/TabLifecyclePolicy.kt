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
package com.common.oops.core.domain

import com.common.oops.core.model.browser.TabLifecycleRules
import com.common.oops.core.model.browser.TabSummary

/**
 * Classification of an open normal tab under configurable inactivity archiving and 30-day expiration.
 */
enum class TabLifecycleCategory {
    ACTIVE,
    ARCHIVED,
    EXPIRED,
}

/**
 * Deterministic auto-archiving and 30-day expiration rules adapted from Firefox Android's
 * `TabSessionState.isActive` and `BrowserState.partitionNormalTabsByActiveTime`.
 */
object TabLifecyclePolicy {
    const val ARCHIVE_INACTIVITY_MS: Long = TabLifecycleRules.ARCHIVE_INACTIVITY_MS
    const val ARCHIVED_EXPIRATION_MS: Long = TabLifecycleRules.ARCHIVED_EXPIRATION_MS

    fun lastActiveTime(createdAtEpochMs: Long, lastAccessedAtEpochMs: Long): Long = TabLifecycleRules.lastActiveTime(createdAtEpochMs, lastAccessedAtEpochMs)

    fun classify(
        tab: TabSummary,
        selectedTabId: String?,
        nowEpochMs: Long,
        archiveInactivityMs: Long? = ARCHIVE_INACTIVITY_MS,
    ): TabLifecycleCategory = classify(
        tabId = tab.id,
        createdAtEpochMs = tab.createdAtEpochMs,
        lastAccessedAtEpochMs = tab.lastAccessedAtEpochMs,
        selectedTabId = selectedTabId,
        nowEpochMs = nowEpochMs,
        archiveInactivityMs = archiveInactivityMs,
        isArchived = tab.isArchived,
    )

    fun classify(
        tabId: String,
        createdAtEpochMs: Long,
        lastAccessedAtEpochMs: Long,
        selectedTabId: String?,
        nowEpochMs: Long,
        archiveInactivityMs: Long? = ARCHIVE_INACTIVITY_MS,
        isArchived: Boolean = false,
    ): TabLifecycleCategory {
        if (tabId == selectedTabId) return TabLifecycleCategory.ACTIVE
        val elapsedMs = nowEpochMs - lastActiveTime(createdAtEpochMs, lastAccessedAtEpochMs)
        if (isArchived) {
            return if (elapsedMs > ARCHIVED_EXPIRATION_MS) {
                TabLifecycleCategory.EXPIRED
            } else {
                TabLifecycleCategory.ARCHIVED
            }
        }
        return when {
            elapsedMs > ARCHIVED_EXPIRATION_MS -> TabLifecycleCategory.EXPIRED
            archiveInactivityMs != null && elapsedMs > archiveInactivityMs -> TabLifecycleCategory.ARCHIVED
            else -> TabLifecycleCategory.ACTIVE
        }
    }

    fun isExpired(
        createdAtEpochMs: Long,
        lastAccessedAtEpochMs: Long,
        isSelected: Boolean,
        nowEpochMs: Long,
    ): Boolean = TabLifecycleRules.isExpired(
        createdAtEpochMs = createdAtEpochMs,
        lastAccessedAtEpochMs = lastAccessedAtEpochMs,
        isSelected = isSelected,
        nowEpochMs = nowEpochMs,
    )
}
