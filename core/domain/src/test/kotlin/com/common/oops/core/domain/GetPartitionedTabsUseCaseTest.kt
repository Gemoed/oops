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

import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.model.data.AutoArchiveDuration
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

    @Test
    fun `private tabs are isolated into privateTabs and never archived or expired`() {
        val oldPrivate = tab(
            id = "private-old",
            createdAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS * 3,
            lastAccessedAtEpochMs = now - TabLifecyclePolicy.ARCHIVED_EXPIRATION_MS * 3,
            isPrivate = true,
        )
        val normalActive = tab(
            id = "normal-active",
            createdAtEpochMs = now - 5_000L,
            lastAccessedAtEpochMs = now - 5_000L,
        )

        val result = useCase(
            snapshot = BrowserTabsSnapshot(
                tabs = listOf(oldPrivate, normalActive),
                selectedTabId = "normal-active",
            ),
            nowEpochMs = now,
        )

        assertEquals(listOf(normalActive), result.activeTabs)
        assertEquals(listOf(oldPrivate), result.privateTabs)
        assertEquals(emptyList(), result.archivedTabs)
        assertEquals(emptySet(), result.expiredTabIds)
    }

    @Test
    fun `custom autoArchiveDuration controls archive threshold and NEVER disables archiving`() {
        val thirteenHoursOld = tab(
            id = "t13h",
            createdAtEpochMs = now - 13L * 3_600_000L,
            lastAccessedAtEpochMs = now - 13L * 3_600_000L,
        )

        val archivedAt12h = useCase(
            snapshot = BrowserTabsSnapshot(tabs = listOf(thirteenHoursOld)),
            autoArchiveDuration = AutoArchiveDuration.HOURS_12,
            nowEpochMs = now,
        )
        assertEquals(emptyList(), archivedAt12h.activeTabs)
        assertEquals(listOf(thirteenHoursOld), archivedAt12h.archivedTabs)

        val tenDaysOld = tab(
            id = "t10d",
            createdAtEpochMs = now - 10L * 86_400_000L,
            lastAccessedAtEpochMs = now - 10L * 86_400_000L,
        )
        val neverArchived = useCase(
            snapshot = BrowserTabsSnapshot(tabs = listOf(tenDaysOld)),
            autoArchiveDuration = AutoArchiveDuration.NEVER,
            nowEpochMs = now,
        )
        assertEquals(listOf(tenDaysOld), neverArchived.activeTabs)
        assertEquals(emptyList(), neverArchived.archivedTabs)
    }

    @Test
    fun `manually archived tabs appear in archivedTabs even when recent or autoArchiveDuration is NEVER`() {
        val recentArchived = tab(
            id = "manual-archived",
            createdAtEpochMs = now - 1_000L,
            lastAccessedAtEpochMs = now - 1_000L,
            isArchived = true,
        )
        val activeTab = tab(
            id = "active",
            createdAtEpochMs = now - 1_000L,
            lastAccessedAtEpochMs = now - 1_000L,
        )

        val result = useCase(
            snapshot = BrowserTabsSnapshot(
                tabs = listOf(recentArchived, activeTab),
                selectedTabId = "active",
            ),
            autoArchiveDuration = AutoArchiveDuration.NEVER,
            nowEpochMs = now,
        )

        assertEquals(listOf(activeTab), result.activeTabs)
        assertEquals(listOf(recentArchived), result.archivedTabs)
        assertEquals(emptySet(), result.expiredTabIds)
    }

    private fun tab(
        id: String,
        createdAtEpochMs: Long,
        lastAccessedAtEpochMs: Long,
        isPrivate: Boolean = false,
        isArchived: Boolean = false,
    ): TabSummary = TabSummary(
        id = id,
        url = "https://example.org/$id",
        title = id,
        createdAtEpochMs = createdAtEpochMs,
        lastAccessedAtEpochMs = lastAccessedAtEpochMs,
        isPrivate = isPrivate,
        isArchived = isArchived,
    )
}
