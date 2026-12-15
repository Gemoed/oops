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
package com.common.oops.feature.browser.impl.components

import android.Manifest
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.ui.findActivityOrNull
import kotlinx.coroutines.launch

@Composable
internal fun BrowserPlatformEffects(
    isFullscreen: Boolean,
    isSearchSheetOpen: Boolean,
    isPageOptionsOpen: Boolean,
    isFindInPageActive: Boolean,
    canGoBack: Boolean,
    activeInteraction: BrowserInteractionRequest?,
    onDismissSearchSheet: () -> Unit,
    onDismissPageOptions: () -> Unit,
    onClearFindInPage: () -> Unit,
    onExitFullscreen: () -> Unit,
    onGoBack: () -> Unit,
    onProcessBackPressed: suspend () -> Boolean,
    onDismissActiveInteraction: () -> Unit,
    onResolveFileUpload: (String, List<String>) -> Unit,
    onResolveOsPermission: (String, Map<String, Boolean>) -> Unit,
    onResolveDownload: (String, Boolean) -> Unit,
    onRegisterDownloadHandler: ((String) -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()

    FullscreenSystemBarsEffect(isFullscreen = isFullscreen)

    var pendingFileRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingOsPermissionRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingStorageDownloadRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingNotificationDownloadRequestId by rememberSaveable { mutableStateOf<String?>(null) }

    val singleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val requestId = pendingFileRequestId ?: return@rememberLauncherForActivityResult
        pendingFileRequestId = null
        onResolveFileUpload(requestId, listOfNotNull(uri?.toString()))
    }

    val multiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        val requestId = pendingFileRequestId ?: return@rememberLauncherForActivityResult
        pendingFileRequestId = null
        onResolveFileUpload(requestId, uris.map { it.toString() })
    }

    val osPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val requestId = pendingOsPermissionRequestId ?: return@rememberLauncherForActivityResult
        pendingOsPermissionRequestId = null
        onResolveOsPermission(requestId, grants)
    }

    val legacyDownloadStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val requestId = pendingStorageDownloadRequestId ?: return@rememberLauncherForActivityResult
        pendingStorageDownloadRequestId = null
        onResolveDownload(requestId, granted)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        val requestId = pendingNotificationDownloadRequestId ?: return@rememberLauncherForActivityResult
        pendingNotificationDownloadRequestId = null
        onResolveDownload(requestId, true)
    }

    LaunchedEffect(Unit) {
        onRegisterDownloadHandler { requestId ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pendingNotificationDownloadRequestId = requestId
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                pendingStorageDownloadRequestId = requestId
                legacyDownloadStorageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    LaunchedEffect(activeInteraction) {
        when (activeInteraction) {
            is BrowserInteractionRequest.FileUpload -> {
                if (pendingFileRequestId != activeInteraction.requestId) {
                    pendingFileRequestId = activeInteraction.requestId
                    val mimeTypes = normalizeAcceptMimeTypes(activeInteraction.mimeTypes)
                    if (activeInteraction.allowMultiple) {
                        multiFileLauncher.launch(mimeTypes)
                    } else {
                        singleFileLauncher.launch(mimeTypes)
                    }
                }
            }

            is BrowserInteractionRequest.OsPermission -> {
                if (pendingOsPermissionRequestId != activeInteraction.requestId) {
                    pendingOsPermissionRequestId = activeInteraction.requestId
                    osPermissionLauncher.launch(activeInteraction.androidPermissions.toTypedArray())
                }
            }

            else -> Unit
        }
    }

    val handleBack = activeInteraction != null ||
        isSearchSheetOpen ||
        isPageOptionsOpen ||
        isFindInPageActive ||
        isFullscreen ||
        canGoBack
    val browserBackState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = browserBackState,
        isBackEnabled = handleBack,
        onBackCompleted = {
            when {
                activeInteraction != null -> onDismissActiveInteraction()

                isSearchSheetOpen -> onDismissSearchSheet()

                isPageOptionsOpen -> onDismissPageOptions()

                isFindInPageActive -> onClearFindInPage()

                isFullscreen -> onExitFullscreen()

                else -> {
                    scope.launch {
                        val consumed = onProcessBackPressed()
                        if (!consumed && canGoBack) {
                            onGoBack()
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun FullscreenSystemBarsEffect(isFullscreen: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(isFullscreen, view) {
        val window = context.findActivityOrNull()?.window
        if (window == null || !isFullscreen) {
            onDispose {}
        } else {
            val insetsController = WindowCompat.getInsetsController(window, view)
            val originalCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes.layoutInDisplayCutoutMode.also {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            } else {
                0
            }

            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())

            onDispose {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode = originalCutoutMode
                    }
                }
            }
        }
    }
}
