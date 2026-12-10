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
package com.common.lore

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.browser.TabSessionSynchronizer
import com.common.lore.core.data.util.NetworkMonitor
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.ui.LoreApp
import com.common.lore.ui.rememberLoreAppState
import com.common.lore.util.ExternalIntentHandler
import com.common.lore.util.VisualCompletenessQueue
import com.common.lore.util.darkScrim
import com.common.lore.util.lightScrim
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    @Inject
    lateinit var tabSessionSynchronizer: TabSessionSynchronizer

    @Inject
    lateinit var browserController: BrowserController

    @Inject
    lateinit var visualCompletenessQueue: VisualCompletenessQueue

    private val viewModel: MainActivityViewModel by viewModels()
    private val externalLinkOpenedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    private val privateScreenshotAttemptEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    private var isPrivateSecurityActive = false
    private var isActivityStarted = false
    private var isScreenCaptureCallbackRegistered = false
    private val screenCaptureCallback: ScreenCaptureCallback? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ScreenCaptureCallback {
                privateScreenshotAttemptEvents.tryEmit(Unit)
            }
        } else {
            null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        val hasColdStartExternalViewIntent = savedInstanceState == null &&
            ExternalIntentHandler.extractSanitizedWebUrl(intent) != null
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        var uiState: MainActivityUiState by mutableStateOf(MainActivityUiState.Loading)

        lifecycleScope.launch {
            viewModel.uiState.collect { uiState = it }
        }
        lifecycleScope.launch {
            viewModel.isPrivateScreenshotBlockingActive.collect { shouldSecure ->
                isPrivateSecurityActive = shouldSecure
                updatePrivateScreenshotProtection()
            }
        }

        splashScreen.setKeepOnScreenCondition {
            uiState.shouldKeepSplashScreen()
        }

        window.decorView.post {
            visualCompletenessQueue.attachVisualCompletenessReady()
        }

        setContent {
            val appState = rememberLoreAppState(networkMonitor = networkMonitor)
            val isSystemDark = isSystemInDarkTheme()
            val darkTheme = uiState.shouldUseDarkTheme(isSystemDark)

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        lightScrim,
                        darkScrim,
                    ) { darkTheme },
                )
                onDispose {}
            }

            val startupUserData = (uiState as? MainActivityUiState.Success)?.userData
            val pendingExternalUrl by viewModel.pendingExternalUrl.collectAsStateWithLifecycle()

            LoreTheme(
                darkTheme = darkTheme,
                androidTheme = uiState.shouldUseAndroidTheme,
                disableDynamicTheming = uiState.shouldDisableDynamicTheming,
            ) {
                LoreApp(
                    appState = appState,
                    externalLinkOpenedEvents = externalLinkOpenedEvents,
                    privateScreenshotAttemptEvents = privateScreenshotAttemptEvents,
                    onPrivateSurfaceVisibilityChanged = viewModel::setPrivateSurfaceRouteVisible,
                    startupUserData = startupUserData,
                    hasExternalViewIntentOnLaunch = hasColdStartExternalViewIntent,
                    pendingExternalUrl = pendingExternalUrl,
                    onConsumePendingExternalUrl = viewModel::consumePendingExternalUrl,
                    onOpenPendingExternalUrl = { url -> openExternalUrlInNewTab(url) },
                    onOpenUrlInNewTab = { url ->
                        val tabsSnapshot = browserController.tabsState.value
                        val isPrivate = tabsSnapshot.tabs.firstOrNull { it.id == tabsSnapshot.selectedTabId }?.isPrivate ?: false
                        browserController.openNewTab(url = url, select = true, isPrivate = isPrivate)
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
        updatePrivateScreenshotProtection()
    }

    override fun onPause() {
        tabSessionSynchronizer.onAppPaused()
        super.onPause()
    }

    override fun onStop() {
        isActivityStarted = false
        updatePrivateScreenshotProtection()
        super.onStop()
        tabSessionSynchronizer.onAppBackgrounded()
    }

    private fun updatePrivateScreenshotProtection() {
        if (isPrivateSecurityActive) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val callback = screenCaptureCallback ?: return
            val shouldRegister = isPrivateSecurityActive && isActivityStarted
            if (shouldRegister && !isScreenCaptureCallbackRegistered) {
                registerScreenCaptureCallback(mainExecutor, callback)
                isScreenCaptureCallbackRegistered = true
            } else if (!shouldRegister && isScreenCaptureCallbackRegistered) {
                unregisterScreenCaptureCallback(callback)
                isScreenCaptureCallbackRegistered = false
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val url = ExternalIntentHandler.extractSanitizedWebUrl(intent) ?: return
        lifecycleScope.launch {
            val startupSuccess = viewModel.uiState.first { it is MainActivityUiState.Success } as MainActivityUiState.Success
            if (!startupSuccess.userData.hasCompletedOnboarding) {
                viewModel.setPendingExternalUrl(url)
                intent?.data = null
                return@launch
            }
            val handled = ExternalIntentHandler.handleViewIntent(
                intent = intent,
                tabSessionSynchronizer = tabSessionSynchronizer,
                browserController = browserController,
            )
            if (handled) {
                intent?.data = null
                externalLinkOpenedEvents.tryEmit(Unit)
            }
        }
    }

    private fun openExternalUrlInNewTab(url: String) {
        lifecycleScope.launch {
            tabSessionSynchronizer.ensureRestored()
            browserController.openNewTab(
                url = url,
                parentTabId = null,
                select = true,
                isPrivate = false,
            )
            externalLinkOpenedEvents.tryEmit(Unit)
        }
    }
}
