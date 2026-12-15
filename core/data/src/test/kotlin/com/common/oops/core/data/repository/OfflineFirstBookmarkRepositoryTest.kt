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
package com.common.oops.core.data.repository

import com.common.oops.core.database.dao.BookmarkDao
import com.common.oops.core.database.model.BookmarkEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineFirstBookmarkRepositoryTest {

    private lateinit var bookmarkDao: FakeBookmarkDao
    private lateinit var repository: OfflineFirstBookmarkRepository
    private var seq = 0

    @Before
    fun setup() {
        bookmarkDao = FakeBookmarkDao()
        repository = OfflineFirstBookmarkRepository(
            bookmarkDao = bookmarkDao,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = { 1_000L + seq },
            idGenerator = { "bm-${++seq}" },
        )
    }

    @Test
    fun `toggleBookmark adds, updates isBookmarked, and removes on second toggle`() = runTest {
        assertFalse(repository.isBookmarked("https://example.org").first())

        assertTrue(repository.toggleBookmark("https://example.org", "Example"))
        assertTrue(repository.isBookmarked("https://example.org").first())
        assertEquals(1, repository.observeBookmarks().first().size)

        assertFalse(repository.toggleBookmark("https://example.org", "Example"))
        assertFalse(repository.isBookmarked("https://example.org").first())
        assertEquals(emptyList(), repository.observeBookmarks().first())
    }

    @Test
    fun `deleteBookmark deletes entry by id`() = runTest {
        repository.toggleBookmark("https://one.test", "One")
        repository.toggleBookmark("https://two.test", "Two")
        val one = repository.observeBookmarks().first().first { it.url == "https://one.test" }

        repository.deleteBookmark(one.id)

        assertEquals(listOf("https://two.test"), repository.observeBookmarks().first().map { it.url })
    }

    private class FakeBookmarkDao : BookmarkDao {
        private val items = MutableStateFlow<List<BookmarkEntity>>(emptyList())

        override fun observeBookmarks(limit: Int): Flow<List<BookmarkEntity>> = items.map { list -> list.sortedByDescending { it.createdAtEpochMs }.take(limit) }

        override fun observePinnedBookmarks(limit: Int): Flow<List<BookmarkEntity>> = items.map { list -> list.sortedByDescending { it.createdAtEpochMs }.take(limit) }

        override fun searchBookmarks(query: String, limit: Int): Flow<List<BookmarkEntity>> = items.map { list ->
            val lowered = query.lowercase()
            list.asSequence()
                .filter {
                    it.title.lowercase().contains(lowered) ||
                        it.url.lowercase().contains(lowered)
                }
                .sortedByDescending { it.createdAtEpochMs }
                .take(limit)
                .toList()
        }

        override fun observeIsBookmarked(url: String): Flow<Boolean> = items.map { list -> list.any { it.url == url } }

        override suspend fun findByUrl(url: String): BookmarkEntity? = items.value.firstOrNull { it.url == url }

        override suspend fun upsert(entity: BookmarkEntity) {
            items.value = items.value.filterNot { it.id == entity.id || it.url == entity.url } + entity
        }

        override suspend fun deleteByUrl(url: String) {
            items.value = items.value.filterNot { it.url == url }
        }

        override suspend fun deleteById(id: String) {
            items.value = items.value.filterNot { it.id == id }
        }
    }
}
