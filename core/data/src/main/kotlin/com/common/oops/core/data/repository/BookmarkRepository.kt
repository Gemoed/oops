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

import com.common.oops.core.model.browser.BookmarkItem
import kotlinx.coroutines.flow.Flow

/**
 * Persists and queries user-saved bookmarks.
 */
interface BookmarkRepository {
    fun observeBookmarks(limit: Int = DEFAULT_BOOKMARK_LIMIT): Flow<List<BookmarkItem>>
    fun observePinnedBookmarks(limit: Int = DEFAULT_PINNED_LIMIT): Flow<List<BookmarkItem>>
    fun searchBookmarks(
        query: String,
        limit: Int = DEFAULT_SEARCH_LIMIT,
    ): Flow<List<BookmarkItem>>
    fun isBookmarked(url: String): Flow<Boolean>

    /**
     * Toggles bookmark state for [url] and returns the resulting bookmarked status.
     */
    suspend fun toggleBookmark(url: String, title: String): Boolean
    suspend fun deleteBookmark(id: String)

    companion object {
        const val DEFAULT_BOOKMARK_LIMIT = 500
        const val DEFAULT_PINNED_LIMIT = 10
        const val DEFAULT_SEARCH_LIMIT = 20
    }
}
