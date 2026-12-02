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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.common.lore.core.navigation.Navigator
import com.common.lore.feature.browser.api.navigateToBrowser
import com.common.lore.feature.extensions.api.ExtensionOptionsNavKey
import com.common.lore.feature.extensions.api.ExtensionPopupNavKey
import com.common.lore.feature.extensions.api.ExtensionsDestinationNavKey
import com.common.lore.feature.extensions.api.navigateToExtensionOptions
import com.common.lore.feature.extensions.api.navigateToExtensionPopup
import com.common.lore.feature.extensions.api.navigateToInstalledExtension

@Composable
fun ExtensionOverlayHost(
    navigator: Navigator,
    currentKey: NavKey,
    onDismissSearchSheet: () -> Unit,
    viewModel: ExtensionHostViewModel = hiltViewModel(),
) {
    val activePromptRequest by viewModel.activePromptRequest.collectAsStateWithLifecycle()
    val activePopupSession by viewModel.activePopupSession.collectAsStateWithLifecycle()
    val activeOptionsPageRequest by viewModel.activeOptionsPageRequest.collectAsStateWithLifecycle()
    val processState by viewModel.processState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val openUrlInNewTab: (String) -> Unit = { url ->
        onDismissSearchSheet()
        viewModel.openUrlInNewTab(url)
        navigator.navigateToBrowser()
    }

    LaunchedEffect(currentKey) {
        viewModel.setOptionsPageSuppression(currentKey is ExtensionsDestinationNavKey)
    }

    LaunchedEffect(activePopupSession) {
        val popup = activePopupSession
        if (popup != null) {
            if (currentKey != ExtensionPopupNavKey(popup.extensionId, popup.title)) {
                navigator.navigateToExtensionPopup(popup.extensionId, popup.title)
            }
        } else if (currentKey is ExtensionPopupNavKey) {
            navigator.goBack()
        }
    }

    LaunchedEffect(activeOptionsPageRequest, currentKey) {
        val req = activeOptionsPageRequest ?: return@LaunchedEffect
        viewModel.consumeOptionsPageRequest(req.instanceId)
        if (currentKey is ExtensionsDestinationNavKey) {
            // Suppress programmatic options page opens while already inside extension management screens.
            return@LaunchedEffect
        }
        if (req.openInTab) {
            openUrlInNewTab(req.url)
        } else {
            val targetKey = ExtensionOptionsNavKey(
                extensionId = req.extensionId,
                title = req.title,
                optionsPageUrl = req.url,
            )
            if (currentKey != targetKey) {
                navigator.navigateToExtensionOptions(
                    extensionId = req.extensionId,
                    title = req.title,
                    optionsPageUrl = req.url,
                )
            }
        }
    }

    LaunchedEffect(processState) {
        if (processState.isProcessDisabled && processState.shouldShowCrashPrompt) {
            val isForeground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (!isForeground) {
                kotlin.system.exitProcess(0)
            }
        }
    }

    if (processState.isProcessDisabled && processState.shouldShowCrashPrompt) {
        val isForeground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (isForeground) {
            ExtensionProcessCrashDialog(
                onRetry = viewModel::retryExtensionProcessSpawning,
                onContinueDisabled = viewModel::continueWithExtensionsDisabled,
            )
        }
    }

    ExtensionPromptDialogs(
        promptRequest = activePromptRequest,
        onCancelDownload = viewModel::cancelActiveInstall,
        onResolveInstall = viewModel::resolveInstallPermissions,
        onResolveOptional = viewModel::resolveOptionalPermissions,
        onResolveUpdate = viewModel::resolvePendingUpdate,
        onDismissPrompt = viewModel::dismissPrompt,
        onOpenInstalledSettings = { extensionId ->
            navigator.navigateToInstalledExtension(extensionId)
        },
        onOpenUrlInNewTab = openUrlInNewTab,
    )
}
