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
package com.common.oops.core.ui.search

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.data.ActiveBangSelection
import com.common.oops.core.model.data.BangCategory
import com.common.oops.core.ui.BrowserExitEasing
import com.common.oops.core.ui.BrowserStandardEasing
import com.common.oops.core.ui.R
import kotlin.math.roundToInt

/**
 * Navigation, copy, and reload actions displayed by [OopsSearchInputPill] when resting inside
 * page options before the user taps the address text to edit.
 */
data class OopsPageOptionsPillActions(
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val canCopyAndReload: Boolean,
    val isLoading: Boolean,
    val onGoBack: () -> Unit,
    val onGoForward: () -> Unit,
    val onCopyLink: () -> Unit,
    val onReloadOrStop: () -> Unit,
    val onEnterEditMode: () -> Unit,
)

private val PageActionsOuterPadding = 12.dp
private val PageActionsInnerPadding = 4.dp
private val PageActionsButtonSpacing = 8.dp

private enum class CorePillTrailingMode {
    PAGE_ACTIONS,
    CLEAR,
    IDLE_ACTIONS,
    NONE,
}

/**
 * Shared pill-shaped search and address input bar backed by Material 3 Expressive's state-based
 * filled [TextField] with [CircleShape] and [TextFieldDefaults.tonalColors].
 */
