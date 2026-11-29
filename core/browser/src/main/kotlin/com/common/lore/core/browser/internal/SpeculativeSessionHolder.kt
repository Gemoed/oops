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
package com.common.lore.core.browser.internal

/**
 * Holds at most one pre-created, pre-opened engine session warmed while the search sheet is open
 * so tab creation on navigation commit can consume it immediately without paying session-open
 * latency (adapted from Firefox for Android `SpeculativeSessionFactory.kt`).
 */
internal class SpeculativeSessionHolder<S : Any>(
    private val createSession: (isPrivate: Boolean, isDesktopMode: Boolean) -> S,
    private val openSession: (S) -> Unit,
    private val closeSession: (S) -> Unit,
) {
    private data class Entry<S : Any>(
        val session: S,
        val isPrivate: Boolean,
        val isDesktopMode: Boolean,
    )

    private val lock = Any()
    private var entry: Entry<S>? = null
    private var generation: Long = 0L

    fun nextPrepareToken(): Long = synchronized(lock) { generation }

    fun prepare(
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
        expectedToken: Long? = null,
    ): Boolean {
        val staleToClose = synchronized(lock) {
            if (expectedToken != null && generation != expectedToken) {
                return false
            }
            val current = entry
            if (current != null &&
                current.isPrivate == isPrivate &&
                current.isDesktopMode == isDesktopMode
            ) {
                return true
            }
            entry = null
            current?.session
        }
        staleToClose?.let(closeSession)

        val created = createSession(isPrivate, isDesktopMode)
        openSession(created)

        var displaced: S? = null
        val kept = synchronized(lock) {
            if (expectedToken != null && generation != expectedToken) {
                displaced = created
                false
            } else {
                displaced = entry?.session
                entry = Entry(
                    session = created,
                    isPrivate = isPrivate,
                    isDesktopMode = isDesktopMode,
                )
                true
            }
        }
        displaced?.let(closeSession)
        return kept
    }

    fun consumeIfMatches(
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): S? = synchronized(lock) {
        val current = entry ?: return@synchronized null
        if (current.isPrivate != isPrivate || current.isDesktopMode != isDesktopMode) {
            return@synchronized null
        }
        entry = null
        current.session
    }

    fun clear() {
        val stale = synchronized(lock) {
            generation++
            val current = entry
            entry = null
            current?.session
        }
        stale?.let(closeSession)
    }

    fun hasSession(
        isPrivate: Boolean? = null,
        isDesktopMode: Boolean? = null,
    ): Boolean = synchronized(lock) {
        val current = entry ?: return@synchronized false
        (isPrivate == null || current.isPrivate == isPrivate) &&
            (isDesktopMode == null || current.isDesktopMode == isDesktopMode)
    }
}
