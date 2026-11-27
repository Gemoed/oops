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
package com.common.lore.core.data.test.repository

import com.common.lore.core.data.repository.BookmarkRepository
import com.common.lore.core.model.browser.BookmarkItem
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

    override fun observeBookmarks(): Flow<List<BookmarkItem>> = bookmarks.map { list -> list.sortedByDescending { it.createdAtEpochMs } }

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