@Composable
fun OopsSearchInputPill(
    state: TextFieldState,
    isPrivate: Boolean,
    canTogglePrivate: Boolean,
    focusRequester: FocusRequester,
    onClearQuery: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnlyOverride: Boolean = false,
    isEditing: Boolean = true,
    pageActions: OopsPageOptionsPillActions? = null,
    isVoiceInPill: Boolean = false,
    isVoiceProcessing: Boolean = false,
    voiceActionButton: (@Composable () -> Unit)? = null,
    voiceOverlay: (@Composable () -> Unit)? = null,
    activeBang: ActiveBangSelection? = null,
    onClearActiveBang: () -> Unit = {},
    containerColorOverride: Color? = null,
    trailingActionAlphaProvider: () -> Float = { 1f },
    pageActionsRevealAlphaProvider: () -> Float = { 1f },
) {
    val rawContainerColor = if (isPrivate) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceBright
    }
    val pillContainerColor = containerColorOverride ?: rawContainerColor
    val pillContentColor = MaterialTheme.colorScheme.onSurface

    val showPageActions = pageActions != null && !isEditing
    val voiceActive = !showPageActions && isVoiceInPill
    val idleContentAlpha by animateFloatAsState(
        targetValue = if (voiceActive) 0f else 1f,
        animationSpec = tween(
            durationMillis = if (voiceActive) 130 else 170,
            easing = if (voiceActive) BrowserExitEasing else BrowserStandardEasing,
        ),
        label = "SearchInputPillIdleContentAlpha",
    )

    val colors = TextFieldDefaults.tonalColors().copy(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedTextColor = pillContentColor.copy(alpha = idleContentAlpha),
        unfocusedTextColor = pillContentColor.copy(alpha = idleContentAlpha),
        focusedPlaceholderColor = pillContentColor.copy(alpha = idleContentAlpha),
        unfocusedPlaceholderColor = pillContentColor.copy(alpha = idleContentAlpha),
        cursorColor = if (voiceActive || readOnlyOverride) Color.Transparent else MaterialTheme.colorScheme.primary,
        focusedLeadingIconColor = pillContentColor,
        unfocusedLeadingIconColor = pillContentColor,
        focusedTrailingIconColor = pillContentColor,
        unfocusedTrailingIconColor = pillContentColor,
    )

    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(showPageActions, pageActions) {
        if (showPageActions) {
            interactionSource.interactions.collect { interaction ->
                if (interaction is PressInteraction.Release) {
                    pageActions.onEnterEditMode()
                }
            }
        }
    }

    val trailingMode = when {
        showPageActions -> CorePillTrailingMode.PAGE_ACTIONS
        voiceActive -> CorePillTrailingMode.IDLE_ACTIONS
        state.text.isNotEmpty() || activeBang != null -> CorePillTrailingMode.CLEAR
        canTogglePrivate || voiceActionButton != null -> CorePillTrailingMode.IDLE_ACTIONS
        else -> CorePillTrailingMode.NONE
    }
    val hasTrailingSlot = pageActions != null ||
        voiceActive ||
        state.text.isNotEmpty() ||
        activeBang != null ||
        canTogglePrivate ||
        voiceActionButton != null

    val leadingSlot: (@Composable () -> Unit)? = when {
        showPageActions -> {
            {
                CorePillPageActionRow(
                    alphaProvider = pageActionsRevealAlphaProvider,
                    contentPadding = PaddingValues(
                        start = PageActionsOuterPadding,
                        end = PageActionsInnerPadding,
                    ),
                ) {
                    CorePillActionIconButton(
                        icon = OopsIcons.ChevronLeft,
                        contentDescription = stringResource(R.string.core_ui_back),
                        enabled = pageActions!!.canGoBack,
                        onClick = pageActions.onGoBack,
                    )
                    CorePillActionIconButton(
                        icon = OopsIcons.ChevronRight,
                        contentDescription = stringResource(R.string.core_ui_forward),
                        enabled = pageActions.canGoForward,
                        onClick = pageActions.onGoForward,
                    )
                }
            }
        }

        !showPageActions && !voiceActive && activeBang != null -> {
            {
                ActiveBangFaviconIndicator(
                    activeBang = activeBang,
                    onClick = onClearActiveBang,
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                )
            }
        }

        else -> null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(pillContainerColor),
        contentAlignment = Alignment.CenterStart,
    ) {
        SearchPillLoadingGlowEffect(
            isLoading = !showPageActions && isVoiceProcessing,
            isPrivate = isPrivate,
            modifier = Modifier.matchParentSize(),
        )

        TextField(
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (
                        !voiceActive &&
                        activeBang != null &&
                        state.text.isEmpty() &&
                        event.type == KeyEventType.KeyDown &&
                        event.key == Key.Backspace
                    ) {
                        onClearActiveBang()
                        true
                    } else {
                        false
                    }
                },
            enabled = enabled,
            readOnly = showPageActions || voiceActive || readOnlyOverride,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                textAlign = if (showPageActions) TextAlign.Center else TextAlign.Start,
            ),
            placeholder = {
                val placeholderText = when {
                    activeBang != null && activeBang.category == BangCategory.AI ->
                        stringResource(R.string.core_ui_bang_placeholder_ask, activeBang.siteName)

                    activeBang != null ->
                        stringResource(R.string.core_ui_bang_placeholder_search, activeBang.siteName)

                    else -> stringResource(R.string.core_ui_address_bar_placeholder)
                }
                Text(
                    text = placeholderText,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = if (showPageActions) TextAlign.Center else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (showPageActions) Modifier.fillMaxWidth() else Modifier,
                )
            },
            leadingIcon = leadingSlot,
            trailingIcon = if (hasTrailingSlot) {
                {
                    if (showPageActions) {
                        CorePillPageActionRow(
                            alphaProvider = pageActionsRevealAlphaProvider,
                            contentPadding = PaddingValues(
                                start = PageActionsInnerPadding,
                                end = PageActionsOuterPadding,
                            ),
                        ) {
                            CorePillActionIconButton(
                                icon = OopsIcons.LinkFilled,
                                contentDescription = stringResource(R.string.core_ui_copy_link),
                                enabled = pageActions!!.canCopyAndReload,
                                onClick = pageActions.onCopyLink,
                            )
                            CorePillActionIconButton(
                                icon = if (pageActions.isLoading) {
                                    OopsIcons.Cross
                                } else {
                                    OopsIcons.ArrowRotateClockwise
                                },
                                contentDescription = stringResource(
                                    if (pageActions.isLoading) {
                                        R.string.core_ui_stop
                                    } else {
                                        R.string.core_ui_reload
                                    },
                                ),
                                enabled = pageActions.canCopyAndReload,
                                onClick = pageActions.onReloadOrStop,
                            )
                        }
                    } else {
                        AnimatedContent(
                            targetState = trailingMode,
                            transitionSpec = {
                                if (initialState == CorePillTrailingMode.PAGE_ACTIONS) {
                                    EnterTransition.None.togetherWith(ExitTransition.None)
                                } else {
                                    (fadeIn() + scaleIn(initialScale = 0.8f))
                                        .togetherWith(fadeOut() + scaleOut(targetScale = 0.8f))
                                }
                            },
                            contentAlignment = Alignment.Center,
                            label = "SearchInputPillTrailingAction",
                        ) { mode ->
                            when (mode) {
                                CorePillTrailingMode.PAGE_ACTIONS -> Unit

                                CorePillTrailingMode.CLEAR -> {
                                    IconButton(
                                        onClick = onClearQuery,
                                        modifier = Modifier
                                            .morphReveal(trailingActionAlphaProvider)
                                            .padding(end = 4.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(OopsIcons.CircleX),
                                            contentDescription = stringResource(R.string.core_ui_clear_input),
                                        )
                                    }
                                }

                                CorePillTrailingMode.IDLE_ACTIONS -> {
                                    Row(
                                        modifier = Modifier
                                            .morphReveal(trailingActionAlphaProvider)
                                            .padding(end = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        voiceActionButton?.invoke()

                                        AnimatedVisibility(
                                            visible = canTogglePrivate && !voiceActive,
                                            enter = fadeIn(tween(durationMillis = 150, easing = BrowserStandardEasing)) +
                                                expandHorizontally(tween(durationMillis = 180, easing = BrowserStandardEasing)),
                                            exit = fadeOut(tween(durationMillis = 110, easing = BrowserExitEasing)) +
                                                shrinkHorizontally(tween(durationMillis = 150, easing = BrowserExitEasing)),
                                        ) {
                                            val toggleIcon = if (isPrivate) {
                                                OopsIcons.AnonymousFilled
                                            } else {
                                                OopsIcons.Anonymous
                                            }
                                            val toggleDescription = stringResource(
                                                if (isPrivate) {
                                                    R.string.core_ui_private_toggle_on
                                                } else {
                                                    R.string.core_ui_private_toggle_off
                                                },
                                            )

                                            FilledIconToggleButton(
                                                checked = isPrivate,
                                                onCheckedChange = { onTogglePrivateMode() },
                                                shape = CircleShape,
                                                colors = IconButtonDefaults.filledIconToggleButtonColors(
                                                    containerColor = Color.Transparent,
                                                    contentColor = pillContentColor,
                                                    checkedContainerColor = MaterialTheme.colorScheme.tertiary,
                                                    checkedContentColor = MaterialTheme.colorScheme.onTertiary,
                                                ),
                                            ) {
                                                Icon(
                                                    painter = painterResource(toggleIcon),
                                                    contentDescription = toggleDescription,
                                                )
                                            }
                                        }
                                    }
                                }

                                CorePillTrailingMode.NONE -> Unit
                            }
                        }
                    }
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go,
            ),
            onKeyboardAction = { onSubmit() },
            lineLimits = TextFieldLineLimits.SingleLine,
            interactionSource = interactionSource,
            shape = CircleShape,
            colors = colors,
        )

        voiceOverlay?.invoke()
    }
}

