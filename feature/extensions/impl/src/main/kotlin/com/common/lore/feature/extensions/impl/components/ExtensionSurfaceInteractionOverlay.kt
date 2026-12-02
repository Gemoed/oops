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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.common.lore.core.browser.ExtensionSurfaceHost
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.feature.extensions.impl.R

/**
 * Handles in-page script alerts, confirms, prompts, file uploads, OS/site permissions, and
 * downloads for embedded extension options and popup [BrowserSurface] views.
 */
@Composable
internal fun ExtensionSurfaceInteractionOverlay(
    interactionRequest: BrowserInteractionRequest?,
    surfaceHost: ExtensionSurfaceHost,
) {
    val singleFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val req = interactionRequest as? BrowserInteractionRequest.FileUpload ?: return@rememberLauncherForActivityResult
        surfaceHost.resolveFileUpload(req.requestId, uri?.let { listOf(it.toString()) }.orEmpty())
    }

    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        val req = interactionRequest as? BrowserInteractionRequest.FileUpload ?: return@rememberLauncherForActivityResult
        surfaceHost.resolveFileUpload(req.requestId, uris.map { it.toString() })
    }

    val osPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val req = interactionRequest as? BrowserInteractionRequest.OsPermission ?: return@rememberLauncherForActivityResult
        surfaceHost.resolveOsPermission(req.requestId, grants)
    }

    LaunchedEffect(interactionRequest) {
        when (interactionRequest) {
            is BrowserInteractionRequest.FileUpload -> {
                val mimes = interactionRequest.mimeTypes.ifEmpty { listOf("*/*") }.toTypedArray()
                if (interactionRequest.allowMultiple) {
                    multiFilePicker.launch(mimes)
                } else {
                    singleFilePicker.launch(mimes)
                }
            }

            is BrowserInteractionRequest.OsPermission -> {
                osPermissionLauncher.launch(interactionRequest.androidPermissions.toTypedArray())
            }

            else -> Unit
        }
    }

    when (interactionRequest) {
        is BrowserInteractionRequest.ScriptAlert -> {
            AlertDialog(
                onDismissRequest = { surfaceHost.dismissScriptPrompt(interactionRequest.requestId) },
                title = interactionRequest.title.takeIf { it.isNotBlank() }?.let { { Text(it) } },
                text = { Text(interactionRequest.message) },
                confirmButton = {
                    TextButton(onClick = { surfaceHost.dismissScriptPrompt(interactionRequest.requestId) }) {
                        Text(stringResource(R.string.feature_extensions_impl_ok))
                    }
                },
            )
        }

        is BrowserInteractionRequest.ScriptConfirm -> {
            AlertDialog(
                onDismissRequest = { surfaceHost.confirmScriptDialog(interactionRequest.requestId, false) },
                title = interactionRequest.title.takeIf { it.isNotBlank() }?.let { { Text(it) } },
                text = { Text(interactionRequest.message) },
                confirmButton = {
                    TextButton(onClick = { surfaceHost.confirmScriptDialog(interactionRequest.requestId, true) }) {
                        Text(stringResource(R.string.feature_extensions_impl_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { surfaceHost.confirmScriptDialog(interactionRequest.requestId, false) }) {
                        Text(stringResource(R.string.feature_extensions_impl_cancel))
                    }
                },
            )
        }

        is BrowserInteractionRequest.ScriptPrompt -> {
            var input by remember(interactionRequest.requestId) {
                mutableStateOf(interactionRequest.defaultValue)
            }
            AlertDialog(
                onDismissRequest = { surfaceHost.submitScriptPrompt(interactionRequest.requestId, null) },
                title = interactionRequest.title.takeIf { it.isNotBlank() }?.let { { Text(it) } },
                text = {
                    Column {
                        if (interactionRequest.message.isNotBlank()) {
                            Text(
                                text = interactionRequest.message,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { surfaceHost.submitScriptPrompt(interactionRequest.requestId, input) }) {
                        Text(stringResource(R.string.feature_extensions_impl_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { surfaceHost.submitScriptPrompt(interactionRequest.requestId, null) }) {
                        Text(stringResource(R.string.feature_extensions_impl_cancel))
                    }
                },
            )
        }

        is BrowserInteractionRequest.SitePermission -> {
            AlertDialog(
                onDismissRequest = { surfaceHost.resolveSitePermission(interactionRequest.requestId, false) },
                title = { Text(interactionRequest.origin) },
                text = { Text(interactionRequest.permissions.joinToString()) },
                confirmButton = {
                    TextButton(onClick = { surfaceHost.resolveSitePermission(interactionRequest.requestId, true) }) {
                        Text(stringResource(R.string.feature_extensions_impl_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { surfaceHost.resolveSitePermission(interactionRequest.requestId, false) }) {
                        Text(stringResource(R.string.feature_extensions_impl_cancel))
                    }
                },
            )
        }

        is BrowserInteractionRequest.DownloadConfirmation -> {
            AlertDialog(
                onDismissRequest = { surfaceHost.resolveDownload(interactionRequest.requestId, false) },
                title = { Text(interactionRequest.fileName) },
                text = { Text(interactionRequest.url) },
                confirmButton = {
                    TextButton(onClick = { surfaceHost.resolveDownload(interactionRequest.requestId, true) }) {
                        Text(stringResource(R.string.feature_extensions_impl_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { surfaceHost.resolveDownload(interactionRequest.requestId, false) }) {
                        Text(stringResource(R.string.feature_extensions_impl_cancel))
                    }
                },
            )
        }

        is BrowserInteractionRequest.FileUpload,
        is BrowserInteractionRequest.OsPermission,
        null,
        -> Unit
    }
}
