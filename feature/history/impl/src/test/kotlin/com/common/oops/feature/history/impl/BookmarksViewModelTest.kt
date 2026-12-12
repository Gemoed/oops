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
package com.common.oops.feature.history.impl

import app.cash.turbine.test
import com.common.oops.core.browser.testing.FakeBrowserController
import com.common.oops.core.data.test.repository.TestBookmarkRepository
import com.common.oops.core.model.browser.BookmarkItem
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BookmarksViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var bookmarkRepository: TestBookmarkRepository
    private lateinit var controller: FakeBrowserController
    private lateinit var viewModel: BookmarksViewModel

    @Before
    fun setup() {
        bookmarkRepository = TestBookmarkRepository()
        controller = FakeBrowserController()
        viewModel = BookmarksViewModel(bookmarkRepository, controller)
    }

    @Test
    fun `open and delete bookmark update controller and repository`() = runTest {
        val b1 = BookmarkItem("b1", "https://example.org", "Example", 1_000L)
        val b2 = BookmarkItem("b2", "https://kotlinlang.org", "Kotlin", 2_000L)
        bookmarkRepository.sendBookmarks(listOf(b1, b2))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val ready = assertIs<BookmarksUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("b2", "b1"), ready.bookmarks.map { it.id })

        viewModel.events.test {
            viewModel.onOpenBookmark(b1)
            assertEquals(listOf("https://example.org"), controller.openedUrls)
            assertEquals(BookmarksEvent.OpenUrl, awaitItem())
        }

        viewModel.onDeleteBookmark(b1)
        val afterDelete = assertIs<BookmarksUiState.Ready>(viewModel.uiState.value)
        assertEquals(listOf("b2"), afterDelete.bookmarks.map { it.id })
    }
}
