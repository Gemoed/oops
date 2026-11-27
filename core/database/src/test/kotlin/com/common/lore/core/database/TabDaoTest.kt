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
package com.common.lore.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.common.lore.core.database.dao.TabDao
import com.common.lore.core.database.model.TabEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class TabDaoTest {

    private lateinit var database: LoreDatabase
    private lateinit var tabDao: TabDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, LoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tabDao = database.tabDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `replaceAllTabs replaces snapshot atomically and preserves order`() = runTest {
        val initial = listOf(
            entity(id = "t2", orderIndex = 1, isSelected = false),
            entity(id = "t1", orderIndex = 0, isSelected = true),
        )
        tabDao.replaceAllTabs(initial)

        val observed = tabDao.observeTabs().first()
        assertEquals(listOf("t1", "t2"), observed.map { it.id })
        assertEquals(listOf(true, false), observed.map { it.isSelected })

        val replaced = listOf(
            entity(id = "t3", orderIndex = 0, isSelected = true),
        )
        tabDao.replaceAllTabs(replaced)
        assertEquals(listOf("t3"), tabDao.getAllTabsOnce().map { it.id })
    }

    @Test
    fun `deleteTabsByIds removes only targeted tabs`() = runTest {
        tabDao.replaceAllTabs(
            listOf(
                entity(id = "a", orderIndex = 0, isSelected = true),
                entity(id = "b", orderIndex = 1, isSelected = false),
                entity(id = "c", orderIndex = 2, isSelected = false),
            ),
        )

        tabDao.deleteTabsByIds(listOf("b"))

        assertEquals(listOf("a", "c"), tabDao.getAllTabsOnce().map { it.id })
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
