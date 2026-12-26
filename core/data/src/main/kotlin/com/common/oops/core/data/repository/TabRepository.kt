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

import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.TabPersistenceDiff
import kotlinx.coroutines.flow.Flow

/**
 * Persistence boundary for open active and archived browser tabs.
 */
interface TabRepository {
    val tabs: Flow<List<PersistedTab>>
    suspend fun loadSnapshot(): List<PersistedTab>
    suspend fun saveSnapshot(tabs: List<PersistedTab>)
    suspend fun applyDiff(diff: TabPersistenceDiff)
    suspend fun deleteTabs(tabIds: Set<String>)
    suspend fun getSerializedSessionState(tabId: String): String? = null

    /** Selected normal-mode tab metadata + serialized session state in one DB round-trip. */
    suspend fun loadActiveTabSnapshot(): PersistedTab? = null
}
