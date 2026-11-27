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

import com.common.lore.core.model.browser.BrowserInteractionRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal sealed interface PendingInteraction {
    val request: BrowserInteractionRequest
    fun cancel()

    class ScriptAlert(
        override val request: BrowserInteractionRequest.ScriptAlert,
        private val onDismiss: () -> Unit,
    ) : PendingInteraction {
        fun dismiss() = onDismiss()
        override fun cancel() = onDismiss()
    }

    class ScriptConfirm(
        override val request: BrowserInteractionRequest.ScriptConfirm,
        private val onResolve: (Boolean) -> Unit,
        private val onCancel: () -> Unit,
    ) : PendingInteraction {
        fun resolve(accepted: Boolean) = onResolve(accepted)
        override fun cancel() = onCancel()
    }

    class ScriptPrompt(
        override val request: BrowserInteractionRequest.ScriptPrompt,
        private val onResolve: (String?) -> Unit,
    ) : PendingInteraction {
        fun resolve(value: String?) = onResolve(value)
        override fun cancel() = onResolve(null)
    }

    class FileUpload(
        override val request: BrowserInteractionRequest.FileUpload,
        private val onResolve: (List<String>) -> Unit,
    ) : PendingInteraction {
        fun resolve(uris: List<String>) = onResolve(uris)
        override fun cancel() = onResolve(emptyList())
    }

    class OsPermission(
        override val request: BrowserInteractionRequest.OsPermission,
        private val onResolve: (Map<String, Boolean>) -> Unit,
        private val onCancel: () -> Unit,
    ) : PendingInteraction {
        fun resolve(grants: Map<String, Boolean>) = onResolve(grants)
        override fun cancel() = onCancel()
    }

    class SitePermission(
        override val request: BrowserInteractionRequest.SitePermission,
        private val onResolve: (Boolean) -> Unit,
    ) : PendingInteraction {
        fun resolve(allow: Boolean) = onResolve(allow)
        override fun cancel() = onResolve(false)
    }

    class DownloadConfirmation(
        override val request: BrowserInteractionRequest.DownloadConfirmation,
        private val onResolve: (Boolean) -> Unit,
    ) : PendingInteraction {
        fun resolve(confirmed: Boolean) = onResolve(confirmed)
        override fun cancel() = onResolve(false)
    }
}

/**
 * Thread-safe FIFO queue ensuring only one [BrowserInteractionRequest] is surfaced at a time
 * and every pending engine callback is resolved or cancelled cleanly.
 */
internal class InteractionQueue {
    private val lock = Any()
    private val queue = ArrayDeque<PendingInteraction>()
    private val _current = MutableStateFlow<BrowserInteractionRequest?>(null)
    val current: StateFlow<BrowserInteractionRequest?> = _current.asStateFlow()

    fun enqueue(interaction: PendingInteraction) {
        synchronized(lock) {
            queue.addLast(interaction)
            _current.value = queue.firstOrNull()?.request
        }
    }

    inline fun <reified T : PendingInteraction> takeIfMatches(
        requestId: String,
        action: (T) -> Unit,
    ) {
        val popped: T? = synchronized(lock) {
            val head = queue.firstOrNull()
            if (head is T && head.request.requestId == requestId) {
                queue.removeFirst()
                _current.value = queue.firstOrNull()?.request
                head
            } else {
                null
            }
        }
        if (popped != null) {
            action(popped)
        }
    }

    fun clearAll() {
        val pending = synchronized(lock) {
            val copy = queue.toList()
            queue.clear()
            _current.value = null
            copy
        }
        pending.forEach { it.cancel() }
    }
}
