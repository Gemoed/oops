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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.common.lore.core.ui.LocalTranslucentBackdrop
import com.common.lore.core.ui.TranslucentBackdropBlur
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.feature.browser.impl.components.chrome.FloatingBarBottomMargin
import com.common.lore.feature.browser.impl.components.chrome.FloatingBarHorizontalPadding
import com.common.lore.feature.browser.impl.components.chrome.FloatingBarInterControlGap
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetMorphConstraints
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetMorphMetrics
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetMorphMode
import com.common.lore.feature.browser.impl.components.chrome.TranslucentSurfaceTokens
import com.common.lore.feature.browser.impl.components.chrome.computeFloatingSheetMorphMetrics
import com.common.lore.feature.browser.impl.components.chrome.rememberLucentFrostGrainBrush
import com.common.lore.feature.browser.impl.components.chrome.translucentDynamicRoundedOverlay
import kotlin.math.roundToInt

private val BottomSheetMorphSpring = spring<Float>(
    dampingRatio = 0.94f,
    stiffness = 620f,
)

internal val LoreFloatingSheetCornerRadius = 36.dp
internal val LoreFloatingSheetInnerPadding = 12.dp
internal val LoreFloatingSheetRestingBottomMargin = 12.dp
internal val LoreFloatingSheetScrimColor = Color.Black.copy(
    alpha = TranslucentSurfaceTokens.FLOATING_SHEET_SCRIM_ALPHA,
)
private val SheetHeaderBodyGap = 10.dp
private val SheetDragDismissThreshold = 112.dp
private val MinSearchSheetHeightWithIme = 220.dp

private class MorphConstraintsHolder {
    var current: FloatingSheetMorphConstraints? = null
}

