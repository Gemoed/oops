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

import com.common.oops.core.data.repository.TabRepository
import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.TabPersistenceDiff
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TestTabRepository @Inject constructor() : TabRepository {

    private val _tabs = MutableStateFlow<List<PersistedTab>>(emptyList())
    override val tabs: Flow<List<PersistedTab>> = _tabs.asStateFlow()

    override suspend fun loadSnapshot(): List<PersistedTab> = _tabs.value

    override suspend fun saveSnapshot(tabs: List<PersistedTab>) {
        _tabs.value = tabs
    }

    override suspend fun applyDiff(diff: TabPersistenceDiff) {
        val removed = diff.removedIds.toSet()
        val updatedById = _tabs.value
            .filterNot { it.id in removed }
            .associateBy { it.id }
            .toMutableMap()
        for (tab in diff.changedOrAdded) {
            val existingState = updatedById[tab.id]?.serializedSessionState
            updatedById[tab.id] = if (tab.serializedSessionState == null && existingState != null) {
                tab.copy(serializedSessionState = existingState)
            } else {
                tab
            }
        }
        _tabs.value = updatedById.values.sortedWith(compareBy({ it.orderIndex }, { it.createdAtEpochMs }))
    }

    override suspend fun deleteTabs(tabIds: Set<String>) {
        _tabs.value = _tabs.value.filterNot { it.id in tabIds }
    }

    override suspend fun getSerializedSessionState(tabId: String): String? = _tabs.value.firstOrNull { it.id == tabId }?.serializedSessionState

    override suspend fun loadActiveTabSnapshot(): PersistedTab? = _tabs.value.firstOrNull { it.isSelected && !it.isArchived }
}
