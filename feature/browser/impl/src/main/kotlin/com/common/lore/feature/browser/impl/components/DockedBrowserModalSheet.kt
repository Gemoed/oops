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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheet
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Docked Material 3 [BottomSheet] host shared by [NewTabSearchBottomSheet] and
 * [PageOptionsBottomSheet], using `surfaceContainerHigh` as the default sheet container color and
 * an `extraLarge` top-rounded docked shape.
 *
 * Uses Material 3's in-tree [BottomSheet] inside the edge-to-edge root overlay so
 * `fillMaxHeightFraction` remains fixed relative to the full screen regardless of IME state,
 * while inheriting Material 3's predictive back, nested scroll handoff, and spatial motion specs.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DockedBrowserModalSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = contentColorFor(containerColor),
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    fillMaxHeightFraction: Float? = null,
    exitMode: SheetExitMode? = null,
    onExitAnimationFinished: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalInspectionMode.current) {
        val previewModifier = if (fillMaxHeightFraction != null) {
            modifier.fillMaxHeight(fillMaxHeightFraction)
        } else {
            modifier
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = previewModifier.fillMaxWidth(),
                shape = shape,
                color = containerColor,
                contentColor = contentColor,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
                        ),
                    content = content,
                )
            }
        }
        return
    }

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val animationsEnabled = rememberAreAnimationsEnabled()
    val density = LocalDensity.current

    val commitExpandProgress = remember { Animatable(0f) }
    val heightMorphProgress = remember { Animatable(1f) }
    var lastMeasuredSheetHeightPx by remember { mutableIntStateOf(0) }
    var lastMeasuredSheetWidthPx by remember { mutableIntStateOf(0) }
    var morphStartHeightPx by remember { mutableIntStateOf(0) }
    var previousFillMaxHeightFraction by remember { mutableStateOf(fillMaxHeightFraction) }
    val isStartingHeightMorph = previousFillMaxHeightFraction == null &&
        fillMaxHeightFraction != null &&
        lastMeasuredSheetHeightPx > 0 &&
        exitMode == null

    val currentContent by rememberUpdatedState(content)
    val sheetColumnContent = remember {
        movableContentOf<Modifier> { columnModifier ->
            Column(
                modifier = columnModifier,
                content = { currentContent() },
            )
        }
    }

    val animateToDismiss: () -> Unit = {
        if (exitMode == null) {
            keyboardController?.hide()
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                if (!sheetState.isVisible) {
                    onDismiss()
                }
            }
        }
    }

    LaunchedEffect(sheetState) {
        if (sheetState.targetValue == SheetValue.Hidden && exitMode == null) {
            sheetState.show()
        }
    }

    LaunchedEffect(fillMaxHeightFraction, animationsEnabled) {
        val wasNull = previousFillMaxHeightFraction == null
        previousFillMaxHeightFraction = fillMaxHeightFraction
        if (wasNull && fillMaxHeightFraction != null && lastMeasuredSheetHeightPx > 0 && exitMode == null) {
            morphStartHeightPx = lastMeasuredSheetHeightPx
            if (animationsEnabled) {
                heightMorphProgress.snapTo(0f)
                withFrameNanos { }
                heightMorphProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 200,
                        easing = BrowserStandardEasing,
                    ),
                )
            } else {
                heightMorphProgress.snapTo(1f)
            }
        } else if (fillMaxHeightFraction == null) {
            morphStartHeightPx = 0
            heightMorphProgress.snapTo(1f)
        }
    }

    LaunchedEffect(exitMode, animationsEnabled) {
        when (exitMode) {
            SheetExitMode.CANCEL -> {
                keyboardController?.hide()
                sheetState.hide()
                onExitAnimationFinished()
            }

            SheetExitMode.COMMIT -> {
                keyboardController?.hide()
                commitExpandProgress.snapTo(0f)
                if (animationsEnabled) {
                    commitExpandProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = COMMIT_SHEET_EXIT_DURATION_MS,
                            easing = BrowserStandardEasing,
                        ),
                    )
                } else {
                    commitExpandProgress.snapTo(1f)
                }
                onExitAnimationFinished()
            }

            null -> {
                if (commitExpandProgress.value != 0f) {
                    commitExpandProgress.snapTo(0f)
                }
            }
        }
    }

    val isScrimVisible by remember {
        derivedStateOf {
            exitMode == SheetExitMode.COMMIT || sheetState.targetValue != SheetValue.Hidden
        }
    }
    val scrimAlpha by animateFloatAsState(
        targetValue = if (isScrimVisible) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "DockedSheetScrimAlpha",
    )
    val scrimInteractionSource = remember { MutableInteractionSource() }

    val defaultTopCornerPx = with(density) { 28.dp.toPx() }
    val startTopCornerPx = remember(shape, density, lastMeasuredSheetWidthPx, lastMeasuredSheetHeightPx) {
        val cornerShape = shape as? CornerBasedShape
        if (cornerShape != null && lastMeasuredSheetWidthPx > 0 && lastMeasuredSheetHeightPx > 0) {
            cornerShape.topStart.toPx(
                Size(lastMeasuredSheetWidthPx.toFloat(), lastMeasuredSheetHeightPx.toFloat()),
                density,
            )
        } else {
            defaultTopCornerPx
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { isTraversalGroup = true },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimAlpha }
                .background(scrimColor)
                .clickable(
                    interactionSource = scrimInteractionSource,
                    indication = null,
                    onClick = animateToDismiss,
                ),
        )

        if (exitMode == SheetExitMode.COMMIT) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val progress = commitExpandProgress.value.coerceIn(0f, 1f)
                        val startH = if (lastMeasuredSheetHeightPx > 0) {
                            lastMeasuredSheetHeightPx
                        } else {
                            (constraints.maxHeight * (fillMaxHeightFraction ?: 0.7f)).roundToInt()
                        }
                        val targetH = lerp(startH, constraints.maxHeight, progress)
                            .coerceIn(0, constraints.maxHeight)
                        val placeable = measurable.measure(
                            constraints.copy(
                                minWidth = constraints.maxWidth,
                                maxWidth = constraints.maxWidth,
                                minHeight = targetH,
                                maxHeight = targetH,
                            ),
                        )
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.placeRelative(0, constraints.maxHeight - targetH)
                        }
                    }
                    .graphicsLayer {
                        val progress = commitExpandProgress.value.coerceIn(0f, 1f)
                        val cornerPx = startTopCornerPx * (1f - progress)
                        if (cornerPx > 0.5f) {
                            clip = true
                            this.shape = RoundedCornerShape(
                                topStart = cornerPx,
                                topEnd = cornerPx,
                                bottomStart = 0f,
                                bottomEnd = 0f,
                            )
                        } else {
                            clip = false
                        }
                    }
                    .background(containerColor),
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    sheetColumnContent(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = 1f - commitExpandProgress.value.coerceIn(0f, 1f)
                            }
                            .windowInsetsPadding(
                                WindowInsets.navigationBars
                                    .union(WindowInsets.ime)
                                    .only(WindowInsetsSides.Bottom),
                            ),
                    )
                }
            }
        } else {
            BottomSheet(
                modifier = modifier.align(Alignment.TopCenter),
                state = sheetState,
                onDismissRequest = onDismiss,
                dragHandle = null,
                contentWindowInsets = {
                    if (fillMaxHeightFraction != null) {
                        WindowInsets(0)
                    } else {
                        WindowInsets.navigationBars
                            .union(WindowInsets.ime)
                            .only(WindowInsetsSides.Bottom)
                    }
                },
                shape = shape,
                containerColor = containerColor,
                contentColor = contentColor,
            ) {
                if (fillMaxHeightFraction != null) {
                    sheetColumnContent(
                        Modifier
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                val progress = if (isStartingHeightMorph) {
                                    0f
                                } else {
                                    heightMorphProgress.value.coerceIn(0f, 1f)
                                }
                                val targetH = (constraints.maxHeight * fillMaxHeightFraction)
                                    .roundToInt()
                                    .coerceIn(0, constraints.maxHeight)
                                val startH = when {
                                    morphStartHeightPx > 0 -> morphStartHeightPx
                                    isStartingHeightMorph -> lastMeasuredSheetHeightPx
                                    else -> targetH
                                }
                                val currentH = lerp(startH, targetH, progress)
                                    .coerceIn(0, constraints.maxHeight)
                                val placeable = measurable.measure(
                                    constraints.copy(
                                        minHeight = currentH,
                                        maxHeight = currentH,
                                    ),
                                )
                                layout(placeable.width, currentH) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                            .onSizeChanged { size ->
                                lastMeasuredSheetWidthPx = size.width
                                lastMeasuredSheetHeightPx = size.height
                            }
                            .windowInsetsPadding(
                                WindowInsets.navigationBars
                                    .union(WindowInsets.ime)
                                    .only(WindowInsetsSides.Bottom),
                            ),
                    )
                } else {
                    sheetColumnContent(
                        Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                lastMeasuredSheetWidthPx = size.width
                                lastMeasuredSheetHeightPx = size.height
                            },
                    )
                }
            }
        }
    }
}
