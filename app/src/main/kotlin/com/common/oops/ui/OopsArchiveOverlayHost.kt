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
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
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
import com.common.oops.feature.archive.api.ArchiveNavKey

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OopsArchiveOverlayHost(
    appState: OopsAppState,
    isArchiveOpen: Boolean,
    isArchiveExitAnimating: Boolean,
    displayedArchiveEntries: List<NavEntry<NavKey>>,
    standardMotionScheme: MotionScheme,
    onArchiveExitSettled: () -> Unit,
) {
    val swallowExitBackState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = swallowExitBackState,
        isBackEnabled = !isArchiveOpen && isArchiveExitAnimating,
        onBackCompleted = {
            // Swallow stray back presses while Archived tabs is still animating out.
        },
    )

    AnimatedVisibility(
        visible = isArchiveOpen && displayedArchiveEntries.isNotEmpty(),
        enter = OopsMotion.verticalModalEnterTransition(standardMotionScheme),
        exit = OopsMotion.verticalModalExitTransition(standardMotionScheme),
        modifier = Modifier.fillMaxSize(),
    ) {
        val isExitTransitionRunning = !isArchiveOpen &&
            (transition.currentState != EnterExitState.PostExit || transition.isRunning)
        LaunchedEffect(isArchiveOpen, transition.currentState, transition.targetState, transition.isRunning) {
            if (!isArchiveOpen &&
                transition.currentState == EnterExitState.PostExit &&
                transition.targetState == EnterExitState.PostExit &&
                !transition.isRunning
            ) {
                onArchiveExitSettled()
            }
        }
        if (displayedArchiveEntries.isNotEmpty()) {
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
                    entries = displayedArchiveEntries,
                    onBack = {
                        if (appState.navigationState.currentKey == ArchiveNavKey) {
                            appState.navigator.goBack()
                        }
                    },
                    transitionSpec = {
                        EnterTransition.None togetherWith ExitTransition.None
                    },
                    popTransitionSpec = {
                        EnterTransition.None togetherWith ExitTransition.None
                    },
                    predictivePopTransitionSpec = { _ ->
                        EnterTransition.None togetherWith ExitTransition.None
                    },
                )
            }
        }
    }
}
