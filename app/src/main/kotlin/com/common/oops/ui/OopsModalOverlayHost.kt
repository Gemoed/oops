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

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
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

private val NoOpTransitionSpec: AnimatedContentTransitionScope<*>.() -> ContentTransform = {
    EnterTransition.None togetherWith ExitTransition.None
}

/**
 * Shared vertical modal overlay host for full-screen secondary destinations (`Archive`,
 * `Downloads`, and `Settings`), handling exit-animation touch blocking, stray back swallowing,
 * and optional inner push/pop transitions.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OopsModalOverlayHost(
    isOpen: Boolean,
    isExitAnimating: Boolean,
    displayedEntries: List<NavEntry<NavKey>>,
    standardMotionScheme: MotionScheme,
    onBack: () -> Unit,
    onExitSettled: () -> Unit,
    rootBackEnabled: Boolean = false,
    innerTransitionSpec: AnimatedContentTransitionScope<*>.() -> ContentTransform = NoOpTransitionSpec,
    innerPopTransitionSpec: AnimatedContentTransitionScope<*>.() -> ContentTransform = NoOpTransitionSpec,
) {
    val swallowExitBackState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = swallowExitBackState,
        isBackEnabled = !isOpen && isExitAnimating,
        onBackCompleted = {
            // Swallow stray back presses while this overlay is still animating out.
        },
    )

    AnimatedVisibility(
        visible = isOpen && displayedEntries.isNotEmpty(),
        enter = OopsMotion.verticalModalEnterTransition(standardMotionScheme),
        exit = OopsMotion.verticalModalExitTransition(standardMotionScheme),
        modifier = Modifier.fillMaxSize(),
    ) {
        val isExitTransitionRunning = !isOpen &&
            (transition.currentState != EnterExitState.PostExit || transition.isRunning)
        LaunchedEffect(isOpen, transition.currentState, transition.targetState, transition.isRunning) {
            if (!isOpen &&
                transition.currentState == EnterExitState.PostExit &&
                transition.targetState == EnterExitState.PostExit &&
                !transition.isRunning
            ) {
                onExitSettled()
            }
        }
        if (displayedEntries.isNotEmpty()) {
            val rootBackState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
            NavigationBackHandler(
                state = rootBackState,
                isBackEnabled = isOpen && rootBackEnabled,
                onBackCompleted = onBack,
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
                    entries = displayedEntries,
                    onBack = onBack,
                    transitionSpec = innerTransitionSpec,
                    popTransitionSpec = innerPopTransitionSpec,
                    predictivePopTransitionSpec = { _ -> innerPopTransitionSpec() },
                )
            }
        }
    }
}
