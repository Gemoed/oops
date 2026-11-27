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
package com.common.lore.core.browser

import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PersistedTab
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Public engine-agnostic contract for controlling multi-tab browser sessions, memory trimming,
 * and opaque session snapshot persistence.
 */
interface BrowserController {
    val sessionState: StateFlow<BrowserSessionState>
    val tabsState: StateFlow<BrowserTabsSnapshot>
    val persistedSnapshot: Flow<List<PersistedTab>>
    val interactionRequest: StateFlow<BrowserInteractionRequest?>
    val externalUriEvents: Flow<BrowserExternalUriEvent>
    val userMessages: Flow<String>

    // Navigation & active-tab controls (Phase 1 preserved)
    fun loadUrl(url: String)
    fun reload()
    fun stopLoading()
    fun goBack()
    fun goForward()
    fun exitFullscreen()

    /**
     * Asks the underlying engine session whether the webpage consumes back navigation.
     */
    suspend fun processBackPressed(): Boolean

    // Multi-tab lifecycle (Phase 2)
    fun openNewTab(url: String? = null, parentTabId: String? = null, select: Boolean = true): String
    fun selectTab(tabId: String)
    fun closeTab(tabId: String, selectParentIfExists: Boolean = true): Boolean
    fun closeTabs(tabIds: Set<String>): Int
    fun undoCloseTabs(): Boolean
    fun purgeExpiredTabs(tabIds: Set<String>)

    // Memory & lifecycle hooks (Phase 2)
    fun trimMemory(level: Int)
    fun flushActiveSessionState()
    fun captureActiveThumbnail()

    // Persistence hydration (Phase 2)
    fun restorePersistedSnapshot(tabs: List<PersistedTab>)
    fun currentPersistedSnapshot(): List<PersistedTab>

    // Interaction resolution methods (Phase 1 preserved)
    fun dismissScriptPrompt(requestId: String)
    fun confirmScriptDialog(requestId: String, accepted: Boolean)
    fun submitScriptPrompt(requestId: String, value: String?)
    fun resolveFileUpload(requestId: String, uriStrings: List<String>)
    fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>)
    fun resolveSitePermission(requestId: String, allow: Boolean)
    fun resolveDownload(requestId: String, confirmed: Boolean)
}
