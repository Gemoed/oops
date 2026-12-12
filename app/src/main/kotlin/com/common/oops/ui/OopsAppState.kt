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
package com.common.oops.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.common.oops.core.data.util.NetworkMonitor
import com.common.oops.core.navigation.NavigationState
import com.common.oops.core.navigation.Navigator
import com.common.oops.core.navigation.rememberNavigationState
import com.common.oops.core.ui.TrackDisposableJank
import com.common.oops.feature.browser.api.BrowserNavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Composable
fun rememberOopsAppState(
    networkMonitor: NetworkMonitor,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
    navigationState: NavigationState = rememberNavigationState(
        startKey = BrowserNavKey,
        topLevelKeys = setOf(BrowserNavKey),
    ),
): OopsAppState {
    NavigationTrackingSideEffect(navigationState)
    val navigator = remember(navigationState) { Navigator(navigationState) }
    return remember(navigationState, navigator, coroutineScope, networkMonitor) {
        OopsAppState(
            navigationState = navigationState,
            navigator = navigator,
            coroutineScope = coroutineScope,
            networkMonitor = networkMonitor,
        )
    }
}

@Stable
class OopsAppState(
    val navigationState: NavigationState,
    val navigator: Navigator,
    coroutineScope: CoroutineScope,
    networkMonitor: NetworkMonitor,
) {
    val isOffline: StateFlow<Boolean> = networkMonitor.isOnline
        .map(Boolean::not)
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )
}

@Composable
private fun NavigationTrackingSideEffect(navigationState: NavigationState) {
    TrackDisposableJank(navigationState.currentKey) { metricsHolder ->
        metricsHolder.state?.putState("Navigation", navigationState.currentKey.toString())
        onDispose {
            metricsHolder.state?.removeState("Navigation")
        }
    }
}
