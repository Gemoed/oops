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
package com.common.lore.feature.extensions.impl.popup

import android.content.Context
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.ui.BrowserSurface
import com.common.lore.feature.extensions.impl.R
import com.common.lore.feature.extensions.impl.components.ExtensionSurfaceInteractionOverlay

@Composable
internal fun ExtensionPopupRoute(
    extensionId: String,
    title: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExtensionPopupViewModel = hiltViewModel(),
) {
    val canGoBack by viewModel.canGoBack.collectAsStateWithLifecycle()
    val interactionRequest by viewModel.interactionRequest.collectAsStateWithLifecycle()

    DisposableEffect(extensionId) {
        onDispose {
            viewModel.onClosePopup(extensionId)
        }
    }

    BackHandler {
        if (canGoBack) {
            viewModel.surfaceHost.goBack()
        } else {
            viewModel.onClosePopup(extensionId)
            onNavigateBack()
        }
    }

    ExtensionSurfaceInteractionOverlay(
        interactionRequest = interactionRequest,
        surfaceHost = viewModel.surfaceHost,
    )

    ExtensionPopupScreen(
        extensionId = extensionId,
        title = title,
        canGoBack = canGoBack,
        createSurfaceView = viewModel.surfaceHost::createView,
        attachPopupSession = viewModel.surfaceHost::attachPopupSession,
        releaseView = viewModel.surfaceHost::releaseView,
        onBackClick = {
            if (canGoBack) {
                viewModel.surfaceHost.goBack()
            } else {
                viewModel.onClosePopup(extensionId)
                onNavigateBack()
            }
        },
        onCloseClick = {
            viewModel.onClosePopup(extensionId)
            onNavigateBack()
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExtensionPopupScreen(
    extensionId: String,
    title: String,
    canGoBack: Boolean,
    createSurfaceView: (Context) -> View,
    attachPopupSession: (View, String) -> Unit,
    releaseView: (View) -> Unit,
    onBackClick: () -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 8.dp, end = 4.dp)) {
                        FilledTonalIconButton(onClick = onBackClick) {
                            Icon(
                                painter = painterResource(
                                    if (canGoBack) LoreIcons.ChevronLeft else LoreIcons.Cross,
                                ),
                                contentDescription = stringResource(
                                    if (canGoBack) {
                                        R.string.feature_extensions_impl_navigate_back
                                    } else {
                                        R.string.feature_extensions_impl_close
                                    },
                                ),
                            )
                        }
                    }
                },
                actions = {
                    if (canGoBack) {
                        Box(modifier = Modifier.padding(end = 8.dp)) {
                            FilledTonalIconButton(onClick = onCloseClick) {
                                Icon(
                                    painter = painterResource(LoreIcons.Cross),
                                    contentDescription = stringResource(R.string.feature_extensions_impl_close),
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        BrowserSurface(
            selectedTabId = "popup:$extensionId",
            hasPaintedFirstFrame = true,
            createSurfaceView = createSurfaceView,
            applyFirstPaintCover = { _, _ -> },
            attachView = { view, _ -> attachPopupSession(view, extensionId) },
            releaseView = releaseView,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .windowInsetsPadding(WindowInsets.navigationBars),
        )
    }
}
