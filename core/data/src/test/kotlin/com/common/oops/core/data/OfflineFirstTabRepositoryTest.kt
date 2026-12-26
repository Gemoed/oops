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
package com.common.oops.core.data

import com.common.oops.core.data.repository.OfflineFirstTabRepository
import com.common.oops.core.database.dao.TabDao
import com.common.oops.core.database.model.TabEntity
import com.common.oops.core.database.model.TabMetadataTuple
import com.common.oops.core.database.model.toMetadataTuple
import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.TabPersistenceDiff
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OfflineFirstTabRepositoryTest {

    @Test
    fun `loadSnapshot filters unreadable content uris and reindexes remaining tabs`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dao = FakeTabDao(
            initial = listOf(
                entity(id = "expired-doc", orderIndex = 0, url = "content://com.android.providers/doc/1", isSelected = true),
                entity(id = "web-1", orderIndex = 1, url = "https://example.org", isSelected = false),
                entity(id = "readable-doc", orderIndex = 2, url = "content://com.android.providers/doc/2", isSelected = false),
            ),
        )
        val repository = OfflineFirstTabRepository(
            tabDao = dao,
            ioDispatcher = dispatcher,
            isContentUriReadable = { uri -> uri.endsWith("/doc/2") },
        )

        val restored = repository.loadSnapshot()

        assertEquals(listOf("web-1", "readable-doc"), restored.map { it.id })
        assertEquals(listOf(0, 1), restored.map { it.orderIndex })
        assertEquals(listOf(false, false), restored.map { it.isSelected })
    }

    @Test
    fun `saveSnapshot normalizes orderIndex and enforces single selected tab`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dao = FakeTabDao()
        val repository = OfflineFirstTabRepository(
            tabDao = dao,
            ioDispatcher = dispatcher,
            isContentUriReadable = { true },
        )

        repository.saveSnapshot(
            listOf(
                PersistedTab(
                    id = "a",
                    orderIndex = 5,
                    url = "https://a.test",
                    createdAtEpochMs = 10L,
                    lastAccessedAtEpochMs = 10L,
                    isSelected = true,
                ),
                PersistedTab(
                    id = "b",
                    orderIndex = 9,
                    url = "https://b.test",
                    createdAtEpochMs = 20L,
                    lastAccessedAtEpochMs = 20L,
                    isSelected = true,
                ),
            ),
        )

        val saved = dao.getAllTabsOnce()
        assertEquals(listOf(0, 1), saved.map { it.orderIndex })
        assertEquals(listOf(true, false), saved.map { it.isSelected })
    }

    @Test
    fun `saveSnapshot computes diff and skips untouched tabs`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dao = FakeTabDao(
            initial = listOf(
                entity(id = "keep", orderIndex = 0, url = "https://keep.test", isSelected = true),
                entity(id = "drop", orderIndex = 1, url = "https://drop.test", isSelected = false),
            ),
        )
        val repository = OfflineFirstTabRepository(
            tabDao = dao,
            ioDispatcher = dispatcher,
            isContentUriReadable = { true },
        )

        repository.saveSnapshot(
            listOf(
                PersistedTab(
                    id = "keep",
                    orderIndex = 0,
                    url = "https://keep.test",
                    title = "keep",
                    createdAtEpochMs = 1_000L,
                    lastAccessedAtEpochMs = 2_000L,
                    isSelected = true,
                ),
                PersistedTab(
                    id = "added",
                    orderIndex = 1,
                    url = "https://added.test",
                    title = "added",
                    createdAtEpochMs = 3_000L,
                    lastAccessedAtEpochMs = 4_000L,
                    isSelected = false,
                ),
            ),
        )

        assertEquals(listOf(listOf("added")), dao.upsertedBatches.map { batch -> batch.map { it.id } })
        assertEquals(listOf(listOf("drop")), dao.deletedBatches)
        assertEquals(listOf("keep", "added"), dao.getAllTabsOnce().map { it.id })
    }

    @Test
    fun `loadSnapshot omits blobs while getSerializedSessionState fetches lazily and applyDiff preserves existing blobs`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dao = FakeTabDao(
            initial = listOf(
                entity(id = "t1", orderIndex = 0, url = "https://t1.test", isSelected = true)
                    .copy(serializedSessionState = "{\"blob\":42}"),
            ),
        )
        val repository = OfflineFirstTabRepository(
            tabDao = dao,
            ioDispatcher = dispatcher,
            isContentUriReadable = { true },
        )

        val restored = repository.loadSnapshot()
        assertEquals(1, restored.size)
        assertNull(restored.single().serializedSessionState)
        assertEquals("{\"blob\":42}", repository.getSerializedSessionState("t1"))

        repository.applyDiff(
            TabPersistenceDiff(
                changedOrAdded = listOf(restored.single().copy(title = "Updated Title", serializedSessionState = null)),
                removedIds = emptyList(),
            ),
        )

        assertEquals("Updated Title", dao.getAllTabsOnce().single().title)
        assertEquals("{\"blob\":42}", dao.getAllTabsOnce().single().serializedSessionState)
    }

    private fun entity(
        id: String,
        orderIndex: Int,
        url: String,
        isSelected: Boolean,
    ): TabEntity = TabEntity(
        id = id,
        orderIndex = orderIndex,
        url = url,
        title = id,
        createdAtEpochMs = 1_000L,
        lastAccessedAtEpochMs = 2_000L,
        parentTabId = null,
        faviconUrl = null,
        thumbnailPath = null,
        serializedSessionState = null,
        isSelected = isSelected,
    )

    private class FakeTabDao(
        initial: List<TabEntity> = emptyList(),
    ) : TabDao {
        private val state = MutableStateFlow(initial)
        val upsertedBatches = mutableListOf<List<TabEntity>>()
        val deletedBatches = mutableListOf<List<String>>()

        override fun observeTabs(): Flow<List<TabEntity>> = state.asStateFlow()

        override fun observeTabMetadata(): Flow<List<TabMetadataTuple>> = state.map { list -> list.map { it.toMetadataTuple() } }

        override suspend fun getAllTabsOnce(): List<TabEntity> = state.value

        override suspend fun getAllTabMetadataOnce(): List<TabMetadataTuple> = state.value.map { it.toMetadataTuple() }

        override suspend fun getSerializedSessionState(tabId: String): String? = state.value.firstOrNull { it.id == tabId }?.serializedSessionState

        override suspend fun getSelectedTabWithSessionStateOnce(): TabEntity? = state.value.firstOrNull { it.isSelected && !it.isArchived }

        override suspend fun upsertTabs(tabs: List<TabEntity>) {
            upsertedBatches += tabs
            val map = state.value.associateBy { it.id }.toMutableMap()
            for (tab in tabs) {
                map[tab.id] = tab
            }
            state.value = map.values.sortedBy { it.orderIndex }
        }

        override suspend fun updateTabMetadata(
            id: String,
            orderIndex: Int,
            url: String,
            title: String,
            createdAtEpochMs: Long,
            lastAccessedAtEpochMs: Long,
            parentTabId: String?,
            faviconUrl: String?,
            thumbnailPath: String?,
            isSelected: Boolean,
            isArchived: Boolean,
        ): Int {
            val map = state.value.associateBy { it.id }.toMutableMap()
            val existing = map[id] ?: return 0
            map[id] = existing.copy(
                orderIndex = orderIndex,
                url = url,
                title = title,
                createdAtEpochMs = createdAtEpochMs,
                lastAccessedAtEpochMs = lastAccessedAtEpochMs,
                parentTabId = parentTabId,
                faviconUrl = faviconUrl,
                thumbnailPath = thumbnailPath,
                isSelected = isSelected,
                isArchived = isArchived,
            )
            state.value = map.values.sortedBy { it.orderIndex }
            return 1
        }

        override suspend fun deleteTabsByIds(ids: List<String>) {
            deletedBatches += ids
            state.value = state.value.filterNot { it.id in ids }
        }
    }
}
