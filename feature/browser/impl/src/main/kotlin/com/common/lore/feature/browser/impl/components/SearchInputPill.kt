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

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.ActiveBangSelection
import com.common.lore.core.model.data.BangCategory
import com.common.lore.core.ui.LocalTranslucentBackdrop
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.chrome.TranslucentSurfaceTokens
import kotlin.math.roundToInt

/**
 * Navigation, copy, and reload actions displayed by [SearchInputPill] when resting inside
 * [PageOptionsBottomSheet] before the user taps the address text to edit.
 */
internal data class PageOptionsPillActions(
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

private enum class PillTrailingMode {
    PAGE_ACTIONS,
    CLEAR,
    IDLE_ACTIONS,
    NONE,
}

/**
 * Pill-shaped search and address input bar backed by Material 3 Expressive's state-based
 * filled [TextField] with [CircleShape] and [TextFieldDefaults.tonalColors].
 */
@Composable
internal fun SearchInputPill(
    state: TextFieldState,
    isPrivate: Boolean,
    canTogglePrivate: Boolean,
    focusRequester: FocusRequester,
    onClearQuery: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isEditing: Boolean = true,
    pageActions: PageOptionsPillActions? = null,
    onVoiceSearchClick: (() -> Unit)? = null,
    activeBang: ActiveBangSelection? = null,
    onClearActiveBang: () -> Unit = {},
    containerColorOverride: Color? = null,
    trailingActionAlphaProvider: () -> Float = { 1f },
    pageActionsRevealAlphaProvider: () -> Float = { 1f },
) {
    val rawContainerColor = if (isPrivate) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val pillContainerColor = containerColorOverride ?: rawContainerColor.copy(
        alpha = TranslucentSurfaceTokens.floatingControlAlpha(
            isDarkSurface = rawContainerColor.luminance() < 0.5f,
            hasLiveBlur = LocalTranslucentBackdrop.current != null,
        ),
    )
    val colors = TextFieldDefaults.tonalColors().copy(
        focusedContainerColor = pillContainerColor,
        unfocusedContainerColor = pillContainerColor,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val showPageActions = pageActions != null && !isEditing
    val leadingVisibleState = remember { MutableTransitionState(showPageActions) }.apply {
        targetState = showPageActions
    }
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
        showPageActions -> PillTrailingMode.PAGE_ACTIONS
        state.text.isNotEmpty() || activeBang != null -> PillTrailingMode.CLEAR
        canTogglePrivate || onVoiceSearchClick != null -> PillTrailingMode.IDLE_ACTIONS
        else -> PillTrailingMode.NONE
    }
    val hasTrailingSlot = pageActions != null ||
        state.text.isNotEmpty() ||
        activeBang != null ||
        canTogglePrivate ||
        onVoiceSearchClick != null

    val leadingSlot: (@Composable () -> Unit)? = when {
        pageActions != null && (leadingVisibleState.currentState || leadingVisibleState.targetState) -> {
            {
                AnimatedVisibility(
                    visibleState = leadingVisibleState,
                    enter = fadeIn(tween(150)) + expandHorizontally(tween(170)),
                    exit = fadeOut(tween(120)) + shrinkHorizontally(tween(150)),
                ) {
                    Row(
                        modifier = Modifier
                            .morphReveal(pageActionsRevealAlphaProvider)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillActionIconButton(
                            icon = LoreIcons.ChevronLeft,
                            contentDescription = stringResource(R.string.feature_browser_impl_back),
                            enabled = pageActions.canGoBack,
                            onClick = pageActions.onGoBack,
                        )
                        PillActionIconButton(
                            icon = LoreIcons.ChevronRight,
                            contentDescription = stringResource(R.string.feature_browser_impl_forward),
                            enabled = pageActions.canGoForward,
                            onClick = pageActions.onGoForward,
                        )
                    }
                }
            }
        }

        !showPageActions && activeBang != null -> {
            {
                ActiveBangChip(
                    activeBang = activeBang,
                    onClick = onClearActiveBang,
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                )
            }
        }

        else -> null
    }

    TextField(
        state = state,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onPreviewKeyEvent { event ->
                if (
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
        readOnly = showPageActions,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            textAlign = if (showPageActions) TextAlign.Center else TextAlign.Start,
        ),
        placeholder = {
            val placeholderText = when {
                activeBang != null && activeBang.category == BangCategory.AI ->
                    stringResource(R.string.feature_browser_impl_bang_placeholder_ask, activeBang.siteName)

                activeBang != null ->
                    stringResource(R.string.feature_browser_impl_bang_placeholder_search, activeBang.siteName)

                else -> stringResource(R.string.feature_browser_impl_address_bar_placeholder)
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
                AnimatedContent(
                    targetState = trailingMode,
                    transitionSpec = {
                        (fadeIn() + scaleIn(initialScale = 0.8f))
                            .togetherWith(fadeOut() + scaleOut(targetScale = 0.8f))
                    },
                    contentAlignment = Alignment.Center,
                    label = "SearchInputPillTrailingAction",
                ) { mode ->
                    when (mode) {
                        PillTrailingMode.PAGE_ACTIONS -> {
                            Row(
                                modifier = Modifier
                                    .morphReveal(pageActionsRevealAlphaProvider)
                                    .padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PillActionIconButton(
                                    icon = LoreIcons.ChainLink,
                                    contentDescription = stringResource(
                                        R.string.feature_browser_impl_menu_copy_link,
                                    ),
                                    enabled = pageActions!!.canCopyAndReload,
                                    onClick = pageActions.onCopyLink,
                                )
                                PillActionIconButton(
                                    icon = if (pageActions.isLoading) {
                                        LoreIcons.Cross
                                    } else {
                                        LoreIcons.ArrowRotateClockwise
                                    },
                                    contentDescription = stringResource(
                                        if (pageActions.isLoading) {
                                            R.string.feature_browser_impl_stop
                                        } else {
                                            R.string.feature_browser_impl_reload
                                        },
                                    ),
                                    enabled = pageActions.canCopyAndReload,
                                    onClick = pageActions.onReloadOrStop,
                                )
                            }
                        }

                        PillTrailingMode.CLEAR -> {
                            IconButton(
                                onClick = onClearQuery,
                                modifier = Modifier
                                    .morphReveal(trailingActionAlphaProvider)
                                    .padding(end = 4.dp),
                            ) {
                                Icon(
                                    painter = painterResource(LoreIcons.CircleX),
                                    contentDescription = stringResource(R.string.feature_browser_impl_clear_input),
                                )
                            }
                        }

                        PillTrailingMode.IDLE_ACTIONS -> {
                            Row(
                                modifier = Modifier
                                    .morphReveal(trailingActionAlphaProvider)
                                    .padding(end = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (onVoiceSearchClick != null) {
                                    IconButton(onClick = onVoiceSearchClick) {
                                        Icon(
                                            painter = painterResource(LoreIcons.Microphone),
                                            contentDescription = stringResource(
                                                R.string.feature_browser_impl_voice_search_cd,
                                            ),
                                        )
                                    }
                                }

                                if (canTogglePrivate) {
                                    val toggleIcon = if (isPrivate) {
                                        LoreIcons.AnonymousFilled
                                    } else {
                                        LoreIcons.Anonymous
                                    }
                                    val toggleDescription = stringResource(
                                        if (isPrivate) {
                                            R.string.feature_browser_impl_private_toggle_on
                                        } else {
                                            R.string.feature_browser_impl_private_toggle_off
                                        },
                                    )

                                    IconToggleButton(
                                        checked = isPrivate,
                                        onCheckedChange = { onTogglePrivateMode() },
                                    ) {
                                        Icon(
                                            painter = painterResource(toggleIcon),
                                            contentDescription = toggleDescription,
                                            tint = if (isPrivate) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        PillTrailingMode.NONE -> Unit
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
}

@Composable
private fun ActiveBangChip(
    activeBang: ActiveBangSelection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAi = activeBang.category == BangCategory.AI
    val containerColor = if (isAi) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (isAi) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val label = stringResource(
        if (isAi) {
            R.string.feature_browser_impl_bang_ask_label
        } else {
            R.string.feature_browser_impl_bang_search_label
        },
        activeBang.siteName,
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.widthIn(max = 176.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(
                    if (isAi) LoreIcons.SearchIntelligence else LoreIcons.MagnifyingGlass,
                ),
                contentDescription = stringResource(
                    R.string.feature_browser_impl_bang_clear_cd,
                    activeBang.siteName,
                ),
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PillActionIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier =
        Modifier.size(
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

private data class SearchInputPillPreviewState(
    val query: String,
    val isPrivate: Boolean,
    val canTogglePrivate: Boolean,
    val isEditing: Boolean = true,
    val showPageActions: Boolean = false,
    val activeBang: ActiveBangSelection? = null,
)

private class SearchInputPillPreviewParameterProvider : PreviewParameterProvider<SearchInputPillPreviewState> {
    override val values: Sequence<SearchInputPillPreviewState> = sequenceOf(
        SearchInputPillPreviewState(
            query = "",
            isPrivate = false,
            canTogglePrivate = true,
        ),
        SearchInputPillPreviewState(
            query = "kotlin coroutines",
            isPrivate = false,
            canTogglePrivate = false,
            activeBang = ActiveBangSelection(
                trigger = "w",
                siteName = "Wikipedia",
                templateUrl = "https://en.wikipedia.org/w/index.php?search={searchTerms}",
                category = BangCategory.SEARCH,
            ),
        ),
        SearchInputPillPreviewState(
            query = "",
            isPrivate = false,
            canTogglePrivate = false,
            activeBang = ActiveBangSelection(
                trigger = "chatgpt",
                siteName = "ChatGPT",
                templateUrl = "https://chatgpt.com/?q={searchTerms}",
                category = BangCategory.AI,
            ),
        ),
        SearchInputPillPreviewState(
            query = "developer.android.com",
            isPrivate = false,
            canTogglePrivate = false,
            isEditing = false,
            showPageActions = true,
        ),
        SearchInputPillPreviewState(
            query = "private search",
            isPrivate = true,
            canTogglePrivate = true,
        ),
    )
}

@ThemePreviews
@Composable
private fun SearchInputPillPreview(
    @PreviewParameter(SearchInputPillPreviewParameterProvider::class)
    previewState: SearchInputPillPreviewState,
) {
    val textFieldState = rememberTextFieldState(initialText = previewState.query)
    val focusRequester = remember { FocusRequester() }
    val pageActions = if (previewState.showPageActions) {
        PageOptionsPillActions(
            canGoBack = true,
            canGoForward = false,
            canCopyAndReload = true,
            isLoading = false,
            onGoBack = {},
            onGoForward = {},
            onCopyLink = {},
            onReloadOrStop = {},
            onEnterEditMode = {},
        )
    } else {
        null
    }
    LoreTheme {
        Surface(
            color = if (previewState.isPrivate) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchInputPill(
                    state = textFieldState,
                    isPrivate = previewState.isPrivate,
                    canTogglePrivate = previewState.canTogglePrivate,
                    focusRequester = focusRequester,
                    onClearQuery = {},
                    onTogglePrivateMode = {},
                    onSubmit = {},
                    isEditing = previewState.isEditing,
                    pageActions = pageActions,
                    activeBang = previewState.activeBang,
                )
            }
        }
    }
}
