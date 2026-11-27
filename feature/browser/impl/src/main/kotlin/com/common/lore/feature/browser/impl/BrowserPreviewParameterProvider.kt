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

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.model.browser.BrowserError
import com.common.lore.core.model.browser.BrowserErrorType
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.SitePermissionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

internal object PreviewBrowserController : BrowserController {
    override val sessionState: StateFlow<BrowserSessionState> =
        MutableStateFlow(BrowserSessionState())
    override val tabsState: StateFlow<BrowserTabsSnapshot> =
        MutableStateFlow(BrowserTabsSnapshot())
    override val persistedSnapshot: Flow<List<PersistedTab>> = emptyFlow()
    override val interactionRequest: StateFlow<BrowserInteractionRequest?> =
        MutableStateFlow(null)
    override val externalUriEvents: Flow<BrowserExternalUriEvent> = emptyFlow()
    override val userMessages: Flow<String> = emptyFlow()

    override fun loadUrl(url: String) = Unit
    override fun reload() = Unit
    override fun stopLoading() = Unit
    override fun goBack() = Unit
    override fun goForward() = Unit
    override fun exitFullscreen() = Unit
    override suspend fun processBackPressed(): Boolean = false
    override fun openNewTab(url: String?, parentTabId: String?, select: Boolean): String = "preview-tab"
    override fun selectTab(tabId: String) = Unit
    override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean = false
    override fun closeTabs(tabIds: Set<String>): Int = 0
    override fun undoCloseTabs(): Boolean = false
    override fun purgeExpiredTabs(tabIds: Set<String>) = Unit
    override fun trimMemory(level: Int) = Unit
    override fun flushActiveSessionState() = Unit
    override fun captureActiveThumbnail() = Unit
    override fun restorePersistedSnapshot(tabs: List<PersistedTab>) = Unit
    override fun currentPersistedSnapshot(): List<PersistedTab> = emptyList()
    override fun dismissScriptPrompt(requestId: String) = Unit
    override fun confirmScriptDialog(requestId: String, accepted: Boolean) = Unit
    override fun submitScriptPrompt(requestId: String, value: String?) = Unit
    override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = Unit
    override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = Unit
    override fun resolveSitePermission(requestId: String, allow: Boolean) = Unit
    override fun resolveDownload(requestId: String, confirmed: Boolean) = Unit
}

internal object BrowserPreviewData {
    val emptyStartState = BrowserUiState.Active(
        session = BrowserSessionState(),
        addressBarInput = "",
        isAddressBarEditing = false,
        activeInteraction = null,
        isEmptyStart = true,
    )

    val loadingState = BrowserUiState.Active(
        session = BrowserSessionState(
            currentUrl = "https://developer.android.com/compose",
            title = "Jetpack Compose",
            isLoading = true,
            progress = 48,
            canGoBack = true,
            canGoForward = false,
            isSecure = true,
        ),
        addressBarInput = "https://developer.android.com/compose",
        isAddressBarEditing = false,
        activeInteraction = null,
        isEmptyStart = false,
    )

    val loadedState = BrowserUiState.Active(
        session = BrowserSessionState(
            currentUrl = "https://example.org",
            title = "Example Domain",
            isLoading = false,
            progress = 100,
            canGoBack = true,
            canGoForward = true,
            isSecure = true,
        ),
        addressBarInput = "https://example.org",
        isAddressBarEditing = false,
        activeInteraction = null,
        isEmptyStart = false,
    )

    val sampleError = BrowserError(
        failingUrl = "https://example.org",
        type = BrowserErrorType.OFFLINE,
        detail = "The device appears to be offline.",
    )

    val errorState = BrowserUiState.Active(
        session = BrowserSessionState(
            currentUrl = "https://example.org",
            isLoading = false,
            canGoBack = true,
            error = sampleError,
        ),
        addressBarInput = "https://example.org",
        isAddressBarEditing = false,
        activeInteraction = null,
        isEmptyStart = false,
    )

    val interactionRequests: List<BrowserInteractionRequest> = listOf(
        BrowserInteractionRequest.ScriptAlert(
            requestId = "preview-alert",
            title = "example.org says",
            message = "Changes saved successfully.",
        ),
        BrowserInteractionRequest.ScriptConfirm(
            requestId = "preview-confirm",
            title = "Confirm action",
            message = "Leave this page and discard unsaved edits?",
        ),
        BrowserInteractionRequest.ScriptPrompt(
            requestId = "preview-prompt",
            title = "Enter nickname",
            message = "Choose a display name for this session:",
            defaultValue = "Reader",
        ),
        BrowserInteractionRequest.SitePermission(
            requestId = "preview-permission",
            origin = "https://maps.example.org",
            permissions = setOf(SitePermissionType.LOCATION),
        ),
        BrowserInteractionRequest.DownloadConfirmation(
            requestId = "preview-download",
            fileName = "architecture-guide.pdf",
            url = "https://example.org/files/architecture-guide.pdf",
            mimeType = "application/pdf",
            contentLengthBytes = 2_450_000L,
        ),
    )
}

internal class BrowserUiStatePreviewParameterProvider : PreviewParameterProvider<BrowserUiState> {
    override val values: Sequence<BrowserUiState> = sequenceOf(
        BrowserPreviewData.emptyStartState,
        BrowserPreviewData.loadingState,
        BrowserPreviewData.loadedState,
        BrowserPreviewData.errorState,
    )
}

internal class BrowserInteractionPreviewParameterProvider : PreviewParameterProvider<BrowserInteractionRequest> {
    override val values: Sequence<BrowserInteractionRequest> =
        BrowserPreviewData.interactionRequests.asSequence()
}
