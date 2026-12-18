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
package com.common.oops.core.domain.port

import com.common.oops.core.model.browser.BrowserTabsSnapshot
import kotlinx.coroutines.flow.StateFlow

/**
 * Narrow domain port for tab switcher and archived-tab management without exposing `:core:browser`
 * engine contracts to feature modules.
 */
interface TabControlPort {
    val tabsState: StateFlow<BrowserTabsSnapshot>
    val activeLoadingTabId: StateFlow<String?>

    fun selectTab(tabId: String)

    fun closeTab(tabId: String, selectParentIfExists: Boolean = true): Boolean

    fun closeTabs(tabIds: Set<String>): Int

    fun archiveTab(tabId: String, selectParentIfExists: Boolean = true): Boolean = closeTab(tabId, selectParentIfExists)

    fun archiveTabs(tabIds: Set<String>): Int = closeTabs(tabIds)

    fun undoCloseTabs(): Boolean

    fun clearUndoSnapshot()

    fun purgeExpiredTabs(tabIds: Set<String>)

    fun openUrlInActiveOrNewTab(url: String)
}
