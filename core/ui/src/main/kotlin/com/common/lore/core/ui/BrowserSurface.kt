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

import android.content.Context
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

/**
 * Renders the engine surface [View] inside Jetpack Compose without coupling `:core:ui` or Compose
 * types into `:core:browser`. Callers supply plain host callbacks from `BrowserSurfaceHost`.
 */
@Composable
fun BrowserSurface(
    selectedTabId: String?,
    hasPaintedFirstFrame: Boolean,
    createSurfaceView: (Context) -> View,
    applyFirstPaintCover: (View, Int) -> Unit,
    attachView: (View, String?) -> Unit,
    releaseView: (View) -> Unit,
    modifier: Modifier = Modifier,
    isContentVisible: Boolean = true,
    coverColor: Color = Color.Black,
) {
    var lastAttachedTabId by remember { mutableStateOf<String?>(null) }
    var lastPaintedFirstFrame by remember { mutableStateOf(hasPaintedFirstFrame) }
    var lastContentVisible by remember { mutableStateOf(isContentVisible) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            createSurfaceView(context).apply {
                visibility = if (isContentVisible) View.VISIBLE else View.INVISIBLE
                applyFirstPaintCover(this, coverColor.toArgb())
                lastAttachedTabId = selectedTabId
                lastPaintedFirstFrame = hasPaintedFirstFrame
                lastContentVisible = isContentVisible
                attachView(this, selectedTabId)
            }
        },
        update = { view ->
            if (lastContentVisible != isContentVisible) {
                view.visibility = if (isContentVisible) View.VISIBLE else View.INVISIBLE
                lastContentVisible = isContentVisible
            }
            if (selectedTabId != lastAttachedTabId || lastPaintedFirstFrame != hasPaintedFirstFrame) {
                if (selectedTabId != lastAttachedTabId && !hasPaintedFirstFrame) {
                    applyFirstPaintCover(view, coverColor.toArgb())
                }
                lastAttachedTabId = selectedTabId
                lastPaintedFirstFrame = hasPaintedFirstFrame
                attachView(view, selectedTabId)
            }
        },
        onRelease = releaseView,
    )
}

@ThemePreviews
@Composable
private fun BrowserSurfacePreview() {
    LoreTheme {
        BrowserSurface(
            selectedTabId = null,
            hasPaintedFirstFrame = false,
            createSurfaceView = { View(it) },
            applyFirstPaintCover = { _, _ -> },
            attachView = { _, _ -> },
            releaseView = {},
        )
    }
}
