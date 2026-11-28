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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.browser.impl.R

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
) {
    val tonalColors = TextFieldDefaults.tonalColors()
    val colors = if (isPrivate) {
        val onTertiaryContainer = MaterialTheme.colorScheme.onTertiaryContainer
        val mutedTertiary = onTertiaryContainer.copy(alpha = 0.72f)
        tonalColors.copy(
            focusedTextColor = onTertiaryContainer,
            unfocusedTextColor = onTertiaryContainer,
            focusedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
            cursorColor = onTertiaryContainer,
            focusedLeadingIconColor = mutedTertiary,
            unfocusedLeadingIconColor = mutedTertiary,
            focusedTrailingIconColor = mutedTertiary,
            unfocusedTrailingIconColor = mutedTertiary,
            focusedPlaceholderColor = mutedTertiary,
            unfocusedPlaceholderColor = mutedTertiary,
        )
    } else {
        tonalColors
    }

    val hasTrailingActions = state.text.isNotEmpty() || canTogglePrivate

    TextField(
        state = state,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        enabled = enabled,
        textStyle = MaterialTheme.typography.bodyLarge,
        placeholder = {
            Text(
                text = stringResource(
                    if (isPrivate) {
                        R.string.feature_browser_impl_search_private_placeholder
                    } else {
                        R.string.feature_browser_impl_address_bar_placeholder
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingIcon = if (hasTrailingActions) {
            {
                AnimatedContent(
                    targetState = state.text.isNotEmpty(),
                    modifier = Modifier.padding(end = 4.dp),
                    transitionSpec = {
                        (fadeIn() + scaleIn(initialScale = 0.8f))
                            .togetherWith(fadeOut() + scaleOut(targetScale = 0.8f))
                    },
                    contentAlignment = Alignment.Center,
                    label = "SearchInputPillTrailingAction",
                ) { hasText ->
                    if (hasText) {
                        IconButton(onClick = onClearQuery) {
                            Icon(
                                painter = painterResource(LoreIcons.DismissCircleFilled),
                                contentDescription = stringResource(R.string.feature_browser_impl_clear_input),
                            )
                        }
                    } else if (canTogglePrivate) {
                        val toggleIcon = if (isPrivate) LoreIcons.IncognitoFilled else LoreIcons.Incognito
                        val toggleDescription = stringResource(
                            if (isPrivate) {
                                R.string.feature_browser_impl_private_toggle_on
                            } else {
                                R.string.feature_browser_impl_private_toggle_off
                            },
                        )

                        FilledTonalIconToggleButton(
                            checked = isPrivate,
                            onCheckedChange = { onTogglePrivateMode() },
                        ) {
                            Icon(
                                painter = painterResource(toggleIcon),
                                contentDescription = toggleDescription,
                            )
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
        shape = CircleShape,
        colors = colors,
    )
}

private data class SearchInputPillPreviewState(
    val query: String,
    val isPrivate: Boolean,
    val canTogglePrivate: Boolean,
)

private class SearchInputPillPreviewParameterProvider : PreviewParameterProvider<SearchInputPillPreviewState> {
    override val values: Sequence<SearchInputPillPreviewState> = sequenceOf(
        SearchInputPillPreviewState(
            query = "",
            isPrivate = false,
            canTogglePrivate = true,
        ),
        SearchInputPillPreviewState(
            query = "https://developer.android.com/compose",
            isPrivate = false,
            canTogglePrivate = false,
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
    LoreTheme {
        Surface(
            color = if (previewState.isPrivate) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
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
                )
            }
        }
    }
}
