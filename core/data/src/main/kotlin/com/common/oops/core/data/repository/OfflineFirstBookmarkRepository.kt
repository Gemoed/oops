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

import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.database.dao.BookmarkDao
import com.common.oops.core.database.model.BookmarkEntity
import com.common.oops.core.database.model.asExternalModel
import com.common.oops.core.database.util.SqlLikePatternEscaper
import com.common.oops.core.model.browser.BookmarkItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

internal class OfflineFirstBookmarkRepository internal constructor(
    private val bookmarkDao: BookmarkDao,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: () -> Long,
    private val idGenerator: () -> String,
) : BookmarkRepository {

    @Inject
    constructor(
        bookmarkDao: BookmarkDao,
        @Dispatcher(OopsDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(
        bookmarkDao = bookmarkDao,
        ioDispatcher = ioDispatcher,
        clock = System::currentTimeMillis,
        idGenerator = { UUID.randomUUID().toString() },
    )

    override fun observeBookmarks(limit: Int): Flow<List<BookmarkItem>> = bookmarkDao.observeBookmarks(limit).map { entities ->
        entities.map { it.asExternalModel() }
    }

    override fun observePinnedBookmarks(limit: Int): Flow<List<BookmarkItem>> = bookmarkDao.observePinnedBookmarks(limit).map { entities ->
        entities.map { it.asExternalModel() }
    }

    override fun searchBookmarks(query: String, limit: Int): Flow<List<BookmarkItem>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return flowOf(emptyList())
        val escaped = SqlLikePatternEscaper.escape(trimmed)
        return bookmarkDao.searchBookmarks(escaped, limit).map { entities ->
            entities.map { it.asExternalModel() }
        }
    }

    override fun isBookmarked(url: String): Flow<Boolean> {
        val normalizedUrl = url.trim()
        if (normalizedUrl.isEmpty()) return flowOf(false)
        return bookmarkDao.observeIsBookmarked(normalizedUrl)
    }

    override suspend fun toggleBookmark(url: String, title: String): Boolean {
        val normalizedUrl = url.trim()
        if (normalizedUrl.isEmpty()) return false
        return withContext(ioDispatcher) {
            bookmarkDao.toggleBookmark(
                id = idGenerator(),
                url = normalizedUrl,
                title = title.trim().ifBlank { normalizedUrl },
                createdAtEpochMs = clock(),
            )
        }
    }

    override suspend fun deleteBookmark(id: String) {
        withContext(ioDispatcher) {
            bookmarkDao.deleteById(id)
        }
    }
}
