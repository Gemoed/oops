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

import com.common.lore.core.browser.internal.engine.SpeculativeSessionHolder
import com.common.lore.core.browser.internal.state.MultiTabStateStore
import com.common.lore.core.model.browser.BrowserSessionState
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SpeculativeSessionAndPaintSequenceTest {

    private class FakeEngineSession(
        val id: Int,
        val isPrivate: Boolean,
        val isDesktopMode: Boolean,
    ) {
        var opened = false
        var closed = false
    }

    @Test
    fun `prepare reuses matching session and replaces mismatched mode`() {
        var nextId = 1
        val created = mutableListOf<FakeEngineSession>()
        val holder = SpeculativeSessionHolder(
            createSession = { isPrivate, isDesktopMode ->
                FakeEngineSession(nextId++, isPrivate, isDesktopMode).also { created += it }
            },
            openSession = { it.opened = true },
            closeSession = { it.closed = true },
        )

        assertTrue(holder.prepare(isPrivate = false, isDesktopMode = false))
        assertEquals(1, created.size)
        assertTrue(created[0].opened)
        assertFalse(created[0].closed)
        assertTrue(holder.hasSession(isPrivate = false, isDesktopMode = false))

        // Repeating prepare with identical mode reuses existing session
        assertTrue(holder.prepare(isPrivate = false, isDesktopMode = false))
        assertEquals(1, created.size)
        assertFalse(created[0].closed)

        // Toggling to private closes previous session and opens a private one
        assertTrue(holder.prepare(isPrivate = true, isDesktopMode = false))
        assertEquals(2, created.size)
        assertTrue(created[0].closed)
        assertTrue(created[1].opened)
        assertFalse(created[1].closed)
        assertTrue(holder.hasSession(isPrivate = true, isDesktopMode = false))
    }

    @Test
    fun `consumeIfMatches returns warmed session once and respects mode match`() {
        var nextId = 1
        val holder = SpeculativeSessionHolder(
            createSession = { isPrivate, isDesktopMode ->
                FakeEngineSession(nextId++, isPrivate, isDesktopMode)
            },
            openSession = { it.opened = true },
            closeSession = { it.closed = true },
        )

        holder.prepare(isPrivate = true, isDesktopMode = false)

        // Normal tab consume does not consume private speculative session
        assertNull(holder.consumeIfMatches(isPrivate = false, isDesktopMode = false))
        assertTrue(holder.hasSession(isPrivate = true, isDesktopMode = false))

        val consumed = holder.consumeIfMatches(isPrivate = true, isDesktopMode = false)
        assertTrue(consumed != null && consumed.isPrivate && consumed.opened)
        assertFalse(holder.hasSession())

        // Second consume returns null
        assertNull(holder.consumeIfMatches(isPrivate = true, isDesktopMode = false))
    }

    @Test
    fun `clear closes warmed session and invalidates pending prepare token`() {
        var nextId = 1
        val created = mutableListOf<FakeEngineSession>()
        val holder = SpeculativeSessionHolder(
            createSession = { isPrivate, isDesktopMode ->
                FakeEngineSession(nextId++, isPrivate, isDesktopMode).also { created += it }
            },
            openSession = { it.opened = true },
            closeSession = { it.closed = true },
        )

        val staleToken = holder.nextPrepareToken()
        assertTrue(holder.prepare(isPrivate = false))
        holder.clear()

        assertTrue(created[0].closed)
        assertFalse(holder.hasSession())

        // Stale prepare posted before clear must not resurrect a speculative session
        assertFalse(holder.prepare(isPrivate = false, expectedToken = staleToken))
        assertEquals(1, created.size)
    }

    @Test
    fun `pagePaintSequence defaults to 0 and increments monotonically per paint on existing tab`() {
        assertEquals(0, BrowserSessionState().pagePaintSequence)

        val store = MultiTabStateStore(clock = { 1_000L })
        val tab = store.openNewTab(url = "https://example.org", select = true)
        assertSame(tab.id, store.selectedTabId)
        assertEquals(0, store.toActiveSessionState().pagePaintSequence)
        assertTrue(store.toActiveSessionState().hasPaintedFirstFrame)

        // Simulate FCP / pageStop advancing paint sequence twice across navigations
        store.updateTab(tab.id) { record ->
            record.copy(
                sessionState = record.sessionState.copy(
                    hasPaintedFirstFrame = true,
                    pagePaintSequence = record.sessionState.pagePaintSequence + 1,
                ),
            )
        }
        assertEquals(1, store.toActiveSessionState().pagePaintSequence)

        store.updateTab(tab.id) { record ->
            record.copy(
                sessionState = record.sessionState.copy(
                    currentUrl = "https://kotlinlang.org",
                    hasPaintedFirstFrame = true,
                    pagePaintSequence = record.sessionState.pagePaintSequence + 1,
                ),
            )
        }
        assertEquals(2, store.toActiveSessionState().pagePaintSequence)
    }
}
