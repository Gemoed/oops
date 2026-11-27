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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.browser.impl.R

/**
 * Keyboard-first bottom address/search bar paired with compact navigation controls.
 */
@Composable
internal fun BrowserBottomBar(
    addressBarInput: String,
    isEditing: Boolean,
    isEmptyStart: Boolean,
    isLoading: Boolean,
    isSecure: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onAddressFocusChanged: (Boolean) -> Unit,
    onAddressInputChanged: (String) -> Unit,
    onClearInput: () -> Unit,
    onSubmitAddress: (String) -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isInspectionMode = LocalInspectionMode.current

    var fieldValue by remember {
        mutableStateOf(TextFieldValue(text = addressBarInput))
    }

    LaunchedEffect(addressBarInput, isEditing) {
        if (fieldValue.text != addressBarInput) {
            fieldValue = TextFieldValue(
                text = addressBarInput,
                selection = if (isEditing) TextRange(0, addressBarInput.length) else TextRange.Zero,
            )
        }
    }

    LaunchedEffect(isEmptyStart, isInspectionMode) {
        if (isEmptyStart && !isInspectionMode) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val submitCurrent = {
        focusManager.clearFocus()
        keyboardController?.hide()
        onSubmitAddress(fieldValue.text)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!isEmptyStart) {
                IconButton(
                    onClick = onGoBack,
                    enabled = canGoBack,
                ) {
                    Icon(
                        imageVector = LoreIcons.ArrowBack,
                        contentDescription = stringResource(R.string.feature_browser_impl_back),
                    )
                }
                IconButton(
                    onClick = onGoForward,
                    enabled = canGoForward,
                ) {
                    Icon(
                        imageVector = LoreIcons.ArrowForward,
                        contentDescription = stringResource(R.string.feature_browser_impl_forward),
                    )
                }
            }

            OutlinedTextField(
                value = fieldValue,
                onValueChange = { updated ->
                    fieldValue = updated
                    onAddressInputChanged(updated.text)
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onFocusChanged { state ->
                        val focused = state.isFocused
                        onAddressFocusChanged(focused)
                        if (focused && fieldValue.text.isNotEmpty()) {
                            fieldValue = fieldValue.copy(
                                selection = TextRange(0, fieldValue.text.length),
                            )
                        }
                    },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                placeholder = {
                    Text(
                        text = stringResource(R.string.feature_browser_impl_address_bar_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    val icon = if (isSecure && !isEditing && addressBarInput.isNotBlank()) {
                        LoreIcons.Lock
                    } else {
                        LoreIcons.Search
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                trailingIcon = if (isEditing && fieldValue.text.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            fieldValue = TextFieldValue("")
                            onClearInput()
                        }) {
                            Icon(
                                imageVector = LoreIcons.Close,
                                contentDescription = stringResource(R.string.feature_browser_impl_clear_input),
                            )
                        }
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(
                    onGo = { submitCurrent() },
                    onSearch = { submitCurrent() },
                    onDone = { submitCurrent() },
                ),
                textStyle = MaterialTheme.typography.bodyMedium,
            )

            if (!isEmptyStart) {
                IconButton(onClick = onReloadOrStop) {
                    Icon(
                        imageVector = if (isLoading) LoreIcons.Close else LoreIcons.Refresh,
                        contentDescription = stringResource(
                            if (isLoading) {
                                R.string.feature_browser_impl_stop
                            } else {
                                R.string.feature_browser_impl_reload
                            },
                        ),
                    )
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun BrowserBottomBarEmptyPreview() {
    LoreTheme {
        BrowserBottomBar(
            addressBarInput = "",
            isEditing = false,
            isEmptyStart = true,
            isLoading = false,
            isSecure = false,
            canGoBack = false,
            canGoForward = false,
            onAddressFocusChanged = {},
            onAddressInputChanged = {},
            onClearInput = {},
            onSubmitAddress = {},
            onGoBack = {},
            onGoForward = {},
            onReloadOrStop = {},
        )
    }
}

@ThemePreviews
@Composable
private fun BrowserBottomBarLoadedPreview() {
    LoreTheme {
        BrowserBottomBar(
            addressBarInput = "https://example.org",
            isEditing = false,
            isEmptyStart = false,
            isLoading = false,
            isSecure = true,
            canGoBack = true,
            canGoForward = false,
            onAddressFocusChanged = {},
            onAddressInputChanged = {},
            onClearInput = {},
            onSubmitAddress = {},
            onGoBack = {},
            onGoForward = {},
            onReloadOrStop = {},
        )
    }
}

@ThemePreviews
@Composable
private fun BrowserBottomBarLoadingEditingPreview() {
    LoreTheme {
        BrowserBottomBar(
            addressBarInput = "kotlin coroutines",
            isEditing = true,
            isEmptyStart = false,
            isLoading = true,
            isSecure = false,
            canGoBack = true,
            canGoForward = true,
            onAddressFocusChanged = {},
            onAddressInputChanged = {},
            onClearInput = {},
            onSubmitAddress = {},
            onGoBack = {},
            onGoForward = {},
            onReloadOrStop = {},
        )
    }
}
