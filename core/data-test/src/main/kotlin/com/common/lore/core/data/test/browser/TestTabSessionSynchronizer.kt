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
package com.common.lore.core.data.test.browser

import com.common.lore.core.data.browser.TabSessionSynchronizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TestTabSessionSynchronizer @Inject constructor() : TabSessionSynchronizer {

    private val _isRestored = MutableStateFlow(true)
    override val isRestored: StateFlow<Boolean> = _isRestored.asStateFlow()

    var observeCalls: Int = 0
    var backgroundCalls: Int = 0
    val trimLevels = mutableListOf<Int>()

    fun setRestored(restored: Boolean) {
        _isRestored.value = restored
    }

    override suspend fun ensureRestored() {
        _isRestored.value = true
    }

    override fun startObserving() {
        observeCalls++
    }

    override fun onAppBackgrounded() {
        backgroundCalls++
    }

    override fun onTrimMemory(level: Int) {
        trimLevels += level
    }
}
