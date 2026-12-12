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

import com.common.oops.core.model.browser.BrowserInteractionRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thread-safe FIFO queue scoping every prompt, permission, and download request to its owning
 * tab and origin so stale prompts and resources (`WebResponse.body`, upload temps) are cancelled
 * cleanly on tab close or cross-origin navigation.
 */
internal class TabScopedInteractionQueue {
    private val lock = Any()
    private val queue = ArrayDeque<TabScopedInteraction>()
    private val _current = MutableStateFlow<BrowserInteractionRequest?>(null)
    val current: StateFlow<BrowserInteractionRequest?> = _current.asStateFlow()

    fun enqueue(
        interaction: PendingInteraction,
        tabId: String = "",
        origin: String = "",
        cleanup: () -> Unit = {},
    ) {
        synchronized(lock) {
            queue.addLast(
                TabScopedInteraction(
                    requestId = interaction.request.requestId,
                    tabId = tabId,
                    origin = origin,
                    payload = interaction,
                    cleanup = cleanup,
                ),
            )
            _current.value = queue.firstOrNull()?.payload?.request
        }
    }

    inline fun <reified T : PendingInteraction> takeIfMatches(
        requestId: String,
        action: (T) -> Unit,
    ) {
        val popped: T? = synchronized(lock) {
            val head = queue.firstOrNull()
            val payload = head?.payload
            if (payload is T && head.requestId == requestId) {
                queue.removeFirst()
                _current.value = queue.firstOrNull()?.payload?.request
                payload
            } else {
                null
            }
        }
        if (popped != null) {
            action(popped)
        }
    }

    fun cancelForTab(tabId: String) {
        if (tabId.isBlank()) return
        val cancelled = synchronized(lock) {
            partitionAndRemove { it.tabId == tabId }
        }
        cancelled.forEach {
            it.payload.cancel()
            it.cleanup()
        }
    }

    fun cancelForNavigation(tabId: String, newOrigin: String) {
        if (tabId.isBlank()) return
        val cancelled = synchronized(lock) {
            partitionAndRemove { entry ->
                entry.tabId == tabId &&
                    entry.origin.isNotBlank() &&
                    !entry.origin.equals(newOrigin, ignoreCase = true)
            }
        }
        cancelled.forEach {
            it.payload.cancel()
            it.cleanup()
        }
    }

    fun clearAll() {
        val pending = synchronized(lock) {
            val copy = queue.toList()
            queue.clear()
            _current.value = null
            copy
        }
        pending.forEach {
            it.payload.cancel()
            it.cleanup()
        }
    }

    private fun partitionAndRemove(
        predicate: (TabScopedInteraction) -> Boolean,
    ): List<TabScopedInteraction> {
        val removed = mutableListOf<TabScopedInteraction>()
        val iterator = queue.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (predicate(item)) {
                removed += item
                iterator.remove()
            }
        }
        if (removed.isNotEmpty()) {
            _current.value = queue.firstOrNull()?.payload?.request
        }
        return removed
    }
}
