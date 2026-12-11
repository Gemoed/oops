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
package com.common.lore.feature.browser.impl.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

/**
 * Determines the exit choreography of [LoreBottomSheet].
 */
internal enum class SheetExitMode {
    CANCEL,
    COMMIT,
}

/**
 * Coordinates the search-sheet commit exit, clean viewport transition veil, and unified
 * webpage + bottom-bar fade-in across all search-commit entry points.
 */
@Immutable
internal sealed interface SearchCommitTransitionState {
    data object Idle : SearchCommitTransitionState

    @Immutable
    data class Committing(
        val targetTabId: String?,
        val previousSelectedTabId: String?,
        val isNewTabCommit: Boolean,
        val paintSeqBaseline: Int,
        val isPrivate: Boolean,
        val sheetExitCompleted: Boolean = false,
        val pageReady: Boolean = false,
    ) : SearchCommitTransitionState

    @Immutable
    data class Revealing(
        val isPrivate: Boolean,
    ) : SearchCommitTransitionState
}

@Stable
internal class SearchCommitTransitionCoordinator {
    var state: SearchCommitTransitionState by mutableStateOf(SearchCommitTransitionState.Idle)
        private set

    val isVeilActive: Boolean
        get() = state !is SearchCommitTransitionState.Idle

    fun beginCommit(
        isNewTabCommit: Boolean,
        currentSelectedTabId: String?,
        currentPaintSequence: Int,
        isPrivate: Boolean,
    ) {
        state = SearchCommitTransitionState.Committing(
            targetTabId = if (isNewTabCommit) null else currentSelectedTabId,
            previousSelectedTabId = currentSelectedTabId,
            isNewTabCommit = isNewTabCommit,
            paintSeqBaseline = if (isNewTabCommit || currentSelectedTabId == null) 0 else currentPaintSequence,
            isPrivate = isPrivate,
            sheetExitCompleted = false,
            pageReady = false,
        )
    }

    fun markSheetExitCompleted() {
        val current = state as? SearchCommitTransitionState.Committing ?: return
        state = if (current.pageReady) {
            SearchCommitTransitionState.Revealing(isPrivate = current.isPrivate)
        } else {
            current.copy(sheetExitCompleted = true)
        }
    }

    fun onSessionUpdated(
        selectedTabId: String?,
        session: ActiveTabNavigationState,
        progressState: ActiveTabProgressState,
    ) {
        val current = state as? SearchCommitTransitionState.Committing ?: return
        val effectivePrivate = session.isPrivate
        val updated = if (current.isPrivate != effectivePrivate) {
            current.copy(isPrivate = effectivePrivate)
        } else {
            current
        }
        if (updated !== current) {
            state = updated
        }

        val ready = if (updated.isNewTabCommit) {
            val switchedToCreatedTab = selectedTabId != null && selectedTabId != updated.previousSelectedTabId
            switchedToCreatedTab && (progressState.pagePaintSequence > 0 || session.error != null)
        } else {
            val sameOrCreated = updated.targetTabId == null || selectedTabId == updated.targetTabId
            sameOrCreated && (progressState.pagePaintSequence > updated.paintSeqBaseline || session.error != null)
        }
        if (ready) {
            markPageReady()
        }
    }

    fun markPageReady() {
        val current = state as? SearchCommitTransitionState.Committing ?: return
        state = if (current.sheetExitCompleted) {
            SearchCommitTransitionState.Revealing(isPrivate = current.isPrivate)
        } else {
            current.copy(pageReady = true)
        }
    }

    fun markRevealFinished() {
        if (state is SearchCommitTransitionState.Revealing) {
            state = SearchCommitTransitionState.Idle
        }
    }

    fun reset() {
        state = SearchCommitTransitionState.Idle
    }
}

internal val LocalSearchCommitTransitionCoordinator =
    compositionLocalOf<SearchCommitTransitionCoordinator?> { null }

@Composable
internal fun rememberSearchCommitTransitionCoordinator(): SearchCommitTransitionCoordinator = remember { SearchCommitTransitionCoordinator() }

/**
 * Retains a closing sheet's latest snapshot long enough for [SheetExitMode.COMMIT] to collapse
 * downward into the active browsing search pill after the ViewModel clears the active sheet state
 * on commit.
 */
@Stable
internal class CommittedSheetExitState<T> {
    var retainedValue by mutableStateOf<T?>(null)
        private set

    var exitMode by mutableStateOf<SheetExitMode?>(null)
        private set

    private var internallyDismissed by mutableStateOf(false)

    fun resolveDisplayed(currentValue: T?): T? {
        if (exitMode == SheetExitMode.COMMIT) {
            return retainedValue
        }
        if (currentValue != null) {
            internallyDismissed = false
            retainedValue = currentValue
            if (exitMode != null) {
                exitMode = null
            }
            return currentValue
        }
        if (exitMode != null) {
            return retainedValue
        }
        if (!internallyDismissed && retainedValue != null) {
            exitMode = SheetExitMode.CANCEL
            return retainedValue
        }
        internallyDismissed = false
        return null
    }

