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

/**
 * Holds at most one pre-created, pre-opened engine session warmed while the search sheet is open
 * so tab creation on navigation commit can consume it immediately without paying session-open
 * latency (adapted from Firefox for Android `SpeculativeSessionFactory.kt`).
 */
internal class SpeculativeSessionHolder<S : Any>(
    private val createSession: (isPrivate: Boolean, isDesktopMode: Boolean) -> S,
    private val openSession: (S) -> Unit,
    private val closeSession: (S) -> Unit,
    private val attachCrashObserver: ((S, onDead: (S) -> Unit) -> Unit)? = null,
) {
    internal data class SpeculativeSessionEntry<S : Any>(
        val generation: Long,
        val isPrivate: Boolean,
        val isDesktopMode: Boolean,
        val session: S,
        @Volatile var isAlive: Boolean = true,
    )

    private val lock = Any()
    private var entry: SpeculativeSessionEntry<S>? = null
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
                current.isAlive &&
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
        attachCrashObserver?.invoke(created, ::markDead)
        openSession(created)

        var displaced: S? = null
        val kept = synchronized(lock) {
            if (expectedToken != null && generation != expectedToken) {
                displaced = created
                false
            } else {
                displaced = entry?.session
                entry = SpeculativeSessionEntry(
                    generation = ++generation,
                    isPrivate = isPrivate,
                    isDesktopMode = isDesktopMode,
                    session = created,
                    isAlive = true,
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
    ): S? {
        var deadToClose: S? = null
        val matched = synchronized(lock) {
            val current = entry ?: return@synchronized null
            if (!current.isAlive) {
                entry = null
                deadToClose = current.session
                return@synchronized null
            }
            if (current.isPrivate != isPrivate || current.isDesktopMode != isDesktopMode) {
                return@synchronized null
            }
            entry = null
            current.session
        }
        deadToClose?.let(closeSession)
        return matched
    }

    fun markDead(session: S) {
        val toClose = synchronized(lock) {
            val current = entry
            if (current != null && current.session === session) {
                current.isAlive = false
                entry = null
                current.session
            } else {
                null
            }
        }
        toClose?.let(closeSession)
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

    /** Policy changes and process crash/kill invalidate any pre-opened session immediately. */
    fun onPolicyChanged() = clear()

    fun onCrashOrKill() = clear()

    fun hasSession(
        isPrivate: Boolean? = null,
        isDesktopMode: Boolean? = null,
    ): Boolean = synchronized(lock) {
        val current = entry ?: return@synchronized false
        current.isAlive &&
            (isPrivate == null || current.isPrivate == isPrivate) &&
            (isDesktopMode == null || current.isDesktopMode == isDesktopMode)
    }
}
