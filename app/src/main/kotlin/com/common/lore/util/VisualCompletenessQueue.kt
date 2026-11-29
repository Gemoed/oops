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
package com.common.lore.util

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Queues non-critical startup work (WorkManager sync, profile verification) until the first
 * interactive UI frame is visually complete, mirroring Firefox for Android's
 * `VisualCompletenessQueue` to eliminate main-thread frame skips during cold launch.
 */
@Singleton
class VisualCompletenessQueue @Inject constructor() {

    private val isReady = AtomicBoolean(false)
    private val pendingTasks = ConcurrentLinkedQueue<() -> Unit>()

    fun runIfReadyOrQueue(task: () -> Unit) {
        if (isReady.get()) {
            task()
            return
        }
        pendingTasks.add(task)
        if (isReady.get()) {
            flushPendingTasks()
        }
    }

    fun attachVisualCompletenessReady() {
        if (isReady.compareAndSet(false, true)) {
            flushPendingTasks()
        }
    }

    private fun flushPendingTasks() {
        while (true) {
            val next = pendingTasks.poll() ?: break
            runCatching(next)
        }
    }
}
