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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Reusable in-window IME-aware modal bottom sheet supporting both downward cancellation
 * ([SheetExitMode.CANCEL_DOWN] via scrim tap, vertical drag, or Back) and upward commit exit
 * ([SheetExitMode.COMMIT_UP] sliding upward while fading out concurrently with IME retraction).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LoreBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    startExpanded: Boolean = false,
    handleBackPress: Boolean = true,
    fillMaxHeightFraction: Float? = 0.7f,
    exitMode: SheetExitMode? = null,
    onExitAnimationFinished: () -> Unit = {},
    shape: Shape = MaterialTheme.shapes.extraLargeIncreased.copy(
        bottomStart = CornerSize(0.dp),
        bottomEnd = CornerSize(0.dp),
    ),
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetColumnModifier = Modifier
        .fillMaxWidth()
        .animateContentSize(
            animationSpec = tween(durationMillis = 220, easing = BrowserStandardEasing),
        )
        .then(
            if (fillMaxHeightFraction != null) {
                Modifier.fillMaxHeight(fillMaxHeightFraction)
            } else {
                Modifier
            },
        )
        .padding(top = 16.dp)

    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(scrimColor),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                color = containerColor,
                contentColor = contentColor,
                tonalElevation = 2.dp,
            ) {
                Column(
                    modifier = sheetColumnModifier,
                    content = content,
                )
            }
        }
        return
    }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val animationsEnabled = rememberAreAnimationsEnabled()

    var internalExitMode by remember { mutableStateOf<SheetExitMode?>(null) }
    val activeExitMode = exitMode ?: internalExitMode
    val isExiting = activeExitMode != null

    val enterFraction = remember {
        Animatable(if (startExpanded || !animationsEnabled) 0f else 1f)
    }
    val scrimAlpha = remember {
        Animatable(if (startExpanded || !animationsEnabled) 1f else 0f)
    }
    val dragOffsetY = remember { Animatable(0f) }
    var rawDragOffsetY by remember { mutableFloatStateOf(0f) }
    var isActivelyDragging by remember { mutableStateOf(false) }
    val cancelDownFraction = remember { Animatable(0f) }
    val commitExitProgress = remember { Animatable(0f) }
    var measuredSheetHeightPx by remember { mutableFloatStateOf(with(density) { 420.dp.toPx() }) }

    val defaultSheetHeightPx = with(density) { 420.dp.toPx() }
    val upwardSlidePx = with(density) { 88.dp.toPx() }
    val dismissThresholdPx = with(density) { 112.dp.toPx() }

    val requestCancelDown = {
        if (!isExiting) {
            keyboardController?.hide()
            focusManager.clearFocus()
            internalExitMode = SheetExitMode.CANCEL_DOWN
        }
    }

    val settleVerticalDrag: (velocityY: Float) -> Unit = { velocityY ->
        if (!isExiting) {
            val currentOffset = if (isActivelyDragging) rawDragOffsetY else dragOffsetY.value
            val shouldDismiss = currentOffset > dismissThresholdPx ||
                (velocityY > 850f && currentOffset > 24f)
            if (shouldDismiss) {
                scope.launch {
                    dragOffsetY.snapTo(currentOffset)
                    isActivelyDragging = false
                    requestCancelDown()
                }
            } else if (currentOffset > 0f) {
                scope.launch {
                    dragOffsetY.snapTo(currentOffset)
                    isActivelyDragging = false
                    dragOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            } else {
                isActivelyDragging = false
                rawDragOffsetY = 0f
            }
        }
    }

    BackHandler(enabled = handleBackPress && !isExiting) {
        requestCancelDown()
    }

    LaunchedEffect(startExpanded, animationsEnabled) {
        if (!startExpanded && animationsEnabled && activeExitMode == null) {
            coroutineScope {
                launch {
                    enterFraction.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 220,
                            easing = BrowserStandardEasing,
                        ),
                    )
                }
                launch {
                    scrimAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 180,
                            easing = BrowserStandardEasing,
                        ),
                    )
                }
            }
        } else if (activeExitMode == null) {
            enterFraction.snapTo(0f)
            scrimAlpha.snapTo(1f)
        }
    }

    LaunchedEffect(activeExitMode, animationsEnabled) {
        when (activeExitMode) {
            SheetExitMode.COMMIT_UP -> {
                keyboardController?.hide()
                focusManager.clearFocus()
                if (!animationsEnabled) {
                    commitExitProgress.snapTo(1f)
                    scrimAlpha.snapTo(0f)
                } else {
                    coroutineScope {
                        launch {
                            commitExitProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = COMMIT_SHEET_EXIT_DURATION_MS,
                                    easing = BrowserExitEasing,
                                ),
                            )
                        }
                        launch {
                            scrimAlpha.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = 120,
                                    easing = BrowserExitEasing,
                                ),
                            )
                        }
                    }
                }
                onExitAnimationFinished()
            }

            SheetExitMode.CANCEL_DOWN -> {
                keyboardController?.hide()
                focusManager.clearFocus()
                if (!animationsEnabled) {
                    cancelDownFraction.snapTo(1f)
                    scrimAlpha.snapTo(0f)
                } else {
                    val remainingFraction =
                        (1f - (dragOffsetY.value / measuredSheetHeightPx.coerceAtLeast(1f)))
                            .coerceIn(0.15f, 1f)
                    val durationMs = (CANCEL_SHEET_EXIT_DURATION_MS * remainingFraction)
                        .toInt()
                        .coerceAtLeast(90)
                    coroutineScope {
                        launch {
                            val startOffset = dragOffsetY.value
                            val targetOffset = measuredSheetHeightPx
                            dragOffsetY.animateTo(
                                targetValue = targetOffset.coerceAtLeast(startOffset + 1f),
                                animationSpec = tween(
                                    durationMillis = durationMs,
                                    easing = BrowserExitEasing,
                                ),
                            )
                        }
                        launch {
                            scrimAlpha.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = durationMs,
                                    easing = BrowserExitEasing,
                                ),
                            )
                        }
                    }
                }
                if (exitMode != null) {
                    onExitAnimationFinished()
                } else {
                    onDismiss()
                }
            }

            null -> Unit
        }
    }

    val nestedScrollConnection = remember(isExiting) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isExiting || source != NestedScrollSource.UserInput) return Offset.Zero
                val current = if (isActivelyDragging) rawDragOffsetY else dragOffsetY.value
                if (current > 0f && available.y < 0f) {
                    val newOffset = (current + available.y).coerceAtLeast(0f)
                    val consumed = newOffset - current
                    isActivelyDragging = newOffset > 0f
                    rawDragOffsetY = newOffset
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (isExiting || source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f) {
                    val current = if (isActivelyDragging) rawDragOffsetY else dragOffsetY.value
                    isActivelyDragging = true
                    rawDragOffsetY = (current + available.y).coerceAtLeast(0f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val current = if (isActivelyDragging) rawDragOffsetY else dragOffsetY.value
                if (current > 0f && !isExiting) {
                    settleVerticalDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val draggableState = rememberDraggableState { delta ->
        if (!isExiting) {
            val current = if (isActivelyDragging) rawDragOffsetY else dragOffsetY.value
            isActivelyDragging = true
            rawDragOffsetY = (current + delta).coerceAtLeast(0f)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimAlpha.value }
                .background(scrimColor)
                .pointerInput(isExiting) {
                    detectTapGestures(
                        onTap = { requestCancelDown() },
                    )
                },
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { size ->
                    if (size.height > 0) {
                        measuredSheetHeightPx = size.height.toFloat()
                    }
                }
                .graphicsLayer {
                    val sheetHeight = if (size.height > 0f) size.height else defaultSheetHeightPx
                    val enterTranslation = enterFraction.value * sheetHeight
                    val commitSlide = upwardSlidePx.coerceAtMost(sheetHeight * 0.25f)
                        .coerceAtLeast(upwardSlidePx * 0.65f)
                    val commitUpTranslation = -commitExitProgress.value * commitSlide
                    val cancelDownTranslation = cancelDownFraction.value * sheetHeight
                    val activeDragTranslation = if (isActivelyDragging) rawDragOffsetY else dragOffsetY.value
                    translationY = enterTranslation +
                        activeDragTranslation +
                        commitUpTranslation +
                        cancelDownTranslation
                    alpha = (1f - commitExitProgress.value).coerceIn(0f, 1f)
                }
                .nestedScroll(nestedScrollConnection)
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Vertical,
                    enabled = !isExiting,
                    onDragStopped = { velocity -> settleVerticalDrag(velocity) },
                )
                .pointerInput(Unit) {
                    detectTapGestures(onTap = {})
                },
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = sheetColumnModifier,
                content = content,
            )
        }
    }
}

private const val CANCEL_SHEET_EXIT_DURATION_MS = 190

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun LoreBottomSheetPreview() {
    LoreTheme {
        LoreBottomSheet(
            onDismiss = {},
            fillMaxHeightFraction = null,
        ) {
            Text(
                text = "Search or enter address",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
