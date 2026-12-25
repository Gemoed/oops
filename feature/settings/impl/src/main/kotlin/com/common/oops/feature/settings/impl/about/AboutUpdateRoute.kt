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
package com.common.oops.feature.settings.impl.about

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.model.update.UpdateState
import com.common.oops.feature.settings.api.AppLinksConfig
import kotlinx.coroutines.delay

private const val DOWNLOAD_PROGRESS_POLL_MS = 1_000L

/**
 * Hilt-connected About route wiring the update state row, install-permission handoff, and
 * visible-only download progress polling.
 */
@Composable
internal fun AboutSettingsRouteWithUpdate(
    appLinksConfig: AppLinksConfig,
    onNavigateBack: () -> Unit,
    onOpenTermsAndPrivacy: (String) -> Unit,
    onOpenLicenses: () -> Unit,
    onShowSnackbar: suspend (String, String?) -> Boolean,
    modifier: Modifier = Modifier,
    launchEmailIntent: (Context, Intent) -> Unit = { context, intent ->
        context.startActivity(intent)
    },
    viewModel: AboutUpdateViewModel = hiltViewModel(),
) {
    val updateState by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isDownloading = updateState is UpdateState.Downloading

    LaunchedEffect(viewModel, isDownloading) {
        if (isDownloading) {
            while (true) {
                delay(DOWNLOAD_PROGRESS_POLL_MS)
                viewModel.refreshDownloadProgress()
                if (viewModel.state.value !is UpdateState.Downloading) break
            }
        }
    }

    AboutSettingsRoute(
        appLinksConfig = appLinksConfig,
        onNavigateBack = onNavigateBack,
        onOpenTermsAndPrivacy = onOpenTermsAndPrivacy,
        onOpenLicenses = onOpenLicenses,
        onShowSnackbar = onShowSnackbar,
        modifier = modifier,
        launchEmailIntent = launchEmailIntent,
        updateState = updateState,
        onUpdateRowClick = {
            if (updateState is UpdateState.NeedsPermission) {
                openUnknownSourcesSettings(context)
            } else {
                viewModel.onUpdateRowClick()
            }
        },
    )
}

private fun openUnknownSourcesSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
