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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.browser.internal.GeckoBrowserController
import com.common.lore.core.browser.internal.LoreGeckoView

/**
 * Renders the active browser viewport for [controller] inside Jetpack Compose while keeping
 * all GeckoView types encapsulated inside `:core:browser`.
 */
@Composable
fun BrowserSurface(
    controller: BrowserController,
    modifier: Modifier = Modifier,
    isContentVisible: Boolean = true,
    coverColor: Color = Color.Black,
) {
    val geckoController = controller as? GeckoBrowserController ?: return
    val tabsSnapshot by controller.tabsState.collectAsStateWithLifecycle()
    val sessionState by controller.sessionState.collectAsStateWithLifecycle()
    val selectedTabId = tabsSnapshot.selectedTabId
    val hasPaintedFirstFrame = sessionState.hasPaintedFirstFrame
    var lastAttachedTabId by remember { mutableStateOf<String?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            LoreGeckoView(context).apply {
                visibility = if (isContentVisible) View.VISIBLE else View.INVISIBLE
                applyFirstPaintCover(coverColor.toArgb())
                lastAttachedTabId = selectedTabId
                geckoController.attachView(this, selectedTabId)
            }
        },
        update = { view ->
            view.visibility = if (isContentVisible) View.VISIBLE else View.INVISIBLE
            if (selectedTabId != lastAttachedTabId) {
                if (!hasPaintedFirstFrame) {
                    view.applyFirstPaintCover(coverColor.toArgb())
                }
                lastAttachedTabId = selectedTabId
            }
            geckoController.attachView(view, selectedTabId)
        },
        onRelease = { view ->
            view.releaseSession()
        },
    )
}
