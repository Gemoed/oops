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
package com.common.oops.feature.browser.impl

import com.common.oops.core.domain.GetPartitionedTabsUseCase
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.model.data.AutoArchiveDuration

/**
 * Selects up to two preview tabs (previous most recent + active) for the persistent bottom bar stack.
 */
internal fun selectBottomBarPreviews(
    tabs: List<TabSummary>,
    selectedTabId: String?,
): List<TabSummary> {
    if (tabs.isEmpty()) return emptyList()
    if (tabs.size == 1) return listOf(tabs.first())
    val front = tabs.firstOrNull { it.id == selectedTabId } ?: tabs.last()
    val back = tabs
        .asSequence()
        .filterNot { it.id == front.id }
        .maxByOrNull { it.lastAccessedAtEpochMs }
    return listOfNotNull(back, front)
}

internal fun selectAdjacentTabId(
    snapshot: BrowserTabsSnapshot,
    autoArchiveDuration: AutoArchiveDuration,
    isPrivate: Boolean,
    next: Boolean,
    getPartitionedTabs: GetPartitionedTabsUseCase,
): String? {
    val partitioned = getPartitionedTabs(
        snapshot = snapshot,
        autoArchiveDuration = autoArchiveDuration,
    )
    val tabs = if (isPrivate) partitioned.privateTabs else partitioned.activeTabs
    if (tabs.size <= 1) return null
    val currentIndex = tabs.indexOfFirst { it.id == partitioned.selectedTabId }
    if (currentIndex < 0) return null
    val targetIndex = if (next) {
        (currentIndex + 1) % tabs.size
    } else {
        (currentIndex - 1 + tabs.size) % tabs.size
    }
    return tabs[targetIndex].id
}
