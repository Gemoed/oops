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
package com.common.oops.feature.tabs.impl

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.common.oops.core.model.browser.TabSummary

/**
 * Coordinates transient exit-freezing, closing-transition suppression, and selection-snap
 * suppression across [TabsSheetScreen] without mutating `MutableState` inline during composition.
 */
@Stable
internal class TabsSheetTransitionState(initialTabsEmpty: Boolean) {
    var frozenTabsDuringExit by mutableStateOf<List<TabSummary>?>(null)
    var frozenSelectedTabIdDuringExit by mutableStateOf<String?>(null)
    var isEmptyStageSuppressedDuringClose by mutableStateOf(false)
    var lastObservedEmpty by mutableStateOf(initialTabsEmpty)
    var freezeEmptyDuringNavExit by mutableStateOf(false)
    var selectionSnapSuppressionToken by mutableIntStateOf(0)
        private set

    fun requestSuppressNextSelectionSnap(): Int = ++selectionSnapSuppressionToken

    fun reset() {
        frozenTabsDuringExit = null
        frozenSelectedTabIdDuringExit = null
        isEmptyStageSuppressedDuringClose = false
        freezeEmptyDuringNavExit = false
        selectionSnapSuppressionToken = 0
    }
}

@Composable
internal fun rememberTabsSheetTransitionState(
    tabs: List<TabSummary>,
    isNavExiting: Boolean,
    suppressSharedTransition: Boolean,
): TabsSheetTransitionState {
    val state = remember { TabsSheetTransitionState(initialTabsEmpty = tabs.isEmpty()) }
    val isTabsEmpty = tabs.isEmpty()

    LaunchedEffect(isNavExiting, suppressSharedTransition, isTabsEmpty, state.frozenTabsDuringExit) {
        val isExiting = isNavExiting || suppressSharedTransition
        if (isExiting && state.lastObservedEmpty && state.frozenTabsDuringExit == null) {
            state.freezeEmptyDuringNavExit = true
        } else if (!isExiting) {
            state.lastObservedEmpty = isTabsEmpty
            state.freezeEmptyDuringNavExit = false
        }
    }

    LaunchedEffect(isTabsEmpty, state.freezeEmptyDuringNavExit, state.frozenTabsDuringExit) {
        val hasDisplayTabs = !state.freezeEmptyDuringNavExit &&
            (state.frozenTabsDuringExit ?: tabs).isNotEmpty()
        if (hasDisplayTabs && state.isEmptyStageSuppressedDuringClose) {
            state.isEmptyStageSuppressedDuringClose = false
        }
    }

    DisposableEffect(state) {
        onDispose { state.reset() }
    }

    return state
}
