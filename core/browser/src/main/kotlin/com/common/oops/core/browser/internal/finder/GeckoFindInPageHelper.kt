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
package com.common.oops.core.browser.internal.finder

import com.common.oops.core.browser.FindInPageController
import com.common.oops.core.browser.internal.controller.GeckoBrowserController
import com.common.oops.core.model.browser.BrowserSessionState
import org.mozilla.geckoview.GeckoSession

/**
 * Coordinates GeckoView in-page finder operations and state updates for [GeckoBrowserController].
 */
internal class GeckoFindInPageHelper(
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val updateTabSessionState: (String, (BrowserSessionState) -> BrowserSessionState) -> Unit,
    private val activeFinderInfo: () -> Triple<String, GeckoSession?, String>?,
    private val selectedTabIdProvider: () -> String? = { activeFinderInfo()?.first },
) : FindInPageController {
    override fun startFindInPage() = startFindInPage(selectedTabIdProvider())

    fun startFindInPage(selectedTabId: String?) {
        val tabId = selectedTabId ?: return
        updateTabSessionState(tabId) { state ->
            state.copy(findInPage = FindInPageMapper.openBar(state.findInPage))
        }
    }

    override fun findInPage(query: String) {
        val (selectedId, session, _) = activeFinderInfo() ?: return
        updateTabSessionState(selectedId) { state -> state.copy(findInPage = FindInPageMapper.startSearch(query)) }
        val activeSession = session ?: return
        if (query.isEmpty()) {
            runOnMainThread { activeSession.finder.clear() }
            return
        }
        runFind(selectedId = selectedId, session = activeSession, query = query, flags = 0, expectedQuery = query)
    }

    override fun findNextInPage(forward: Boolean) {
        val (selectedId, session, currentQuery) = activeFinderInfo() ?: return
        if (currentQuery.isEmpty()) return
        val activeSession = session ?: return
        val flags = if (forward) GeckoSession.FINDER_FIND_FORWARD else GeckoSession.FINDER_FIND_BACKWARDS
        runFind(selectedId = selectedId, session = activeSession, query = null, flags = flags, expectedQuery = null)
    }

    override fun clearFindInPage() {
        val (selectedId, session, _) = activeFinderInfo() ?: return
        updateTabSessionState(selectedId) { state ->
            state.copy(findInPage = FindInPageMapper.cleared())
        }
        session?.let { s -> runOnMainThread { s.finder.clear() } }
    }

    private fun runFind(
        selectedId: String,
        session: GeckoSession,
        query: String?,
        flags: Int,
        expectedQuery: String?,
    ) {
        runOnMainThread {
            if (query != null) {
                session.finder.setDisplayFlags(GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL)
            }
            session.finder.find(query, flags).accept(
                { result ->
                    if (result != null) {
                        updateTabSessionState(selectedId) { state ->
                            if (expectedQuery != null && state.findInPage.query != expectedQuery) {
                                state
                            } else {
                                state.copy(
                                    findInPage = FindInPageMapper.applyResult(
                                        current = state.findInPage,
                                        query = expectedQuery ?: state.findInPage.query,
                                        currentOrdinal = result.current,
                                        totalMatches = result.total,
                                    ),
                                )
                            }
                        }
                    }
                },
                {},
            )
        }
    }
}
