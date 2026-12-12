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
package com.common.oops.core.browser.internal

import com.common.oops.core.browser.internal.state.GeckoHistoryEmitter
import com.common.oops.core.model.browser.VisitedPageEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Test
import org.mozilla.geckoview.GeckoSession
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeckoHistoryEmitterTest {

    @Test
    fun `shouldRecordVisit filters redirects, errors, subframes, private mode, and app redirect`() {
        val emitter = GeckoHistoryEmitter(MutableSharedFlow(extraBufferCapacity = 4))
        val topLevel = GeckoSession.HistoryDelegate.VISIT_TOP_LEVEL

        assertTrue(
            emitter.shouldRecordVisit(
                url = "https://example.org/article",
                isPrivate = false,
                flags = topLevel,
                appRedirectUrl = null,
            ),
        )
        assertFalse(
            emitter.shouldRecordVisit(
                url = "https://example.org/article",
                isPrivate = true,
                flags = topLevel,
                appRedirectUrl = null,
            ),
        )
        assertFalse(
            emitter.shouldRecordVisit(
                url = "https://example.org/subframe",
                isPrivate = false,
                flags = 0,
                appRedirectUrl = null,
            ),
        )
        assertFalse(
            emitter.shouldRecordVisit(
                url = "https://example.org/error",
                isPrivate = false,
                flags = topLevel or GeckoSession.HistoryDelegate.VISIT_UNRECOVERABLE_ERROR,
                appRedirectUrl = null,
            ),
        )
        assertFalse(
            emitter.shouldRecordVisit(
                url = "https://example.org/redir-source",
                isPrivate = false,
                flags = topLevel or GeckoSession.HistoryDelegate.VISIT_REDIRECT_SOURCE,
                appRedirectUrl = null,
            ),
        )
        assertFalse(
            emitter.shouldRecordVisit(
                url = "https://example.org/redir-source-perm",
                isPrivate = false,
                flags = topLevel or GeckoSession.HistoryDelegate.VISIT_REDIRECT_SOURCE_PERMANENT,
                appRedirectUrl = null,
            ),
        )
        assertTrue(
            emitter.shouldRecordVisit(
                url = "https://example.org/redir-target",
                isPrivate = false,
                flags = topLevel or GeckoSession.HistoryDelegate.VISIT_REDIRECT_PERMANENT,
                appRedirectUrl = null,
            ),
        )
        assertFalse(
            emitter.shouldRecordVisit(
                url = "https://example.org/bounce",
                isPrivate = false,
                flags = topLevel,
                appRedirectUrl = "https://example.org/bounce",
            ),
        )
    }

    @Test
    fun `emitVisitedPageIfNormal emits only non-private http or https pages`() {
        val flow = MutableSharedFlow<VisitedPageEvent>(replay = 4)
        val emitter = GeckoHistoryEmitter(flow)

        emitter.emitVisitedPageIfNormal("about:blank", "Blank", isPrivate = false)
        emitter.emitVisitedPageIfNormal("https://secret.example", "Secret", isPrivate = true)
        emitter.emitVisitedPageIfNormal("https://example.org", "Example", isPrivate = false)

        assertEquals(listOf("https://example.org"), flow.replayCache.map { it.url })
    }
}
