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
package com.common.lore.ui.extensions

import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.common.lore.R
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

@Composable
internal fun ExtensionProcessCrashDialog(
    onRetry: () -> Unit,
    onContinueDisabled: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        icon = {
            Icon(
                painter = painterResource(LoreIcons.ExclamationTriangleFilled),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(text = stringResource(R.string.app_ext_crash_title))
        },
        text = {
            Text(text = stringResource(R.string.app_ext_crash_body))
        },
        confirmButton = {
            Button(onClick = onRetry) {
                Text(text = stringResource(R.string.app_ext_crash_retry))
            }
        },
        dismissButton = {
            TextButton(onClick = onContinueDisabled) {
                Text(text = stringResource(R.string.app_ext_crash_continue_disabled))
            }
        },
    )
}

@ThemePreviews
@Composable
private fun ExtensionProcessCrashDialogPreview() {
    LoreTheme {
        ExtensionProcessCrashDialog(
            onRetry = {},
            onContinueDisabled = {},
        )
    }
}
