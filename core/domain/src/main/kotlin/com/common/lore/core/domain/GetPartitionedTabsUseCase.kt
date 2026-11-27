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

import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PartitionedTabs
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.model.data.AutoArchiveDuration
import javax.inject.Inject

/**
 * Partitions [BrowserTabsSnapshot] into active normal tabs, inactive archived normal tabs,
 * ephemeral private tabs, and 30d-expired tab IDs queued for permanent deletion.
 */
class GetPartitionedTabsUseCase @Inject constructor() {
    operator fun invoke(
        snapshot: BrowserTabsSnapshot,
        autoArchiveDuration: AutoArchiveDuration = AutoArchiveDuration.HOURS_24,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): PartitionedTabs {
        val active = mutableListOf<TabSummary>()
        val archived = mutableListOf<TabSummary>()
        val privateTabs = mutableListOf<TabSummary>()
        val expired = mutableSetOf<String>()

        for (tab in snapshot.tabs) {
            if (tab.isPrivate) {
                privateTabs += tab
                continue
            }
            when (
                TabLifecyclePolicy.classify(
                    tab = tab,
                    selectedTabId = snapshot.selectedTabId,
                    nowEpochMs = nowEpochMs,
                    archiveInactivityMs = autoArchiveDuration.durationMs,
                )
            ) {
                TabLifecycleCategory.ACTIVE -> active += tab
                TabLifecycleCategory.ARCHIVED -> archived += tab
                TabLifecycleCategory.EXPIRED -> expired += tab.id
            }
        }

        return PartitionedTabs(
            activeTabs = active,
            archivedTabs = archived,
            privateTabs = privateTabs,
            expiredTabIds = expired,
            selectedTabId = snapshot.selectedTabId,
        )
    }
}
