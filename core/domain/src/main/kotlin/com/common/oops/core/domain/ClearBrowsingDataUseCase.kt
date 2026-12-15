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
import com.common.oops.core.domain.port.BrowsingDataCleanupPort
import com.common.oops.core.model.data.BrowsingDataCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Coordinates erasing selected [BrowsingDataCategory] items across Room browsing history and
 * GeckoView storage via [BrowsingDataCleanupPort].
 */
class ClearBrowsingDataUseCase @Inject constructor(
    private val historyRepository: HistoryRepository,
    private val cleanupPort: BrowsingDataCleanupPort,
) {
    fun observeOpenTabCount(): Flow<Int> = cleanupPort.observeOpenTabCount()

    fun observeHistoryCount(): Flow<Int> = historyRepository.observeHistoryCount()
    suspend operator fun invoke(categories: Set<BrowsingDataCategory>): Result<Unit> {
        if (categories.isEmpty()) return Result.success(Unit)
        if (BrowsingDataCategory.OPEN_TABS in categories) {
            cleanupPort.closeAllOpenTabs()
        }
        val historyResult = if (BrowsingDataCategory.HISTORY in categories) {
            try {
                historyRepository.clearAll()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
        } else {
            Result.success(Unit)
        }
        val engineCategories = categories - BrowsingDataCategory.HISTORY - BrowsingDataCategory.OPEN_TABS
        val engineResult = if (engineCategories.isNotEmpty()) {
            cleanupPort.clearEngineData(engineCategories)
        } else {
            Result.success(Unit)
        }
        return when {
            historyResult.isFailure -> historyResult
            engineResult.isFailure -> engineResult
            else -> Result.success(Unit)
        }
    }
}
