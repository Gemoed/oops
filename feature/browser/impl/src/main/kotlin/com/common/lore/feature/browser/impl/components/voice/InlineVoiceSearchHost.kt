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
package com.common.lore.feature.browser.impl.components.voice

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.feature.browser.impl.components.BrowserBottomBarHeight
import kotlinx.coroutines.flow.StateFlow

@Stable
internal class InlineVoiceSearchController(
    val status: VoiceSearchStatus,
    val hasPartialTranscript: Boolean,
    val rmsLevelFlow: StateFlow<Float>,
    val startVoiceSearch: () -> Unit,
    val stopVoiceSearch: () -> Unit,
    val cancelVoiceSearch: () -> Unit,
)

/**
 * Hosts [VoiceSearchCoordinator] at the browser bottom-bar level so tapping the microphone in
 * either `NewTabSearchBottomSheet` or `PageOptionsBottomSheet` collapses the active sheet and
 * renders the live waveform + active mic toggle directly inside `FloatingSearchPillSlot`.
 */
@Composable
internal fun rememberInlineVoiceSearchController(
    onRecognizedQuery: (String) -> Unit,
): InlineVoiceSearchController {
    val context = LocalContext.current
    val voiceCoordinator = remember(context) {
        VoiceSearchCoordinator(
            client = AndroidSpeechRecognizerClient(context.applicationContext),
            onRecognizedQuery = onRecognizedQuery,
        )
    }
    DisposableEffect(voiceCoordinator) {
        onDispose { voiceCoordinator.dispose() }
    }
    val voiceState by voiceCoordinator.uiState.collectAsStateWithLifecycle()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val activity = context.findFragmentActivity()
        val rationale = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
        voiceCoordinator.onPermissionResult(
            granted = granted,
            shouldShowRationale = rationale,
        )
    }

    val startVoiceSearch: () -> Unit = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        voiceCoordinator.requestStart(
            hasAudioPermission = hasPermission,
            requestPermission = {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
        )
    }

    BackHandler(enabled = voiceState.status != VoiceSearchStatus.IDLE) {
        voiceCoordinator.dismiss()
    }

    return InlineVoiceSearchController(
        status = voiceState.status,
        hasPartialTranscript = voiceState.partialTranscript.isNotBlank(),
        rmsLevelFlow = voiceCoordinator.rmsLevelFlow,
        startVoiceSearch = startVoiceSearch,
        stopVoiceSearch = voiceCoordinator::stopAndFinish,
        cancelVoiceSearch = voiceCoordinator::dismiss,
    )
}

@Composable
internal fun InlineVoiceSearchErrorOverlay(
    controller: InlineVoiceSearchController,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    AnimatedVisibility(
        visible = controller.status.isError,
        enter = fadeIn(tween(durationMillis = 160, easing = BrowserStandardEasing)) +
            expandVertically(tween(durationMillis = 180, easing = BrowserStandardEasing)),
        exit = fadeOut(tween(durationMillis = 120, easing = BrowserExitEasing)) +
            shrinkVertically(tween(durationMillis = 150, easing = BrowserExitEasing)),
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = BrowserBottomBarHeight + navBottomPadding + 8.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            VoiceSearchErrorBanner(
                status = controller.status,
                onRetry = controller.startVoiceSearch,
                onOpenSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                    context.startActivity(intent)
                },
                onDismiss = controller.cancelVoiceSearch,
            )
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