@Composable
fun ActiveBangFaviconIndicator(
    activeBang: ActiveBangSelection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAi = activeBang.category == BangCategory.AI
    val faviconUrl = remember(activeBang.templateUrl) {
        OopsUrlUtils.deriveFaviconUrlFromTemplate(activeBang.templateUrl)
    }
    val clearLabel = stringResource(
        R.string.core_ui_bang_clear_cd,
        activeBang.siteName,
    )
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .semantics { contentDescription = clearLabel }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        FaviconLeadingIcon(
            faviconUrl = faviconUrl,
            fallbackIcon = OopsIcons.SearchIntelligence,
            fallbackTint = if (isAi) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.primary
            },
            iconSize = 20.dp,
        )
    }
}

@Composable
private fun CorePillPageActionRow(
    alphaProvider: () -> Float,
    contentPadding: PaddingValues,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .morphReveal(alphaProvider)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(PageActionsButtonSpacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CorePillActionIconButton(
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
        shapes = IconButtonDefaults.shapes(
            shape = IconButtonDefaults.smallRoundShape,
            pressedShape = IconButtonDefaults.smallPressedShape,
        ),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(IconButtonDefaults.smallIconSize),
        )
    }
}

private fun Modifier.morphReveal(alphaProvider: () -> Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val reveal = alphaProvider().coerceIn(0f, 1f)
    val width = (placeable.width * reveal).roundToInt()
    layout(width, placeable.height) {
        placeable.placeRelative(0, 0)
    }
}.graphicsLayer {
    val reveal = alphaProvider().coerceIn(0f, 1f)
    alpha = reveal
    val scale = 0.8f + 0.2f * reveal
    scaleX = scale
    scaleY = scale
}

@ThemePreviews
@Composable
private fun OopsSearchInputPillPreview() {
    OopsTheme {
        OopsSearchInputPill(
            state = rememberTextFieldState(),
            isPrivate = false,
            canTogglePrivate = true,
            focusRequester = remember { FocusRequester() },
            onClearQuery = {},
            onTogglePrivateMode = {},
            onSubmit = {},
        )
    }
}
