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

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.BottomSheet
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch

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

    LaunchedEffect(exitMode) {
        if (exitMode != null) {
            keyboardController?.hide()
            sheetState.hide()
            onExitAnimationFinished()
        }
    }

    val isScrimVisible by remember {
        derivedStateOf { sheetState.targetValue != SheetValue.Hidden }
    }
    val scrimAlpha by animateFloatAsState(
        targetValue = if (isScrimVisible) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "DockedSheetScrimAlpha",
    )
    val scrimInteractionSource = remember { MutableInteractionSource() }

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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fillMaxHeightFraction)
                        .windowInsetsPadding(
                            WindowInsets.navigationBars
                                .union(WindowInsets.ime)
                                .only(WindowInsetsSides.Bottom),
                        ),
                    content = content,
                )
            } else {
                content()
            }
        }
    }
}
