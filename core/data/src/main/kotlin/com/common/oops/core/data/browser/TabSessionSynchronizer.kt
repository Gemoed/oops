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
package com.common.oops.core.data.browser

import kotlinx.coroutines.flow.StateFlow

/**
 * Coordinates cold-start tab restoration, debounced auto-save, background flushing,
 * and memory-trim forwarding between [com.common.oops.core.browser.BrowserController]
 * and [com.common.oops.core.data.repository.TabRepository].
 */
interface TabSessionSynchronizer {
    val isRestored: StateFlow<Boolean>
    suspend fun ensureRestored()
    fun startObserving()
    fun onAppPaused() = Unit
    fun onAppBackgrounded()
    fun onTrimMemory(level: Int)
}
