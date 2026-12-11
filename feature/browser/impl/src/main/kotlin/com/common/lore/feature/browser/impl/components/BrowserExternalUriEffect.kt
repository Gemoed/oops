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

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.data.OpenLinksInAppsMode
import com.common.lore.feature.browser.impl.ExternalAppLinkHandler
import com.common.lore.feature.browser.impl.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
internal fun BrowserExternalUriEffect(
    externalUriEvents: Flow<BrowserExternalUriEvent>,
    openLinksInAppsMode: () -> OpenLinksInAppsMode,
    onShowSnackbar: suspend (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val noExternalAppMessage = stringResource(R.string.feature_browser_impl_no_external_app)
    val openLinksDisabledMessage = stringResource(R.string.feature_browser_impl_open_links_disabled)
    var pendingExternalUri by remember { mutableStateOf<Pair<String, String?>?>(null) }

    LaunchedEffect(externalUriEvents) {
        externalUriEvents.collect { event ->
            val configuredMode = openLinksInAppsMode()
            val effectiveMode = if (
                configuredMode == OpenLinksInAppsMode.ALWAYS &&
                (event.isPrivate || !event.hasUserGesture)
            ) {
                OpenLinksInAppsMode.ASK_BEFORE_OPENING
            } else {
                configuredMode
            }
            when (effectiveMode) {
                OpenLinksInAppsMode.NEVER -> onShowSnackbar(openLinksDisabledMessage)

                OpenLinksInAppsMode.ALWAYS -> {
                    if (!ExternalAppLinkHandler.launchExternalApp(context, event.uri)) {
                        onShowSnackbar(noExternalAppMessage)
                    }
                }

                OpenLinksInAppsMode.ASK_BEFORE_OPENING -> {
                    val appLabel = ExternalAppLinkHandler.resolveTargetAppLabel(context, event.uri)
                    pendingExternalUri = event.uri to appLabel
                }
            }
        }
    }

    pendingExternalUri?.let { (uri, appLabel) ->
        OpenExternalAppConfirmDialog(
            uri = uri,
            appLabel = appLabel,
            onConfirm = {
                pendingExternalUri = null
                if (!ExternalAppLinkHandler.launchExternalApp(context, uri)) {
                    scope.launch { onShowSnackbar(noExternalAppMessage) }
                }
            },
            onDismiss = { pendingExternalUri = null },
        )
    }
}

@Composable
internal fun OpenExternalAppConfirmDialog(
    uri: String,
    appLabel: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.feature_browser_impl_open_in_app_title)) },
        text = {
            Text(
                text = if (appLabel != null) {
                    stringResource(R.string.feature_browser_impl_open_in_app_body, uri, appLabel)
                } else {
                    stringResource(R.string.feature_browser_impl_open_in_app_body_generic)
                },
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.feature_browser_impl_open_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.feature_browser_impl_cancel))
            }
        },
    )
}

@ThemePreviews
@Composable
private fun OpenExternalAppConfirmDialogPreview() {
    LoreTheme {
        OpenExternalAppConfirmDialog(
            uri = "https://maps.example.com/place",
            appLabel = "Maps",
            onConfirm = {},
            onDismiss = {},
        )
    }
}
