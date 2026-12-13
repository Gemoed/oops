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
package com.common.oops.feature.downloads.impl.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.feature.downloads.impl.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DeleteDownloadsDialog(
    targetCount: Int,
    singleFileName: String?,
    onConfirmDelete: (deleteFromDevice: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var deleteFromDevice by rememberSaveable(targetCount, singleFileName) { mutableStateOf(false) }

    val title = if (targetCount <= 1) {
        stringResource(R.string.feature_downloads_impl_delete_dialog_title_single)
    } else {
        stringResource(R.string.feature_downloads_impl_delete_dialog_title_multi, targetCount)
    }
    val body = if (targetCount <= 1) {
        stringResource(R.string.feature_downloads_impl_delete_dialog_body_single)
    } else {
        stringResource(R.string.feature_downloads_impl_delete_dialog_body_multi)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = MaterialShapes.Bun.toShape(),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(OopsIcons.Delete),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
        title = { Text(text = title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Card(
                    onClick = { deleteFromDevice = !deleteFromDevice },
                    shape = MaterialTheme.shapes.small,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = deleteFromDevice,
                            onCheckedChange = null,
                        )
                        Text(
                            text = stringResource(R.string.feature_downloads_impl_delete_from_device),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDelete(deleteFromDevice) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(text = stringResource(R.string.feature_downloads_impl_delete))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.feature_downloads_impl_cancel))
            }
        },
    )
}

@Composable
internal fun RenameDownloadDialog(
    initialFileName: String,
    onConfirmRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var fileName by rememberSaveable(initialFileName) { mutableStateOf(initialFileName) }
    val trimmed = remember(fileName) { fileName.trim() }
    val isInvalid = trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\')

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.feature_downloads_impl_rename_dialog_title)) },
        text = {
            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text(text = stringResource(R.string.feature_downloads_impl_rename_dialog_label)) },
                isError = isInvalid,
                supportingText = if (isInvalid) {
                    { Text(text = stringResource(R.string.feature_downloads_impl_rename_invalid)) }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRename(trimmed) },
                enabled = !isInvalid,
            ) {
                Text(text = stringResource(R.string.feature_downloads_impl_rename_action))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.feature_downloads_impl_cancel))
            }
        },
    )
}

@Composable
internal fun DownloadLocationDialog(
    fileName: String,
    locationDescription: String?,
    canOpenFolder: Boolean,
    onOpenFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.feature_downloads_impl_location_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = locationDescription
                        ?: stringResource(R.string.feature_downloads_impl_location_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            if (canOpenFolder) {
                Button(onClick = onOpenFolder) {
                    Text(text = stringResource(R.string.feature_downloads_impl_location_open_folder))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.feature_downloads_impl_location_close))
                }
            }
        },
        dismissButton = if (canOpenFolder) {
            {
                OutlinedButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.feature_downloads_impl_location_close))
                }
            }
        } else {
            null
        },
    )
}

@ThemePreviews
@Composable
private fun DeleteDownloadsDialogPreview() {
    OopsTheme {
        DeleteDownloadsDialog(
            targetCount = 2,
            singleFileName = null,
            onConfirmDelete = {},
            onDismiss = {},
        )
    }
}

@ThemePreviews
@Composable
private fun DeleteDownloadsDialogSinglePreview() {
    OopsTheme {
        DeleteDownloadsDialog(
            targetCount = 1,
            singleFileName = "Q4-Product-Roadmap.pdf",
            onConfirmDelete = {},
            onDismiss = {},
        )
    }
}

@ThemePreviews
@Composable
private fun RenameDownloadDialogPreview() {
    OopsTheme {
        RenameDownloadDialog(
            initialFileName = "Q4-Product-Roadmap.pdf",
            onConfirmRename = {},
            onDismiss = {},
        )
    }
}

@ThemePreviews
@Composable
private fun DownloadLocationDialogPreview() {
    OopsTheme {
        DownloadLocationDialog(
            fileName = "Q4-Product-Roadmap.pdf",
            locationDescription = "Downloads/Q4-Product-Roadmap.pdf",
            canOpenFolder = true,
            onOpenFolder = {},
            onDismiss = {},
        )
    }
}
