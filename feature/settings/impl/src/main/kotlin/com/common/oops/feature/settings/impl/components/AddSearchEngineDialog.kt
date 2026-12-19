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
package com.common.oops.feature.settings.impl.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.errorRes
import com.common.oops.feature.settings.impl.search.CustomSearchUrlError
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Dialog for adding or editing a custom search engine with Name and URL fields.
 */
@Composable
internal fun AddSearchEngineDialog(
    nameError: Boolean,
    urlError: CustomSearchUrlError?,
    onConfirmAdd: (name: String, url: String) -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
    initialUrl: String = "",
    isEditing: Boolean = false,
    onClearErrors: () -> Unit = {},
) {
    val nameState = rememberTextFieldState(initialText = initialName)
    val urlState = rememberTextFieldState(initialText = initialUrl)
    val hasNameText by remember(nameState) { computedStateOf { nameState.text.isNotEmpty() } }
    val hasUrlText by remember(urlState) { computedStateOf { urlState.text.isNotEmpty() } }
    val currentOnClearErrors by rememberUpdatedState(onClearErrors)

    LaunchedEffect(nameState, urlState) {
        launch {
            snapshotFlow { nameState.text.toString() }
                .drop(1)
                .collect { currentOnClearErrors() }
        }
        launch {
            snapshotFlow { urlState.text.toString() }
                .drop(1)
                .collect { currentOnClearErrors() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (isEditing) {
                        R.string.feature_settings_impl_search_engine_edit_title
                    } else {
                        R.string.feature_settings_impl_add_search_engine
                    },
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    state = nameState,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(text = stringResource(R.string.feature_settings_impl_add_search_engine_name_label))
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    isError = nameError,
                    supportingText = if (nameError) {
                        {
                            Text(
                                text = stringResource(
                                    R.string.feature_settings_impl_add_search_engine_name_error_blank,
                                ),
                            )
                        }
                    } else {
                        null
                    },
                    trailingIcon = if (hasNameText) {
                        {
                            IconButton(onClick = { nameState.clearText() }) {
                                Icon(
                                    painter = painterResource(OopsIcons.Close),
                                    contentDescription = stringResource(R.string.feature_settings_impl_clear_text_field),
                                )
                            }
                        }
                    } else {
                        null
                    },
                )

                OutlinedTextField(
                    state = urlState,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(text = stringResource(R.string.feature_settings_impl_add_search_engine_url_label))
                    },
                    placeholder = {
                        Text(text = stringResource(R.string.feature_settings_impl_custom_url_placeholder))
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    isError = urlError != null,
                    supportingText = {
                        Text(
                            text = if (urlError != null) {
                                stringResource(urlError.errorRes())
                            } else {
                                stringResource(
                                    R.string.feature_settings_impl_add_search_engine_url_example,
                                    "%s",
                                    "%s",
                                )
                            },
                        )
                    },
                    trailingIcon = if (hasUrlText) {
                        {
                            IconButton(onClick = { urlState.clearText() }) {
                                Icon(
                                    painter = painterResource(OopsIcons.Close),
                                    contentDescription = stringResource(R.string.feature_settings_impl_clear_text_field),
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmAdd(nameState.text.toString(), urlState.text.toString())
                },
            ) {
                Text(
                    text = stringResource(
                        if (isEditing) {
                            R.string.feature_settings_impl_search_engine_save_confirm
                        } else {
                            R.string.feature_settings_impl_add_search_engine_confirm
                        },
                    ),
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.feature_settings_impl_cancel_action))
            }
        },
    )
}

@ThemePreviews
@Composable
private fun AddSearchEngineDialogPreview() {
    OopsTheme {
        AddSearchEngineDialog(
            nameError = false,
            urlError = null,
            onConfirmAdd = { _, _ -> },
            onDismiss = {},
        )
    }
}