    fun markInternalDismiss() {
        internallyDismissed = true
        exitMode = null
        retainedValue = null
    }

    fun triggerCommitExit(snapshot: T) {
        internallyDismissed = false
        retainedValue = snapshot
        exitMode = SheetExitMode.COMMIT
    }

    fun finishCommitExit() {
        exitMode = null
        retainedValue = null
        internallyDismissed = false
    }
}

@Composable
internal fun <T> rememberCommittedSheetExitState(): CommittedSheetExitState<T> = remember { CommittedSheetExitState() }

/**
 * Observes [session] paint readiness and safety fallback timeouts while [coordinator] is in
 * [SearchCommitTransitionState.Committing].
 */
@Composable
internal fun SearchCommitTransitionEffect(
    coordinator: SearchCommitTransitionCoordinator,
    selectedTabId: String?,
    session: ActiveTabNavigationState,
    progressStateFlow: StateFlow<ActiveTabProgressState>,
) {
    val state = coordinator.state
    val isCommitting = state is SearchCommitTransitionState.Committing

    LaunchedEffect(isCommitting, selectedTabId, session.error, session.isPrivate, progressStateFlow) {
        if (!isCommitting) return@LaunchedEffect
        progressStateFlow.collect { progressState ->
            coordinator.onSessionUpdated(
                selectedTabId = selectedTabId,
                session = session,
                progressState = progressState,
            )
        }
    }

    LaunchedEffect(isCommitting) {
        if (isCommitting) {
            delay(COMMIT_PAGE_READY_FALLBACK_TIMEOUT_MS)
            coordinator.markPageReady()
            delay(COMMIT_SHEET_EXIT_SAFETY_MARGIN_MS)
            coordinator.markSheetExitCompleted()
        }
    }
}

/**
 * Clean theme-matched webpage transition surface displayed beneath [PersistentBrowserBottomChrome]
 * and the collapsing floating sheet, smoothly faded out once both the sheet exit and page paint
 * (or fallback timeout) settle.
 */
@Composable
internal fun SearchCommitTransitionVeil(
    coordinator: SearchCommitTransitionCoordinator,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val state = coordinator.state
    if (state is SearchCommitTransitionState.Idle) return

    val isPrivate = when (state) {
        is SearchCommitTransitionState.Committing -> state.isPrivate
        is SearchCommitTransitionState.Revealing -> state.isPrivate
        SearchCommitTransitionState.Idle -> false
    }

    val veilAlpha = remember { Animatable(1f) }
    LaunchedEffect(state, animationsEnabled) {
        when (state) {
            is SearchCommitTransitionState.Committing -> {
                veilAlpha.snapTo(1f)
            }

            is SearchCommitTransitionState.Revealing -> {
                if (!animationsEnabled) {
                    veilAlpha.snapTo(0f)
                } else {
                    veilAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = REVEAL_FADE_DURATION_MS,
                            easing = BrowserStandardEasing,
                        ),
                    )
                }
                coordinator.markRevealFinished()
            }

            SearchCommitTransitionState.Idle -> Unit
        }
    }

    SearchCommitTransitionVeilContent(
        isPrivate = isPrivate,
        alpha = veilAlpha.value,
        blockTouch = state is SearchCommitTransitionState.Committing,
        modifier = modifier,
    )
}

@Composable
internal fun SearchCommitTransitionVeilContent(
    isPrivate: Boolean,
    alpha: Float,
    blockTouch: Boolean,
    modifier: Modifier = Modifier,
) {
    val veilColor = if (isPrivate) {
        MaterialTheme.colorScheme.surfaceDim
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
            .background(veilColor)
            .then(
                if (blockTouch) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    )
}

internal const val COMMIT_SHEET_EXIT_DURATION_MS = 175
internal const val REVEAL_FADE_DURATION_MS = 160
internal const val COMMIT_PAGE_READY_FALLBACK_TIMEOUT_MS = 420L
private const val COMMIT_SHEET_EXIT_SAFETY_MARGIN_MS = 220L

@ThemePreviews
@Composable
private fun SearchCommitTransitionVeilStandardPreview() {
    LoreTheme {
        SearchCommitTransitionVeilContent(
            isPrivate = false,
            alpha = 1f,
            blockTouch = false,
        )
    }
}

@ThemePreviews
@Composable
private fun SearchCommitTransitionVeilPrivatePreview() {
    LoreTheme {
        SearchCommitTransitionVeilContent(
            isPrivate = true,
            alpha = 1f,
            blockTouch = false,
        )
    }
}
