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
import com.common.lore.core.model.browser.TabSummary
import org.junit.Test
import kotlin.test.assertEquals

class GetPartitionedTabsUseCaseTest {

    private val useCase = GetPartitionedTabsUseCase()
    private val now = 10_000_000_000L

    @Test
    fun `24 hour boundary keeps tab active at exact threshold and archives after threshold`() {
        val exactBoundary = tab(
            id = "exact-24h",
            createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS,
            lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS,
        )
        val pastBoundary = tab(
            id = "past-24h",
            createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 1L,
            lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVE_INACTIVITY_MS - 1L,
        )

        val result = useCase(
            snapshot = BrowserTabsSnapshot(
                tabs = listOf(exactBoundary, pastBoundary),
                selectedTabId = null,
            ),
            nowEpochMs = now,
        )

        assertEquals(listOf(exactBoundary), result.activeTabs)
        assertEquals(listOf(pastBoundary), result.archivedTabs)
        assertEquals(emptySet(), result.expiredTabIds)
    }

    @Test
    fun `30 day boundary keeps tab archived at exact threshold and expires after threshold`() {
        val exact30d = tab(
            id = "exact-30d",
            createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS,
            lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS,
        )
        val past30d = tab(
            id = "past-30d",
            createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS - 1L,
            lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS - 1L,
        )

        val result = useCase(
            snapshot = BrowserTabsSnapshot(
                tabs = listOf(exact30d, past30d),
                selectedTabId = null,
            ),
            nowEpochMs = now,
        )

        assertEquals(emptyList(), result.activeTabs)
        assertEquals(listOf(exact30d), result.archivedTabs)
        assertEquals(setOf("past-30d"), result.expiredTabIds)
    }

    @Test
    fun `selected tab is exempt from both archiving and 30 day expiration`() {
        val ancientSelected = tab(
            id = "selected-ancient",
            createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS * 3,
            lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS * 3,
        )
        val recentUnselected = tab(
            id = "recent",
            createdAtEpochMs = now - 60_000L,
            lastAccessedAtEpochMs = now - 60_000L,
        )

        val result = useCase(
            snapshot = BrowserTabsSnapshot(
                tabs = listOf(ancientSelected, recentUnselected),
                selectedTabId = "selected-ancient",
            ),
            nowEpochMs = now,
        )

        assertEquals(listOf(ancientSelected, recentUnselected), result.activeTabs)
        assertEquals(emptyList(), result.archivedTabs)
        assertEquals(emptySet(), result.expiredTabIds)
        assertEquals("selected-ancient", result.selectedTabId)
    }

    @Test
    fun `maxOf createdAt and lastAccessed determines effective activity timestamp`() {
        val newlyCreatedWithZeroAccess = tab(
            id = "created-recent",
            createdAtEpochMs = now - 1_000L,
            lastAccessedAtEpochMs = 0L,
        )
        val createdLongAgoAccessedRecently = tab(
            id = "accessed-recent",
            createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS * 2,
            lastAccessedAtEpochMs = now - 5_000L,
        )

        val result = useCase(
            snapshot = BrowserTabsSnapshot(
                tabs = listOf(newlyCreatedWithZeroAccess, createdLongAgoAccessedRecently),
                selectedTabId = null,
            ),
            nowEpochMs = now,
        )

        assertEquals(
            listOf(newlyCreatedWithZeroAccess, createdLongAgoAccessedRecently),
            result.activeTabs,
        )
        assertEquals(emptyList(), result.archivedTabs)
        assertEquals(emptySet(), result.expiredTabIds)
    }

    private fun tab(
        id: String,
        createdAtEpochMs: Long,
        lastAccessedAtEpochMs: Long,
    ): TabSummary = TabSummary(
        id = id,
        url = "https://example.org/$id",
        title = id,
        createdAtEpochMs = createdAtEpochMs,
        lastAccessedAtEpochMs = lastAccessedAtEpochMs,
    )
}
