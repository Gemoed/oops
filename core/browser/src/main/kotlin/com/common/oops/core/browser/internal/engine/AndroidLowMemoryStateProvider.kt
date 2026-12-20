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

import android.content.ComponentCallbacks2
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Low-memory state fed strictly from `OopsApplication.onTrimMemory(level)` so the app maintains
 * one authoritative `ComponentCallbacks2` entry point with zero duplicate listeners.
 */
@Singleton
internal class AndroidLowMemoryStateProvider @Inject constructor() : LowMemoryStateProvider {

    @Volatile
    private var lowMemory: Boolean = false

    override fun isLowMemory(): Boolean = lowMemory

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        lowMemory = when {
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> true

            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> true

            level <= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> false

            else -> lowMemory
        }
    }
}
