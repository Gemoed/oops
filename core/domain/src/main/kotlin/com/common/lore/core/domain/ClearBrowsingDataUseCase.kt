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
package com.common.lore.core.domain

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.model.data.BrowsingDataCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Coordinates erasing selected [BrowsingDataCategory] items across Room browsing history and
 * GeckoView storage.
 */
class ClearBrowsingDataUseCase @Inject constructor(
    private val historyRepository: HistoryRepository,
    private val browserController: BrowserController,
) {
    fun observeOpenTabCount(): Flow<Int> = browserController.tabsState.map { it.tabs.size }

    fun observeHistoryCount(): Flow<Int> = historyRepository.observeHistory().map { it.size }
    suspend operator fun invoke(categories: Set<BrowsingDataCategory>): Result<Unit> {
        if (categories.isEmpty()) return Result.success(Unit)
        if (BrowsingDataCategory.OPEN_TABS in categories) {
            val openTabIds = browserController.tabsState.value.tabs.mapTo(mutableSetOf()) { it.id }
            if (openTabIds.isNotEmpty()) {
                browserController.closeTabs(openTabIds)
            }
        }
        val historyResult = if (BrowsingDataCategory.HISTORY in categories) {
            runCatching { historyRepository.clearAll() }
        } else {
            Result.success(Unit)
        }
        val engineCategories = categories - BrowsingDataCategory.HISTORY - BrowsingDataCategory.OPEN_TABS
        val engineResult = if (engineCategories.isNotEmpty()) {
            browserController.clearEngineData(engineCategories)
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
