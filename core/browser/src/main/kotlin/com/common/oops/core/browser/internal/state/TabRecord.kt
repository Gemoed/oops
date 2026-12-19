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
package com.common.oops.core.browser.internal.state

import com.common.oops.core.model.browser.BrowserSessionState
import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.TabSummary

internal data class TabRecord(
    val id: String,
    val createdAtEpochMs: Long,
    val lastAccessedAtEpochMs: Long,
    val parentTabId: String? = null,
    val faviconUrl: String? = null,
    val thumbnailPath: String? = null,
    val serializedSessionState: String? = null,
    val isEngineSessionLive: Boolean = false,
    val isPrivate: Boolean = false,
    val isArchived: Boolean = false,
    val isCrashed: Boolean = false,
    val containsFormData: Boolean = false,
    val sessionState: BrowserSessionState = BrowserSessionState(),
    val cachedSummary: TabSummary = TabSummary(
        id = id,
        url = sessionState.currentUrl,
        title = sessionState.title,
        createdAtEpochMs = createdAtEpochMs,
        lastAccessedAtEpochMs = lastAccessedAtEpochMs,
        parentTabId = parentTabId,
        faviconUrl = faviconUrl,
        thumbnailPath = thumbnailPath,
        errorType = sessionState.error?.type,
        isEngineSessionLive = isEngineSessionLive,
        isPrivate = isPrivate,
        isArchived = isArchived,
    ),
) {
    fun toTabSummary(): TabSummary = cachedSummary

    fun withSyncedSummary(previous: TabRecord? = null): TabRecord {
        val prevSummary = previous?.cachedSummary
        val summaryMatches = prevSummary != null &&
            prevSummary.id == id &&
            prevSummary.url == sessionState.currentUrl &&
            prevSummary.title == sessionState.title &&
            prevSummary.createdAtEpochMs == createdAtEpochMs &&
            prevSummary.lastAccessedAtEpochMs == lastAccessedAtEpochMs &&
            prevSummary.parentTabId == parentTabId &&
            prevSummary.faviconUrl == faviconUrl &&
            prevSummary.thumbnailPath == thumbnailPath &&
            prevSummary.errorType == sessionState.error?.type &&
            prevSummary.isEngineSessionLive == isEngineSessionLive &&
            prevSummary.isPrivate == isPrivate &&
            prevSummary.isArchived == isArchived
        if (summaryMatches) {
            return if (cachedSummary === prevSummary) this else copy(cachedSummary = prevSummary)
        }
        return copy(
            cachedSummary = TabSummary(
                id = id,
                url = sessionState.currentUrl,
                title = sessionState.title,
                createdAtEpochMs = createdAtEpochMs,
                lastAccessedAtEpochMs = lastAccessedAtEpochMs,
                parentTabId = parentTabId,
                faviconUrl = faviconUrl,
                thumbnailPath = thumbnailPath,
                errorType = sessionState.error?.type,
                isEngineSessionLive = isEngineSessionLive,
                isPrivate = isPrivate,
                isArchived = isArchived,
            ),
        )
    }

    fun toPersistedTab(orderIndex: Int, selectedTabId: String?): PersistedTab = PersistedTab(
        id = id,
        orderIndex = orderIndex,
        url = sessionState.currentUrl,
        title = sessionState.title,
        createdAtEpochMs = createdAtEpochMs,
        lastAccessedAtEpochMs = lastAccessedAtEpochMs,
        parentTabId = parentTabId,
        faviconUrl = faviconUrl,
        thumbnailPath = thumbnailPath,
        serializedSessionState = serializedSessionState,
        isSelected = id == selectedTabId,
        isArchived = isArchived,
    )
}
