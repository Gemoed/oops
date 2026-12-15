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
package com.common.oops.core.domain

import com.common.oops.core.data.repository.HistoryRepository
import com.common.oops.core.data.test.repository.TestHistoryRepository
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.testing.domain.TestBrowsingDataCleanupPort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ClearBrowsingDataUseCaseTest {

    @Test
    fun `clearing history only calls history repository without engine storage clear`() = runTest {
        val historyRepository = TestHistoryRepository()
        historyRepository.recordVisit("https://example.org", "Example", 1_700_000_000_000L)
        val cleanupPort = TestBrowsingDataCleanupPort()
        val useCase = ClearBrowsingDataUseCase(historyRepository, cleanupPort)

        val result = useCase(setOf(BrowsingDataCategory.HISTORY))

        assertTrue(result.isSuccess)
        assertEquals(1, historyRepository.clearAllCallCount)
        assertTrue(cleanupPort.clearedBatches.isEmpty())
    }

    @Test
    fun `clearing engine categories dispatches non-history categories to browser controller`() = runTest {
        val historyRepository = TestHistoryRepository()
        val cleanupPort = TestBrowsingDataCleanupPort()
        val useCase = ClearBrowsingDataUseCase(historyRepository, cleanupPort)

        val result = useCase(
            setOf(
                BrowsingDataCategory.OPEN_TABS,
                BrowsingDataCategory.HISTORY,
                BrowsingDataCategory.COOKIES_AND_SITE_DATA,
                BrowsingDataCategory.CACHE,
                BrowsingDataCategory.SITE_PERMISSIONS,
            ),
        )

        assertTrue(result.isSuccess)
        assertEquals(1, historyRepository.clearAllCallCount)
        assertEquals(1, cleanupPort.closeAllOpenTabsCallCount)
        assertEquals(
            listOf(
                setOf(
                    BrowsingDataCategory.COOKIES_AND_SITE_DATA,
                    BrowsingDataCategory.CACHE,
                    BrowsingDataCategory.SITE_PERMISSIONS,
                ),
            ),
            cleanupPort.clearedBatches,
        )
    }

    @Test
    fun `engine failure propagates as Result failure`() = runTest {
        val historyRepository = TestHistoryRepository()
        val cleanupPort = TestBrowsingDataCleanupPort().apply {
            engineResult = Result.failure(IllegalStateException("Engine failed"))
        }
        val useCase = ClearBrowsingDataUseCase(historyRepository, cleanupPort)

        val result = useCase(setOf(BrowsingDataCategory.CACHE))

        assertTrue(result.isFailure)
    }

    @Test
    fun `clearing open tabs closes all current tabs without engine storage clear`() = runTest {
        val historyRepository = TestHistoryRepository()
        val cleanupPort = TestBrowsingDataCleanupPort().apply {
            openTabCount.value = 2
        }
        val useCase = ClearBrowsingDataUseCase(historyRepository, cleanupPort)

        val result = useCase(setOf(BrowsingDataCategory.OPEN_TABS))

        assertTrue(result.isSuccess)
        assertEquals(1, cleanupPort.closeAllOpenTabsCallCount)
        assertTrue(cleanupPort.clearedBatches.isEmpty())
    }

    @Test
    fun `clear history cancellation propagates instead of returning Result failure`() = runTest {
        val delegate = TestHistoryRepository()
        val historyRepository = object : HistoryRepository by delegate {
            override suspend fun clearAll(): Unit = throw CancellationException("cancelled")
        }
        val useCase = ClearBrowsingDataUseCase(historyRepository, TestBrowsingDataCleanupPort())

        assertFailsWith<CancellationException> {
            useCase(setOf(BrowsingDataCategory.HISTORY))
        }
    }
}
