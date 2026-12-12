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
import com.common.oops.core.database.dao.BookmarkDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class BookmarkDaoTest {

    private lateinit var database: OopsDatabase
    private lateinit var bookmarkDao: BookmarkDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OopsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        bookmarkDao = database.bookmarkDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `toggleBookmark adds and removes bookmark atomically`() = runTest {
        val url = "https://example.org"
        assertFalse(bookmarkDao.observeIsBookmarked(url).first())

        val added = bookmarkDao.toggleBookmark(
            id = "b1",
            url = url,
            title = "Example",
            createdAtEpochMs = 1_000L,
        )
        assertTrue(added)
        assertTrue(bookmarkDao.observeIsBookmarked(url).first())
        assertEquals(listOf("b1"), bookmarkDao.observeBookmarks().first().map { it.id })

        val removed = bookmarkDao.toggleBookmark(
            id = "b2",
            url = url,
            title = "Example",
            createdAtEpochMs = 2_000L,
        )
        assertFalse(removed)
        assertFalse(bookmarkDao.observeIsBookmarked(url).first())
        assertEquals(emptyList(), bookmarkDao.observeBookmarks().first())
    }

    @Test
    fun `deleteById removes targeted bookmark`() = runTest {
        bookmarkDao.toggleBookmark("b1", "https://one.test", "One", 1_000L)
        bookmarkDao.toggleBookmark("b2", "https://two.test", "Two", 2_000L)

        bookmarkDao.deleteById("b1")

        assertEquals(listOf("b2"), bookmarkDao.observeBookmarks().first().map { it.id })
    }
}
