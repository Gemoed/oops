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
 * Deterministic lifecycle partitioning of [BrowserTabsSnapshot] into active, archived, and expired tabs.
 */
data class PartitionedTabs(
    val activeTabs: List<TabSummary> = emptyList(),
    val archivedTabs: List<TabSummary> = emptyList(),
    val privateTabs: List<TabSummary> = emptyList(),
    val expiredTabIds: Set<String> = emptySet(),
    val selectedTabId: String? = null,
)
