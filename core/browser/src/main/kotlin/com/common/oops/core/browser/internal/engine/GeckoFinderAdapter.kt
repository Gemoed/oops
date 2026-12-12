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
package com.common.oops.core.browser.internal.engine

import org.mozilla.geckoview.GeckoSession

internal class GeckoFinderAdapter(
    private val session: GeckoSession,
) : EngineFinderAdapter {
    override fun find(
        query: String?,
        forward: Boolean,
        highlightAll: Boolean,
        onResult: (EngineFinderAdapter.MatchResult) -> Unit,
    ) {
        if (highlightAll) {
            session.finder.setDisplayFlags(GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL)
        }
        val flags = when {
            query != null -> 0
            forward -> GeckoSession.FINDER_FIND_FORWARD
            else -> GeckoSession.FINDER_FIND_BACKWARDS
        }
        session.finder.find(query, flags).accept(
            { result ->
                if (result != null) {
                    onResult(
                        EngineFinderAdapter.MatchResult(
                            current = result.current,
                            total = result.total,
                        ),
                    )
                }
            },
            {},
        )
    }

    override fun clear() {
        session.finder.clear()
    }
}
