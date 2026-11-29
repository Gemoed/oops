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

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.view.WindowManager
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.common.lore.core.model.browser.BrowserInteractionRequest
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

    var pendingFileRequestId by remember { mutableStateOf<String?>(null) }
    var pendingOsPermissionRequestId by remember { mutableStateOf<String?>(null) }
    var pendingStorageDownloadRequestId by remember { mutableStateOf<String?>(null) }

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

    LaunchedEffect(Unit) {
        onRegisterDownloadHandler { requestId ->
            pendingStorageDownloadRequestId = requestId
            legacyDownloadStorageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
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
    BackHandler(enabled = handleBack) {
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
    }
}

@Composable
private fun FullscreenSystemBarsEffect(isFullscreen: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(isFullscreen, view) {
        val window = context.findActivity()?.window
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun sharePageLink(context: Context, title: String, url: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        if (title.isNotBlank()) {
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        putExtra(Intent.EXTRA_TEXT, url)
    }
    val chooser = Intent.createChooser(shareIntent, null).apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    runCatching { context.startActivity(chooser) }
}

internal fun copyTextToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("URL", text))
}

private fun normalizeAcceptMimeTypes(rawTypes: List<String>): Array<String> {
    if (rawTypes.isEmpty()) return arrayOf("*/*")
    val resolved = rawTypes.mapNotNull { entry ->
        val trimmed = entry.trim()
        when {
            trimmed.isEmpty() -> null

            '/' in trimmed -> trimmed

            trimmed.startsWith(".") ->
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(trimmed.removePrefix("."))

            else -> null
        }
    }
    return if (resolved.isEmpty()) arrayOf("*/*") else resolved.toTypedArray()
}
