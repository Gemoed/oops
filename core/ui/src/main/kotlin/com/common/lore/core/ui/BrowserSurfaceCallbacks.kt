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
import androidx.compose.runtime.Immutable

/**
 * Consolidated immutable host callbacks for [BrowserSurface] replacing multiple individual lambda
 * parameters so Compose can skip recompositions cleanly.
 */
@Immutable
data class BrowserSurfaceCallbacks(
    val createSurfaceView: (Context) -> View,
    val applyFirstPaintCover: (View, Int) -> Unit,
    val attachView: (View, String?) -> Unit,
    val releaseView: (View) -> Unit,
    val onUpdateCornerRadiusPx: (View, Float) -> Unit = { _, _ -> },
    val onUpdateDynamicToolbarMaxHeight: (View, Int) -> Unit = { _, _ -> },
    val onUpdateVerticalClipping: (View, Int) -> Unit = { _, _ -> },
    val onUpdateScrollOnlyMode: (View, Boolean) -> Unit = { _, _ -> },
)
