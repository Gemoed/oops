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
package com.common.lore.core.data.test.browser

import com.common.lore.core.data.browser.BrowsingDataCleanupPort
import com.common.lore.core.model.data.BrowsingDataCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TestBrowsingDataCleanupPort @Inject constructor() : BrowsingDataCleanupPort {
    val openTabCount = MutableStateFlow(0)
    val clearedBatches = mutableListOf<Set<BrowsingDataCategory>>()
    var closeAllOpenTabsCallCount = 0
    var engineResult: Result<Unit> = Result.success(Unit)

    override fun observeOpenTabCount(): Flow<Int> = openTabCount.asStateFlow()

    override suspend fun closeAllOpenTabs() {
        closeAllOpenTabsCallCount++
        openTabCount.value = 0
    }

    override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> {
        clearedBatches += categories
        return engineResult
    }
}
