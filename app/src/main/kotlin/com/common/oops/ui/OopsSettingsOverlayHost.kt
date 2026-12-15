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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.ui.OopsMotion
import com.common.oops.feature.browser.api.BrowserNavKey

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OopsSettingsOverlayHost(
    appState: OopsAppState,
    isSettingsOpen: Boolean,
    isSettingsExitAnimating: Boolean,
    settingsEntriesSize: Int,
    displayedSettingsEntries: List<NavEntry<NavKey>>,
    standardMotionScheme: MotionScheme,
    onSettingsExitSettled: () -> Unit,
) {
    val swallowExitBackState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = swallowExitBackState,
        isBackEnabled = !isSettingsOpen && isSettingsExitAnimating,
        onBackCompleted = {
            // Swallow stray back presses while Settings is still animating out.
        },
    )

    AnimatedVisibility(
        visible = isSettingsOpen && displayedSettingsEntries.isNotEmpty(),
        enter = OopsMotion.verticalModalEnterTransition(standardMotionScheme),
        exit = OopsMotion.verticalModalExitTransition(standardMotionScheme),
        modifier = Modifier.fillMaxSize(),
    ) {
        val isExitTransitionRunning = !isSettingsOpen &&
            (transition.currentState != EnterExitState.PostExit || transition.isRunning)
        LaunchedEffect(isSettingsOpen, transition.currentState, transition.targetState, transition.isRunning) {
            if (!isSettingsOpen &&
                transition.currentState == EnterExitState.PostExit &&
                transition.targetState == EnterExitState.PostExit &&
                !transition.isRunning
            ) {
                onSettingsExitSettled()
            }
        }
        if (displayedSettingsEntries.isNotEmpty()) {
            val rootSettingsBackState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
            NavigationBackHandler(
                state = rootSettingsBackState,
                isBackEnabled = isSettingsOpen && settingsEntriesSize == 1,
                onBackCompleted = { appState.navigator.goBack() },
            )
            val touchBlockingModifier = if (isExitTransitionRunning) {
                Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            } else {
                Modifier
            }
            OopsBackground(modifier = Modifier.fillMaxSize().then(touchBlockingModifier)) {
                NavDisplay(
                    entries = displayedSettingsEntries,
                    onBack = {
                        if (appState.navigationState.currentKey != BrowserNavKey) {
                            appState.navigator.goBack()
                        }
                    },
                    transitionSpec = {
                        OopsMotion.horizontalPushTransitionSpec(standardMotionScheme)
                    },
                    popTransitionSpec = {
                        OopsMotion.horizontalPopTransitionSpec(standardMotionScheme)
                    },
                    predictivePopTransitionSpec = { _ ->
                        OopsMotion.horizontalPopTransitionSpec(standardMotionScheme)
                    },
                )
            }
        }
    }
}
