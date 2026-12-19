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
package com.common.oops.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.common.oops.core.database.dao.TabDao
import com.common.oops.core.database.model.TabEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class TabDaoTest {

    private lateinit var database: OopsDatabase
    private lateinit var tabDao: TabDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OopsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tabDao = database.tabDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `applyTabDiff upserts changed rows and deletes removed ids atomically`() = runTest {
        val initial = listOf(
            entity(id = "t2", orderIndex = 1, isSelected = false),
            entity(id = "t1", orderIndex = 0, isSelected = true),
        )
        tabDao.applyTabDiff(upsert = initial, deleteIds = emptyList())

        val observed = tabDao.observeTabs().first()
        assertEquals(listOf("t1", "t2"), observed.map { it.id })
        assertEquals(listOf(true, false), observed.map { it.isSelected })

        val updatedT1 = entity(id = "t1", orderIndex = 0, isSelected = false).copy(title = "Updated")
        val addedT3 = entity(id = "t3", orderIndex = 1, isSelected = true)
        tabDao.applyTabDiff(upsert = listOf(updatedT1, addedT3), deleteIds = listOf("t2"))

        val afterDiff = tabDao.getAllTabsOnce()
        assertEquals(listOf("t1", "t3"), afterDiff.map { it.id })
        assertEquals("Updated", afterDiff.first().title)
        assertEquals(listOf(false, true), afterDiff.map { it.isSelected })
    }

    @Test
    fun `deleteTabsByIds removes only targeted tabs`() = runTest {
        tabDao.applyTabDiff(
            upsert = listOf(
                entity(id = "a", orderIndex = 0, isSelected = true),
                entity(id = "b", orderIndex = 1, isSelected = false),
                entity(id = "c", orderIndex = 2, isSelected = false),
            ),
            deleteIds = emptyList(),
        )

        tabDao.deleteTabsByIds(listOf("b"))

        assertEquals(listOf("a", "c"), tabDao.getAllTabsOnce().map { it.id })
    }

    @Test
    fun `deleteTabsChunked deletes more than 1200 ids without hitting sqlite variable limit`() = runTest {
        val entities = (0 until 1_250).map { index ->
            entity(id = "tab-$index", orderIndex = index, isSelected = index == 0)
        }
        tabDao.upsertTabs(entities)
        assertEquals(1_250, tabDao.getAllTabsOnce().size)

        val idsToDelete = (0 until 1_100).map { "tab-$it" }
        tabDao.deleteTabsChunked(idsToDelete)

        val remaining = tabDao.getAllTabsOnce().map { it.id }
        assertEquals(150, remaining.size)
        assertEquals("tab-1100", remaining.first())
    }

    @Test
    fun `getAllTabMetadataOnce omits blobs, getSerializedSessionState fetches lazily, and metadata diff preserves blob`() = runTest {
        tabDao.upsertTabs(
            listOf(
                entity(id = "t1", orderIndex = 0, isSelected = true),
            ),
        )

        val metadata = tabDao.getAllTabMetadataOnce()
        assertEquals(1, metadata.size)
        assertEquals("https://example.org/t1", metadata.single().url)
        assertEquals("{\"history\":[]}", tabDao.getSerializedSessionState("t1"))
        assertNull(tabDao.getSerializedSessionState("missing"))

        tabDao.applyMetadataAwareTabDiff(
            upsert = listOf(
                entity(id = "t1", orderIndex = 1, isSelected = false).copy(
                    title = "Renamed Title",
                    serializedSessionState = null,
                ),
            ),
            deleteIds = emptyList(),
        )

        val reloaded = tabDao.getAllTabsOnce().single()
        assertEquals("Renamed Title", reloaded.title)
        assertEquals(1, reloaded.orderIndex)
        assertEquals(false, reloaded.isSelected)
        assertEquals("{\"history\":[]}", reloaded.serializedSessionState)
    }

    private fun entity(
        id: String,
        orderIndex: Int,
        isSelected: Boolean,
    ): TabEntity = TabEntity(
        id = id,
        orderIndex = orderIndex,
        url = "https://example.org/$id",
        title = "Title $id",
        createdAtEpochMs = 1_000L + orderIndex,
        lastAccessedAtEpochMs = 2_000L + orderIndex,
        parentTabId = null,
        faviconUrl = null,
        thumbnailPath = null,
        serializedSessionState = "{\"history\":[]}",
        isSelected = isSelected,
    )
}
