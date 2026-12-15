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
package com.common.oops.core.database.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.common.oops.core.database.OopsDatabase
import com.common.oops.core.database.model.DownloadEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class BoundedQueriesTest {

    private lateinit var database: OopsDatabase
    private lateinit var bookmarkDao: BookmarkDao
    private lateinit var downloadDao: DownloadDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OopsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        bookmarkDao = database.bookmarkDao()
        downloadDao = database.downloadDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `observeBookmarks and observePinnedBookmarks honor explicit LIMIT`() = runTest {
        for (index in 1..12) {
            bookmarkDao.toggleBookmark(
                id = "bm-$index",
                url = "https://example.org/$index",
                title = "Bookmark $index",
                createdAtEpochMs = index * 1_000L,
            )
        }

        val topFive = bookmarkDao.observeBookmarks(limit = 5).first()
        val topThreePinned = bookmarkDao.observePinnedBookmarks(limit = 3).first()

        assertEquals(listOf("bm-12", "bm-11", "bm-10", "bm-9", "bm-8"), topFive.map { it.id })
        assertEquals(listOf("bm-12", "bm-11", "bm-10"), topThreePinned.map { it.id })
    }

    @Test
    fun `observeDownloads honors explicit LIMIT ordered by newest first`() = runTest {
        for (index in 1..10) {
            downloadDao.upsert(
                DownloadEntity(
                    id = "dl-$index",
                    fileName = "file-$index.pdf",
                    url = "https://example.org/file-$index.pdf",
                    mimeType = "application/pdf",
                    destinationUri = null,
                    partialFilePath = null,
                    bytesDownloaded = 0L,
                    totalBytes = 100L,
                    eTag = null,
                    supportsRanges = true,
                    status = "COMPLETED",
                    failureReason = null,
                    createdAtEpochMs = index * 1_000L,
                    updatedAtEpochMs = index * 1_000L,
                ),
            )
        }

        val limited = downloadDao.observeDownloads(limit = 4).first()

        assertEquals(listOf("dl-10", "dl-9", "dl-8", "dl-7"), limited.map { it.id })
    }
}
