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
package com.common.oops.core.data.test.repository

import com.common.oops.core.data.repository.BookmarkRepository
import com.common.oops.core.model.browser.BookmarkItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TestBookmarkRepository @Inject constructor() : BookmarkRepository {
    private val bookmarks = MutableStateFlow<List<BookmarkItem>>(emptyList())

    override fun observeBookmarks(limit: Int): Flow<List<BookmarkItem>> = bookmarks.map { list ->
        list.sortedByDescending { it.createdAtEpochMs }.take(limit)
    }

    override fun observePinnedBookmarks(limit: Int): Flow<List<BookmarkItem>> = bookmarks.map { list ->
        list.sortedByDescending { it.createdAtEpochMs }.take(limit)
    }

    override fun searchBookmarks(query: String, limit: Int): Flow<List<BookmarkItem>> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return bookmarks.map { list ->
            list.asSequence()
                .filter {
                    it.title.lowercase().contains(trimmed) ||
                        it.url.lowercase().contains(trimmed)
                }
                .sortedByDescending { it.createdAtEpochMs }
                .take(limit)
                .toList()
        }
    }

    override fun isBookmarked(url: String): Flow<Boolean> {
        val normalized = url.trim()
        return bookmarks.map { list -> list.any { it.url == normalized } }
    }

    override suspend fun toggleBookmark(url: String, title: String): Boolean {
        val normalized = url.trim()
        if (normalized.isEmpty()) return false
        var added = false
        bookmarks.update { current ->
            if (current.any { it.url == normalized }) {
                added = false
                current.filterNot { it.url == normalized }
            } else {
                added = true
                current + BookmarkItem(
                    id = UUID.randomUUID().toString(),
                    url = normalized,
                    title = title.trim().ifBlank { normalized },
                    createdAtEpochMs = System.currentTimeMillis(),
                )
            }
        }
        return added
    }

    override suspend fun deleteBookmark(id: String) {
        bookmarks.update { current -> current.filterNot { it.id == id } }
    }

    fun sendBookmarks(items: List<BookmarkItem>) {
        bookmarks.value = items
    }
}