/**
 * Floating four-corner rounded modal sheet container supporting origin-anchored morphing from
 * either [FloatingSheetAnchorOrigin.CenterWidePlusButton] or [FloatingSheetAnchorOrigin.SearchPill],
 * symmetric cancel collapse ([SheetExitMode.CANCEL]), and downward commit collapse into the
 * active browsing search pill ([SheetExitMode.COMMIT]).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LoreBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = contentColorFor(containerColor),
    borderColor: Color? = TranslucentSurfaceTokens.hairlineBorderColor(
        isDarkSurface = containerColor.luminance() < 0.5f,
    ),
    scrimColor: Color = LoreFloatingSheetScrimColor,
    startExpanded: Boolean = false,
    handleBackPress: Boolean = true,
    fillMaxHeightFraction: Float? = 0.7f,
    anchorOrigin: FloatingSheetAnchorOrigin = FloatingSheetAnchorOrigin.SearchPill,
    commitTargetOrigin: FloatingSheetAnchorOrigin = FloatingSheetAnchorOrigin.SearchPill,
    morphMode: FloatingSheetMorphMode = FloatingSheetMorphMode.NewSearch,
    exitMode: SheetExitMode? = null,
    onExitAnimationFinished: () -> Unit = {},
    onMorphStateChanged: ((FloatingSheetAnchorOrigin, Float) -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    headerContent: (@Composable (metricsProvider: () -> FloatingSheetMorphMetrics) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val mediumSize = IconButtonDefaults.mediumContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
    )
    val mediumWideSize = IconButtonDefaults.mediumContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Wide,
    )
    val smallSize = IconButtonDefaults.smallContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
    )
    val mediumButtonPx = with(density) { mediumSize.width.roundToPx() }
    val wideButtonPx = with(density) { mediumWideSize.width.roundToPx() }
    val innerButtonPx = with(density) { smallSize.width.roundToPx() }
    val innerInsetPx = ((mediumButtonPx - innerButtonPx) / 2).coerceAtLeast(0)
    val horizontalPaddingPx = with(density) { FloatingBarHorizontalPadding.roundToPx() }
    val bottomMarginPx = with(density) { FloatingBarBottomMargin.roundToPx() }
    val targetBottomMarginPx = with(density) { LoreFloatingSheetRestingBottomMargin.roundToPx() }
    val gapPx = with(density) { FloatingBarInterControlGap.roundToPx() }
    val sheetInnerPaddingPx = with(density) { LoreFloatingSheetInnerPadding.roundToPx() }
    val headerBodyGapPx = with(density) { SheetHeaderBodyGap.roundToPx() }
    val sheetCornerPx = with(density) { LoreFloatingSheetCornerRadius.toPx() }
    val dismissThresholdPx = with(density) { SheetDragDismissThreshold.toPx() }
    val minSearchImeHeightPx = with(density) { MinSearchSheetHeightWithIme.roundToPx() }

    if (LocalInspectionMode.current) {
        FloatingBottomSheetPreviewShell(
            modifier = modifier,
            containerColor = containerColor,
            contentColor = contentColor,
            borderColor = borderColor,
            scrimColor = scrimColor,
            fillMaxHeightFraction = fillMaxHeightFraction,
            anchorOrigin = anchorOrigin,
            morphMode = morphMode,
            shape = shape,
            sheetInnerPadding = LoreFloatingSheetInnerPadding,
            sheetHeaderBodyGap = SheetHeaderBodyGap,
            mediumButtonPx = mediumButtonPx,
            wideButtonPx = wideButtonPx,
            innerButtonPx = innerButtonPx,
            innerInsetPx = innerInsetPx,
            horizontalPaddingPx = horizontalPaddingPx,
            bottomMarginPx = targetBottomMarginPx,
            gapPx = gapPx,
            sheetInnerPaddingPx = sheetInnerPaddingPx,
            sheetCornerPx = sheetCornerPx,
            headerContent = headerContent,
            content = content,
        )
        return
    }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val animationsEnabled = rememberAreAnimationsEnabled()

    var internalExitMode by remember { mutableStateOf<SheetExitMode?>(null) }
    val activeExitMode = exitMode ?: internalExitMode
    val isExiting = activeExitMode != null
    val effectiveOrigin = if (activeExitMode == SheetExitMode.COMMIT) {
        commitTargetOrigin
    } else {
        anchorOrigin
    }

    val morphProgress = remember {
        Animatable(if (startExpanded || !animationsEnabled) 1f else 0f)
    }
    val editResizeProgress = remember {
        Animatable(if (fillMaxHeightFraction != null) 1f else 0f)
    }
    var lastWrapHeightPx by remember { mutableIntStateOf(mediumButtonPx) }
    val constraintsHolder = remember { MorphConstraintsHolder() }

    val requestCancel = {
        if (!isExiting) {
            keyboardController?.hide()
            focusManager.clearFocus()
            internalExitMode = SheetExitMode.CANCEL
        }
    }

    val (dragState, draggableState) = rememberLoreBottomSheetDragState(
        morphProgress = morphProgress,
        dismissThresholdPx = dismissThresholdPx,
        scope = scope,
        onRequestCancel = requestCancel,
    )
    val nestedScrollConnection = remember(dragState, isExiting) {
        dragState.createNestedScrollConnection(isExiting)
    }

    val latestMorphStateCallback by rememberUpdatedState(onMorphStateChanged)
    LaunchedEffect(effectiveOrigin, dragState) {
        snapshotFlow { effectiveOrigin to dragState.effectiveProgress() }
            .collect { (origin, progress) ->
                latestMorphStateCallback?.invoke(origin, progress)
            }
    }
    DisposableEffect(Unit) {
        onDispose {
            latestMorphStateCallback?.invoke(effectiveOrigin, 0f)
        }
    }

    BackHandler(enabled = handleBackPress && !isExiting) {
        requestCancel()
    }

    LaunchedEffect(startExpanded, animationsEnabled) {
        if (!startExpanded && animationsEnabled && activeExitMode == null) {
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = BottomSheetMorphSpring,
            )
        } else if (activeExitMode == null) {
            morphProgress.snapTo(1f)
        }
    }

    LaunchedEffect(fillMaxHeightFraction, animationsEnabled) {
        val target = if (fillMaxHeightFraction != null) 1f else 0f
        if (!animationsEnabled) {
            editResizeProgress.snapTo(target)
        } else if (editResizeProgress.value != target || editResizeProgress.isRunning) {
            editResizeProgress.animateTo(
                targetValue = target,
                animationSpec = BottomSheetMorphSpring,
            )
        }
    }

    LaunchedEffect(activeExitMode, animationsEnabled) {
        when (activeExitMode) {
            SheetExitMode.COMMIT,
            SheetExitMode.CANCEL,
            -> {
                keyboardController?.hide()
                focusManager.clearFocus()
                if (!animationsEnabled) {
                    morphProgress.snapTo(0f)
                } else {
                    morphProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = BottomSheetMorphSpring,
                    )
                }
                if (activeExitMode == SheetExitMode.COMMIT || exitMode != null) {
                    onExitAnimationFinished()
                } else {
                    onDismiss()
                }
            }

            null -> Unit
        }
    }

    val readMetrics: () -> FloatingSheetMorphMetrics = {
        val progress = dragState.effectiveProgress()
        val constraints = constraintsHolder.current
        if (constraints != null) {
            computeFloatingSheetMorphMetrics(
                constraints = constraints,
                morphProgress = progress,
                mode = morphMode,
                sheetCornerPx = sheetCornerPx,
            )
        } else {
            fallbackMetrics(
                mediumButtonPx = mediumButtonPx,
                horizontalPaddingPx = horizontalPaddingPx,
                sheetCornerPx = sheetCornerPx,
            )
        }
    }

    val navInsets = WindowInsets.navigationBars
    val safeInsets = navInsets.union(WindowInsets.ime)
    val defaultExtraLargeShape = MaterialTheme.shapes.extraLarge
    val animatedSurfaceShape = remember(shape, defaultExtraLargeShape, sheetCornerPx, morphMode) {
        if (shape == defaultExtraLargeShape) {
            object : Shape {
                override fun createOutline(
                    size: Size,
                    layoutDirection: LayoutDirection,
                    density: Density,
                ): Outline {
                    val radiusPx = readMetrics().sheetCornerRadiusPx
                        .coerceIn(0f, minOf(size.width, size.height) / 2f)
                    return Outline.Rounded(
                        RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                        ),
                    )
                }
            }
        } else {
            shape
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = dragState.effectiveProgress() }
                .background(scrimColor)
                .pointerInput(isExiting) {
                    detectTapGestures(onTap = { requestCancel() })
                },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                .windowInsetsPadding(safeInsets.only(WindowInsetsSides.Bottom)),
            contentAlignment = Alignment.TopStart,
        ) {
            val isDarkSheet = containerColor.luminance() < 0.5f
            val backdropState = LocalTranslucentBackdrop.current
            val translucentContainerColor = containerColor.copy(
                alpha = containerColor.alpha * TranslucentSurfaceTokens.floatingSheetAlpha(
                    isDarkSurface = isDarkSheet,
                    hasLiveBlur = backdropState != null,
                ),
            )
            val frostGrainBrush = rememberLucentFrostGrainBrush()
            Surface(
                modifier = Modifier
                    .offset {
                        if (constraintsHolder.current != null) {
                            val metrics = readMetrics()
                            IntOffset(metrics.sheetLeftPx, metrics.sheetTopPx)
                        } else {
                            IntOffset.Zero
                        }
                    }
                    .graphicsLayer {
                        if (constraintsHolder.current != null) {
                            this.shape = animatedSurfaceShape
                            clip = true
                        }
                    }
                    .translucentDynamicRoundedOverlay(
                        cornerRadiusProvider = {
                            if (constraintsHolder.current != null) {
                                readMetrics().sheetCornerRadiusPx
                            } else {
                                sheetCornerPx
                            }
                        },
                        isDarkSurface = isDarkSheet,
                        borderColor = borderColor ?: Color.Transparent,
                        frostVeilScale = 0.85f,
                        frostGrainBrush = frostGrainBrush,
                        overlayAlphaProvider = {
                            if (constraintsHolder.current != null) {
                                readMetrics().progress
                            } else {
                                0f
                            }
                        },
                    )
                    .nestedScroll(nestedScrollConnection)
                    .draggable(
                        state = draggableState,
                        orientation = Orientation.Vertical,
                        enabled = !isExiting,
                        onDragStopped = { velocity -> dragState.settle(velocity, isExiting) },
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {})
                    },
                shape = animatedSurfaceShape,
                color = Color.Transparent,
                contentColor = contentColor,
            ) {
                Layout(
                    content = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            TranslucentBackdropBlur(
                                state = backdropState,
                                blurRadius = TranslucentSurfaceTokens.BackdropBlurRadius,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val progress = if (constraintsHolder.current != null) {
                                            readMetrics().progress
                                        } else {
                                            0f
                                        }
                                        alpha = if (headerContent != null) {
                                            sheetTintSmoothStep(progress)
                                        } else {
                                            1f
                                        }
                                    }
                                    .background(translucentContainerColor),
                            )
                        }
                        if (headerContent != null) {
                            Box {
                                headerContent(readMetrics)
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (fillMaxHeightFraction == null) {
                                        Modifier.verticalScroll(rememberScrollState())
                                    } else {
                                        Modifier
                                    },
                                )
                                .graphicsLayer {
                                    if (constraintsHolder.current == null) return@graphicsLayer
                                    val metrics = readMetrics()
                                    alpha = metrics.bodyContentAlpha
                                    val bodyScale = 0.94f + 0.06f * metrics.progress
                                    scaleX = bodyScale
                                    scaleY = bodyScale
                                    transformOrigin = TransformOrigin(0.5f, 0f)
                                },
                            content = content,
                        )
                    },
                ) { measurables, constraints ->
                    val hasHeader = headerContent != null
                    val backdropMeasurable = measurables[0]
                    val bodyMeasurable = if (hasHeader) measurables[2] else measurables[1]
                    val headerReservePx = if (hasHeader) mediumButtonPx + headerBodyGapPx else sheetInnerPaddingPx
                    val containerWidthPx = constraints.maxWidth
                    val containerHeightPx = constraints.maxHeight
                    val maxBarWidth = (containerWidthPx - 2 * horizontalPaddingPx)
                        .coerceAtLeast(mediumButtonPx.coerceAtMost(containerWidthPx))
                    val availableSheetHeightPx = (containerHeightPx - targetBottomMarginPx)
                        .coerceAtLeast(mediumButtonPx.coerceAtMost(containerHeightPx))
                    val maxBodyHeightPx = (
                        availableSheetHeightPx - sheetInnerPaddingPx - headerReservePx
                        ).coerceAtLeast(0)

                    val partialFraction = fillMaxHeightFraction ?: 0.7f
                    val minUsableHeightPx = minOf(availableSheetHeightPx, minSearchImeHeightPx)
                        .coerceAtLeast(mediumButtonPx.coerceAtMost(availableSheetHeightPx))
                    val partialHeightPx = (availableSheetHeightPx * partialFraction)
                        .roundToInt()
                        .coerceIn(minUsableHeightPx, availableSheetHeightPx)

                    val bodyPlaceable = if (fillMaxHeightFraction != null) {
                        val targetBodyHeightPx = (
                            partialHeightPx - sheetInnerPaddingPx - headerReservePx
                            ).coerceAtLeast(0)
                        bodyMeasurable.measure(Constraints.fixed(maxBarWidth, targetBodyHeightPx))
                    } else {
                        val measured = bodyMeasurable.measure(
                            Constraints(
                                minWidth = maxBarWidth,
                                maxWidth = maxBarWidth,
                                minHeight = 0,
                                maxHeight = maxBodyHeightPx,
                            ),
                        )
                        lastWrapHeightPx = (
                            sheetInnerPaddingPx + headerReservePx + measured.height
                            ).coerceIn(mediumButtonPx.coerceAtMost(availableSheetHeightPx), availableSheetHeightPx)
                        measured
                    }

                    val targetSheetHeightPx = lerpInt(
                        lastWrapHeightPx.coerceIn(mediumButtonPx.coerceAtMost(availableSheetHeightPx), availableSheetHeightPx),
                        partialHeightPx,
                        editResizeProgress.value,
                    )

                    dragState.dragRangePx = (targetSheetHeightPx - mediumButtonPx)
                        .toFloat()
                        .coerceAtLeast(dismissThresholdPx)

                    val morphConstraints = FloatingSheetMorphConstraints(
                        containerWidthPx = containerWidthPx,
                        containerHeightPx = containerHeightPx,
                        horizontalPaddingPx = horizontalPaddingPx,
                        bottomMarginPx = bottomMarginPx,
                        targetBottomMarginPx = targetBottomMarginPx,
                        mediumButtonPx = mediumButtonPx,
                        wideButtonPx = wideButtonPx,
                        innerButtonPx = innerButtonPx,
                        innerInsetPx = innerInsetPx,
                        gapPx = gapPx,
                        sheetInnerPaddingPx = sheetInnerPaddingPx,
                        targetSheetHeightPx = targetSheetHeightPx,
                        origin = effectiveOrigin,
                    )
                    constraintsHolder.current = morphConstraints
                    val metrics = computeFloatingSheetMorphMetrics(
                        constraints = morphConstraints,
                        morphProgress = dragState.effectiveProgress(),
                        mode = morphMode,
                        sheetCornerPx = sheetCornerPx,
                    )

                    val backdropPlaceable = backdropMeasurable.measure(
                        Constraints.fixed(metrics.sheetWidthPx, metrics.sheetHeightPx),
                    )
                    val headerPlaceable = if (hasHeader) {
                        measurables[1].measure(
                            Constraints.fixed(metrics.headerPillWidthPx, mediumButtonPx),
                        )
                    } else {
                        null
                    }

                    layout(metrics.sheetWidthPx, metrics.sheetHeightPx) {
                        val localHeaderX = metrics.headerPillLeftPx - metrics.sheetLeftPx
                        val localHeaderY = metrics.headerPillTopPx - metrics.sheetTopPx
                        val bodyY = if (hasHeader) localHeaderY + mediumButtonPx + headerBodyGapPx else sheetInnerPaddingPx
                        backdropPlaceable.placeRelative(0, 0)
                        bodyPlaceable.placeRelative(
                            x = 0,
                            y = bodyY,
                        )
                        headerPlaceable?.placeRelative(
                            x = localHeaderX,
                            y = localHeaderY,
                        )
                    }
                }
            }
        }
    }
}

private fun fallbackMetrics(
    mediumButtonPx: Int,
    horizontalPaddingPx: Int,
    sheetCornerPx: Float,
): FloatingSheetMorphMetrics = FloatingSheetMorphMetrics(
    progress = 0f,
    sheetLeftPx = horizontalPaddingPx,
    sheetWidthPx = mediumButtonPx,
    sheetHeightPx = mediumButtonPx,
    sheetTopPx = 0,
    sheetCornerRadiusPx = sheetCornerPx,
    headerPillLeftPx = horizontalPaddingPx,
    headerPillTopPx = 0,
    headerPillWidthPx = mediumButtonPx,
    bodyContentAlpha = 0f,
    trailingControlAlpha = 0f,
    pageActionsRevealAlpha = 0f,
    originChevronAlpha = 1f,
    originPlusAlpha = 1f,
    originUrlCrossfadeOutAlpha = 1f,
)

private fun lerpInt(start: Int, stop: Int, fraction: Float): Int = (start + (stop - start) * fraction).roundToInt()

private fun sheetTintSmoothStep(progress: Float): Float {
    val t = (progress / 0.25f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
