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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ActiveTabProgressState
import kotlinx.coroutines.flow.StateFlow
import com.common.oops.core.ui.search.BrowserLoadingBar as CoreBrowserLoadingBar

/**
 * Animated loading progress indicator displayed on top of [BrowserBottomBar] while a page loads.
 */
@Composable
internal fun BrowserLoadingBar(
    progressStateFlow: StateFlow<ActiveTabProgressState>?,
    isPrivate: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    CoreBrowserLoadingBar(
        progressStateFlow = progressStateFlow,
        isPrivate = isPrivate,
        enabled = enabled,
        modifier = modifier,
    )
}

/**
 * Animated loading progress indicator displayed on top of [BrowserBottomBar] while a page loads.
 */
@Composable
internal fun BrowserLoadingBar(
    isLoading: Boolean,
    progress: Int,
    isPrivate: Boolean = false,
    modifier: Modifier = Modifier,
) {
    CoreBrowserLoadingBar(
        isLoading = isLoading,
        progress = progress,
        isPrivate = isPrivate,
        modifier = modifier,
    )
}

@ThemePreviews
@Composable
private fun BrowserLoadingBarPreview() {
    OopsTheme {
        BrowserLoadingBar(
            isLoading = true,
            progress = 55,
            isPrivate = false,
        )
    }
}

@ThemePreviews
@Composable
private fun BrowserLoadingBarPrivatePreview() {
    OopsTheme {
        BrowserLoadingBar(
            isLoading = true,
            progress = 0,
            isPrivate = true,
        )
    }
}
