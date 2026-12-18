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
package com.common.oops.browser

import com.common.oops.core.browser.BrowserNavigationController
import com.common.oops.core.browser.BrowserPrivacyController
import com.common.oops.core.browser.BrowserTabController
import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.domain.port.BrowsingDataCleanupPort
import com.common.oops.core.domain.port.OpenUrlPort
import com.common.oops.core.domain.port.TabControlPort
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.data.BrowsingDataCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class BrowserBrowsingDataCleanupPort @Inject constructor(
    private val tabController: BrowserTabController,
    private val privacyController: BrowserPrivacyController,
) : BrowsingDataCleanupPort {
    override fun observeOpenTabCount(): Flow<Int> = tabController.tabsState.map { it.tabs.size }.distinctUntilChanged()

    override suspend fun closeAllOpenTabs() {
        val openTabIds = tabController.tabsState.value.tabs.mapTo(mutableSetOf()) { it.id }
        if (openTabIds.isNotEmpty()) {
            tabController.closeTabs(openTabIds)
        }
    }

    override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> = privacyController.clearEngineData(categories)
}

@Singleton
internal class BrowserOpenUrlPort @Inject constructor(
    private val navigationController: BrowserNavigationController,
) : OpenUrlPort {
    override fun openUrlInActiveOrNewTab(url: String) {
        navigationController.openUrlInActiveOrNewTab(url)
    }
}

@Singleton
internal class BrowserTabControlPort @Inject constructor(
    private val tabController: BrowserTabController,
    private val navigationController: BrowserNavigationController,
    @ApplicationScope private val appScope: CoroutineScope,
) : TabControlPort {

    override val tabsState: StateFlow<BrowserTabsSnapshot> = tabController.tabsState

    override val activeLoadingTabId: StateFlow<String?> = navigationController.activeProgressState
        .map { if (it.isLoading) it.tabId else null }
        .distinctUntilChanged()
        .stateIn(
            scope = appScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    override fun selectTab(tabId: String) = tabController.selectTab(tabId)

    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean = tabController.closeTab(tabId, selectParentIfExists)

    override fun closeTabs(tabIds: Set<String>): Int = tabController.closeTabs(tabIds)

    override fun archiveTab(tabId: String, selectParentIfExists: Boolean): Boolean = tabController.archiveTab(tabId, selectParentIfExists)

    override fun archiveTabs(tabIds: Set<String>): Int = tabController.archiveTabs(tabIds)

    override fun undoCloseTabs(): Boolean = tabController.undoCloseTabs()

    override fun clearUndoSnapshot() = tabController.clearUndoSnapshot()

    override fun purgeExpiredTabs(tabIds: Set<String>) = tabController.purgeExpiredTabs(tabIds)

    override fun openUrlInActiveOrNewTab(url: String) = navigationController.openUrlInActiveOrNewTab(url)
}
