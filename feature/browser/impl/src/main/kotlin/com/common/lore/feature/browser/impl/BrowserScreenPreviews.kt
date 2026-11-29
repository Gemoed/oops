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
package com.common.lore.feature.browser.impl

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.DevicePreviews

@DevicePreviews
@Composable
private fun BrowserScreenPreview(
    @PreviewParameter(BrowserUiStatePreviewParameterProvider::class)
    uiState: BrowserUiState,
) {
    LoreTheme {
        LoreBackground {
            BrowserScreenPreviewContent(uiState = uiState)
        }
    }
}

@ThemePreviews
@Composable
private fun BrowserScreenThemePreview() {
    LoreTheme {
        LoreBackground {
            BrowserScreenPreviewContent(uiState = BrowserPreviewData.emptyStartState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserScreenPreviewContent(uiState: BrowserUiState) {
    BrowserScreen(
        controller = PreviewBrowserController,
        uiState = uiState,
        onOpenTabs = {},
        onOpenNewTabSearch = {},
        onDismissSearchSheet = {},
        onSearchQueryChanged = {},
        onClearSearchQuery = {},
        onToggleSearchPrivateMode = {},
        onSubmitSearchInput = {},
        onOpenHistoryItemFromSheet = {},
        onDeleteHistoryItemFromSheet = {},
        onOpenBookmarkFromSheet = {},
        onOpenPageOptions = {},
        onDismissPageOptions = {},
        onEditCurrentUrl = {},
        onToggleDesktopMode = {},
        onToggleBookmark = {},
        onStartFindInPage = {},
        onFindInPageQueryChanged = {},
        onFindNextInPage = {},
        onClearFindInPage = {},
        onShareLink = {},
        onCopyLink = {},
        onNewPrivateTab = {},
        onOpenHistory = {},
        onOpenBookmarks = {},
        onOpenSettings = {},
        onGoBack = {},
        onGoForward = {},
        onReloadOrStop = {},
        onRetryLoad = {},
        onExitFullscreen = {},
        onProcessBackPressed = { false },
        onDismissActiveInteraction = {},
        onDismissScriptAlert = {},
        onConfirmScriptDialog = { _, _ -> },
        onSubmitScriptPrompt = { _, _ -> },
        onResolveFileUpload = { _, _ -> },
        onResolveOsPermission = { _, _ -> },
        onResolveSitePermission = { _, _ -> },
        onResolveDownload = { _, _ -> },
    )
}
