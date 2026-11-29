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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.StateFlow

/**
 * Observes a per-tab cached [Bitmap] slot, warms it asynchronously from [thumbnailPath] on cache
 * miss, and memoizes the [ImageBitmap] wrapper for Compose drawing.
 */
@Composable
fun rememberTabThumbnail(
    tabId: String?,
    thumbnailPath: String?,
    thumbnailFlow: StateFlow<Bitmap?>?,
    onWarmFromDisk: suspend (String, String?) -> Unit,
): ImageBitmap? {
    if (tabId.isNullOrBlank() || thumbnailFlow == null) return null
    val currentBitmap by thumbnailFlow.collectAsState()
    LaunchedEffect(tabId, thumbnailPath, currentBitmap == null) {
        if (currentBitmap == null && !thumbnailPath.isNullOrBlank()) {
            onWarmFromDisk(tabId, thumbnailPath)
        }
    }
    return remember(currentBitmap) { currentBitmap?.asImageBitmap() }
}
