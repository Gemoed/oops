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
package com.common.lore.feature.extensions.impl.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.extensions.impl.R

@Composable
internal fun RemoveExtensionDialog(
    extensionName: String,
    onConfirmRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.feature_extensions_impl_remove_dialog_title, extensionName))
        },
        text = {
            Text(text = stringResource(R.string.feature_extensions_impl_remove_dialog_body))
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmRemove,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(text = stringResource(R.string.feature_extensions_impl_remove_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.feature_extensions_impl_cancel))
            }
        },
    )
}

@ThemePreviews
@Composable
private fun RemoveExtensionDialogPreview() {
    LoreTheme {
        RemoveExtensionDialog(
            extensionName = "uBlock Origin",
            onConfirmRemove = {},
            onDismiss = {},
        )
    }
}
