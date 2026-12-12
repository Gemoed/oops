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
package com.common.oops.core.browser.internal.state

import org.mozilla.geckoview.GeckoSession

/**
 * Detaches and returns live [GeckoSession] instances selected for background suspension
 * during severe memory trim callbacks without performing blocking session calls under locks.
 */
internal object MemoryTrimSessionCollector {
    fun collect(
        stateStore: MultiTabStateStore,
        sessionHolders: Map<String, GeckoSessionHolder>,
    ): List<GeckoSession> {
        val targetIds = stateStore.selectTabIdsToSuspend(MultiTabStateStore.MIN_ACTIVE_TABS)
        if (targetIds.isEmpty()) return emptyList()
        val sessions = mutableListOf<GeckoSession>()
        for (tabId in targetIds) {
            val holder = sessionHolders[tabId]
            val session = holder?.session
            if (session != null) {
                sessions += session
                holder.session = null
                holder.awaitingExternalOpen = false
            }
            stateStore.updateTab(tabId) { it.copy(isEngineSessionLive = false) }
        }
        return sessions
    }
}
