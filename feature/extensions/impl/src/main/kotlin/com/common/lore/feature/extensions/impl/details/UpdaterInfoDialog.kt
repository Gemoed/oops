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
package com.common.lore.feature.extensions.impl.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.ExtensionUpdateAttempt
import com.common.lore.core.model.data.ExtensionUpdateStatus
import com.common.lore.feature.extensions.impl.R
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun UpdaterInfoDialog(
    attempt: ExtensionUpdateAttempt?,
    onDismiss: () -> Unit,
) {
    val statusText = when (attempt?.status) {
        ExtensionUpdateStatus.SUCCESSFULLY_UPDATED ->
            stringResource(R.string.feature_extensions_impl_updater_status_updated)

        ExtensionUpdateStatus.NO_UPDATE_AVAILABLE ->
            stringResource(R.string.feature_extensions_impl_updater_status_no_update)

        ExtensionUpdateStatus.ERROR ->
            stringResource(R.string.feature_extensions_impl_updater_status_error)

        ExtensionUpdateStatus.NOT_INSTALLED,
        null,
        -> stringResource(R.string.feature_extensions_impl_updater_status_not_installed)
    }

    val formattedTime = attempt?.attemptEpochMs?.let { epoch ->
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
            .format(Date(epoch))
    } ?: "-"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.feature_extensions_impl_updater_info_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.feature_extensions_impl_updater_last_attempt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = stringResource(R.string.feature_extensions_impl_updater_status),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                attempt?.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.feature_extensions_impl_ok))
            }
        },
    )
}

@ThemePreviews
@Composable
private fun UpdaterInfoDialogPreview() {
    LoreTheme {
        UpdaterInfoDialog(
            attempt = ExtensionUpdateAttempt(
                extensionId = "uBlock0@raymondhill.net",
                attemptEpochMs = 1_764_640_000_000L,
                status = ExtensionUpdateStatus.SUCCESSFULLY_UPDATED,
            ),
            onDismiss = {},
        )
    }
}
