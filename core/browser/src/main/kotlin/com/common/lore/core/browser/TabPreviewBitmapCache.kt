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

import android.graphics.Bitmap
import com.common.lore.core.browser.internal.thumbnails.LruTabThumbnailCache
import kotlinx.coroutines.flow.StateFlow

/**
 * Transitional bridge delegating to [LruTabThumbnailCache] while UI consumers migrate to
 * DI-injected [com.common.lore.core.ui.TabThumbnailCache].
 */
object TabPreviewBitmapCache : BrowserThumbnailCache {

    internal val defaultInstance = LruTabThumbnailCache()

    override fun get(tabId: String?): Bitmap? = defaultInstance.get(tabId)

    override fun observeThumbnail(tabId: String): StateFlow<Bitmap?> = defaultInstance.observeThumbnail(tabId)

    override fun putPreallocated(tabId: String, bitmap: Bitmap) {
        defaultInstance.putPreallocated(tabId, bitmap)
    }

    override fun removeAll(tabIds: Collection<String>) {
        defaultInstance.removeAll(tabIds)
    }

    override suspend fun prewarmFromDisk(tabId: String, thumbnailPath: String?) {
        defaultInstance.prewarmFromDisk(tabId, thumbnailPath)
    }
}
