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

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.FindInPageState
import com.common.lore.core.ui.LocalTranslucentBackdrop
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.chrome.TranslucentSurfaceTokens
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Floating expressive Find-in-Page bar with a frosted-glass pill search field, trailing match
 * navigation buttons, and a matching frosted circular dismiss button.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun FindInPageBar(
    state: FindInPageState,
    onQueryChanged: (String) -> Unit,
    onFindPrevious: () -> Unit,
    onFindNext: () -> Unit,
    onClose: () -> Unit,
    onCloseFromImeHide: () -> Unit = onClose,
    modifier: Modifier = Modifier,
    backdropLayer: GraphicsLayer? = null,
    backdropCoordinates: LayoutCoordinates? = null,
) {
    val textFieldState = rememberTextFieldState(initialText = state.query)
    val focusRequester = remember { FocusRequester() }
    val isImeVisible = WindowInsets.isImeVisible
    var hasShownIme by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(isImeVisible) {
        if (isImeVisible) {
            hasShownIme = true
        } else if (hasShownIme) {
            onCloseFromImeHide()
        }
    }

    LaunchedEffect(state.query) {
        if (textFieldState.text.toString() != state.query) {
            textFieldState.setTextAndPlaceCursorAtEnd(state.query)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .collect { query ->
                if (query != state.query) {
                    onQueryChanged(query)
                }
            }
    }

    val contentColor = MaterialTheme.colorScheme.onSurface
    val subtleContentColor = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FrostedGlassContainer(
            shape = CircleShape,
            backdropLayer = backdropLayer,
            backdropCoordinates = backdropCoordinates,
            modifier = Modifier.weight(1f),
        ) {
            OutlinedTextField(
                state = textFieldState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    disabledBorderColor = Color.Transparent,
                    focusedTextColor = contentColor,
                    unfocusedTextColor = contentColor,
                    focusedPlaceholderColor = subtleContentColor,
                    unfocusedPlaceholderColor = subtleContentColor,
                    cursorColor = MaterialTheme.colorScheme.primary,
                ),
                labelPosition = TextFieldLabelPosition.Inside(),
                placeholder = {
                    Text(text = stringResource(R.string.feature_browser_impl_find_placeholder))
                },
                trailingIcon = {
                    Row(
                        modifier = Modifier.padding(end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FindNavigationIconButton(
                            icon = LoreIcons.ChevronUp,
                            contentDescription = stringResource(R.string.feature_browser_impl_find_previous),
                            enabled = state.totalMatches > 0,
                            onClick = onFindPrevious,
                        )
                        FindNavigationIconButton(
                            icon = LoreIcons.ChevronDown,
                            contentDescription = stringResource(R.string.feature_browser_impl_find_next),
                            enabled = state.totalMatches > 0,
                            onClick = onFindNext,
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { onFindNext() },
                textStyle = MaterialTheme.typography.bodyLarge,
            )
        }

        val closeButtonSize = IconButtonDefaults.mediumContainerSize(
            IconButtonDefaults.IconButtonWidthOption.Uniform,
        )
        FrostedGlassContainer(
            shape = CircleShape,
            backdropLayer = backdropLayer,
            backdropCoordinates = backdropCoordinates,
            modifier = Modifier.size(closeButtonSize),
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(closeButtonSize),
                shape = CircleShape,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = contentColor,
                ),
            ) {
                Icon(
                    painter = painterResource(LoreIcons.Cross),
                    contentDescription = stringResource(R.string.feature_browser_impl_find_close),
                    modifier = Modifier.size(IconButtonDefaults.mediumIconSize),
                )
            }
        }
    }
}

@Composable
private fun FrostedGlassContainer(
    shape: Shape,
    backdropLayer: GraphicsLayer?,
    backdropCoordinates: LayoutCoordinates?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isInspectionMode = LocalInspectionMode.current
    val rootBackdrop = LocalTranslucentBackdrop.current
    val resolvedBackdropLayer = backdropLayer ?: rootBackdrop?.layer
    val resolvedBackdropCoordinates = backdropCoordinates ?: rootBackdrop?.coordinates
    val supportsBackdropBlur = !isInspectionMode &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        resolvedBackdropLayer != null
    val density = LocalDensity.current
    val blurRadiusPx = with(density) { TranslucentSurfaceTokens.BackdropBlurRadius.toPx() }
    val isDarkSurface = MaterialTheme.colorScheme.surfaceContainerHigh.luminance() < 0.5f
    val tintAlpha = TranslucentSurfaceTokens.floatingControlAlpha(
        isDarkSurface = isDarkSurface,
        hasLiveBlur = supportsBackdropBlur,
    )
    val frostedTint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = tintAlpha)
    val outlineStroke = BorderStroke(
        width = TranslucentSurfaceTokens.HairlineBorderWidth,
        color = TranslucentSurfaceTokens.hairlineBorderColor(isDarkSurface = isDarkSurface),
    )
    var selfCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = modifier
            .onGloballyPositioned { selfCoordinates = it }
            .clip(shape)
            .border(border = outlineStroke, shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        if (supportsBackdropBlur) {
            val offsetInBackdrop = remember(selfCoordinates, resolvedBackdropCoordinates) {
                val child = selfCoordinates
                val root = resolvedBackdropCoordinates
                if (child != null && root != null && child.isAttached && root.isAttached) {
                    root.localPositionOf(child, Offset.Zero)
                } else {
                    Offset.Zero
                }
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            renderEffect = android.graphics.RenderEffect
                                .createBlurEffect(
                                    blurRadiusPx,
                                    blurRadiusPx,
                                    android.graphics.Shader.TileMode.CLAMP,
                                )
                                .asComposeRenderEffect()
                        }
                    }
                    .drawBehind {
                        if (resolvedBackdropLayer.size.width <= 0 || resolvedBackdropLayer.size.height <= 0) {
                            return@drawBehind
                        }
                        translate(left = -offsetInBackdrop.x, top = -offsetInBackdrop.y) {
                            drawLayer(resolvedBackdropLayer)
                        }
                    },
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(frostedTint),
        )
        content()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FindNavigationIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(
            IconButtonDefaults.extraSmallContainerSize(
                IconButtonDefaults.IconButtonWidthOption.Uniform,
            ),
        ),
        shape = IconButtonDefaults.smallRoundShape,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(IconButtonDefaults.smallIconSize),
        )
    }
}

internal class FindInPagePreviewParameterProvider : PreviewParameterProvider<FindInPageState> {
    override val values: Sequence<FindInPageState> =
        LorePreviewParameterData.sampleFindInPageStates.filter { it.isActive }.asSequence()
}

@ThemePreviews
@Composable
private fun FindInPageBarPreview(
    @PreviewParameter(FindInPagePreviewParameterProvider::class)
    state: FindInPageState,
) {
    LoreTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF3E6B89),
                            Color(0xFF9C6B43),
                        ),
                    ),
                ),
        ) {
            FindInPageBar(
                state = state,
                onQueryChanged = {},
                onFindPrevious = {},
                onFindNext = {},
                onClose = {},
            )
        }
    }
}
