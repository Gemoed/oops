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

import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.feature.settings.impl.R

/**
 * Confirmation dialog for clearing the selected browsing data categories.
 */
@Composable
internal fun ClearBrowsingDataDialog(
    isClearing: Boolean,
    onConfirmClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isClearing) onDismiss() },
        title = {
            Text(text = stringResource(R.string.feature_settings_impl_clear_dialog_title))
        },
        text = {
            Text(text = stringResource(R.string.feature_settings_impl_clear_browsing_data_subtitle))
        },
        confirmButton = {
            Button(
                onClick = onConfirmClear,
                enabled = !isClearing,
            ) {
                if (isClearing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(text = stringResource(R.string.feature_settings_impl_clear_action))
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isClearing,
            ) {
                Text(text = stringResource(R.string.feature_settings_impl_cancel_action))
            }
        },
    )
}

@ThemePreviews
@Composable
private fun ClearBrowsingDataDialogPreview() {
    OopsTheme {
        ClearBrowsingDataDialog(
            isClearing = false,
            onConfirmClear = {},
            onDismiss = {},
        )
    }
}

@ThemePreviews
@Composable
private fun ClearBrowsingDataDialogClearingPreview() {
    OopsTheme {
        ClearBrowsingDataDialog(
            isClearing = true,
            onConfirmClear = {},
            onDismiss = {},
        )
    }
}
