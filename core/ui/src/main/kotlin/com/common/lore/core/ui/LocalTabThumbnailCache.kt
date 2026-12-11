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
package com.common.lore.core.ui

import android.graphics.Bitmap
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private object NoOpTabThumbnailCache : TabThumbnailCache {
    private val emptyFlow = MutableStateFlow<Bitmap?>(null)
    override fun get(tabId: String?): Bitmap? = null
    override fun observeThumbnail(tabId: String): StateFlow<Bitmap?> = emptyFlow
    override fun putPreallocated(tabId: String, bitmap: Bitmap) = Unit
    override fun removeAll(tabIds: Collection<String>) = Unit
    override suspend fun prewarmFromDisk(tabId: String, thumbnailPath: String?) = Unit
}

/**
 * Provides the DI-backed [TabThumbnailCache] across feature composables without coupling
 * `:feature:*` modules to `:core:browser`.
 */
val LocalTabThumbnailCache = staticCompositionLocalOf<TabThumbnailCache> { NoOpTabThumbnailCache }
