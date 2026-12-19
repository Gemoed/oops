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
package com.common.oops.core.browser.testing

import android.graphics.Bitmap
import com.common.oops.core.browser.BrowserThumbnailCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory test double for [BrowserThumbnailCache].
 */
@Singleton
class FakeTabThumbnailCache @Inject constructor() : BrowserThumbnailCache {
    private val bitmaps = ConcurrentHashMap<String, Bitmap>()
    private val flows = ConcurrentHashMap<String, MutableStateFlow<Bitmap?>>()
    val prewarmedRequests = mutableListOf<Pair<String, String?>>()

    override fun get(tabId: String?): Bitmap? = tabId?.let { bitmaps[it] }

    override fun observeThumbnail(tabId: String): StateFlow<Bitmap?> = flows.getOrPut(tabId) { MutableStateFlow(bitmaps[tabId]) }.asStateFlow()

    override fun putPreallocated(tabId: String, bitmap: Bitmap) {
        bitmaps[tabId] = bitmap
        flows.getOrPut(tabId) { MutableStateFlow(bitmap) }.value = bitmap
    }

    override fun removeAll(tabIds: Collection<String>) {
        for (tabId in tabIds) {
            bitmaps.remove(tabId)
            flows[tabId]?.value = null
        }
    }

    override suspend fun prewarmFromDisk(tabId: String, thumbnailPath: String?) {
        prewarmedRequests += tabId to thumbnailPath
    }

    override fun trimMemory(level: Int) {
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            evictAll()
        }
    }

    override fun evictAll() {
        bitmaps.clear()
        flows.values.forEach { it.value = null }
        flows.entries.removeIf { it.value.subscriptionCount.value == 0 }
    }
}
