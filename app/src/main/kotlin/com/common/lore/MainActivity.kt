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
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        val hasColdStartExternalViewIntent = savedInstanceState == null &&
            ExternalIntentHandler.extractSanitizedWebUrl(intent) != null
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        val initialUiState = viewModel.uiState.value
        val initialSystemDark = resources.configuration.isSystemInDarkTheme()
        var themeSettings by mutableStateOf(
            ThemeSettings(
                darkTheme = initialUiState.shouldUseDarkTheme(initialSystemDark),
                androidTheme = initialUiState.shouldUseAndroidTheme,
                disableDynamicTheming = initialUiState.shouldDisableDynamicTheming,
            ),
        )

        lifecycleScope.launch {
            combine(
                kotlinx.coroutines.flow.flowOf(initialSystemDark),
                viewModel.uiState,
            ) { systemDark, uiState ->
                ThemeSettings(
                    darkTheme = uiState.shouldUseDarkTheme(systemDark),
                    androidTheme = uiState.shouldUseAndroidTheme,
                    disableDynamicTheming = uiState.shouldDisableDynamicTheming,
                )
            }
                .onEach { themeSettings = it }
                .map { it.darkTheme }
                .distinctUntilChanged()
                .collect { darkTheme ->
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(
                            lightScrim = Color.TRANSPARENT,
                            darkScrim = Color.TRANSPARENT,
                        ) { darkTheme },
                        navigationBarStyle = SystemBarStyle.auto(
                            lightScrim = lightScrim,
                            darkScrim = darkScrim,
                        ) { darkTheme },
                    )
                }
        }

        splashScreen.setKeepOnScreenCondition {
            viewModel.uiState.value.shouldKeepSplashScreen()
        }

        window.decorView.post {
            visualCompletenessQueue.attachVisualCompletenessReady()
        }

        setContent {
            val appState = rememberLoreAppState(networkMonitor = networkMonitor)
            val mainUiState by viewModel.uiState.collectAsStateWithLifecycle()
            val startupUserData = (mainUiState as? MainActivityUiState.Success)?.userData

            LoreTheme(
                darkTheme = themeSettings.darkTheme,
                androidTheme = themeSettings.androidTheme,
                disableDynamicTheming = themeSettings.disableDynamicTheming,
            ) {
                LoreApp(
                    appState = appState,
                    externalLinkOpenedEvents = externalLinkOpenedEvents,
                    startupUserData = startupUserData,
                    hasExternalViewIntentOnLaunch = hasColdStartExternalViewIntent,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        tabSessionSynchronizer.onAppBackgrounded()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (ExternalIntentHandler.extractSanitizedWebUrl(intent) == null) return
        lifecycleScope.launch {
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
}

private fun Configuration.isSystemInDarkTheme(): Boolean = (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

private data class ThemeSettings(
    val darkTheme: Boolean,
    val androidTheme: Boolean,
    val disableDynamicTheming: Boolean,
)

private val lightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val darkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
