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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.domain.ResolveNavigationInputUseCase
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.NavigationInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface BrowserUiState {
    data class Active(
        val session: BrowserSessionState = BrowserSessionState(),
        val addressBarInput: String = "",
        val isAddressBarEditing: Boolean = false,
        val activeInteraction: BrowserInteractionRequest? = null,
        val isEmptyStart: Boolean = true,
        val activeTabCount: Int = 0,
    ) : BrowserUiState
}

@HiltViewModel
class BrowserViewModel @Inject constructor(
    val controller: BrowserController,
    private val resolveNavigationInput: ResolveNavigationInputUseCase,
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
) : ViewModel() {

    private data class AddressEditState(
        val input: String = "",
        val isEditing: Boolean = false,
    )

    private val addressEditState = MutableStateFlow(AddressEditState())

    val externalUriEvents: Flow<BrowserExternalUriEvent> = controller.externalUriEvents
    val userMessages: Flow<String> = controller.userMessages

    val uiState: StateFlow<BrowserUiState> = combine(
        controller.sessionState,
        controller.tabsState,
        controller.interactionRequest,
        addressEditState,
    ) { session, tabsSnapshot, interaction, edit ->
        val partitioned = getPartitionedTabs(tabsSnapshot)
        val isEmptyStart = tabsSnapshot.selectedTabId == null ||
            (session.currentUrl.isBlank() && !session.isLoading && session.error == null)
        val displayInput = if (edit.isEditing) edit.input else session.currentUrl
        BrowserUiState.Active(
            session = session,
            addressBarInput = displayInput,
            isAddressBarEditing = edit.isEditing,
            activeInteraction = interaction,
            isEmptyStart = isEmptyStart,
            activeTabCount = partitioned.activeTabs.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BrowserUiState.Active(),
    )

    fun onAddressFocusChanged(focused: Boolean) {
        val currentUrl = controller.sessionState.value.currentUrl
        addressEditState.value = if (focused) {
            AddressEditState(
                input = if (addressEditState.value.isEditing) {
                    addressEditState.value.input
                } else {
                    currentUrl
                },
                isEditing = true,
            )
        } else {
            AddressEditState(
                input = currentUrl,
                isEditing = false,
            )
        }
    }

    fun onAddressInputChanged(input: String) {
        addressEditState.value = AddressEditState(input = input, isEditing = true)
    }

    fun onClearAddressInput() {
        addressEditState.value = AddressEditState(input = "", isEditing = true)
    }

    fun onSubmitAddress(rawInput: String = addressEditState.value.input) {
        when (val resolved = resolveNavigationInput(rawInput)) {
            is NavigationInput.Url -> {
                addressEditState.value = AddressEditState(
                    input = resolved.normalizedUrl,
                    isEditing = false,
                )
                controller.loadUrl(resolved.normalizedUrl)
            }

            is NavigationInput.Search -> {
                addressEditState.value = AddressEditState(
                    input = resolved.searchUrl,
                    isEditing = false,
                )
                controller.loadUrl(resolved.searchUrl)
            }

            NavigationInput.Empty -> Unit
        }
    }

    fun onOpenTabsRequested() {
        controller.captureActiveThumbnail()
    }

    fun onGoBack() {
        controller.goBack()
    }

    fun onGoForward() {
        controller.goForward()
    }

    fun onReloadOrStop() {
        if (controller.sessionState.value.isLoading) {
            controller.stopLoading()
        } else {
            controller.reload()
        }
    }

    fun onRetryLoad() {
        controller.reload()
    }

    fun onExitFullscreen() {
        controller.exitFullscreen()
    }

    suspend fun processBackPressed(): Boolean = controller.processBackPressed()

    fun onDismissScriptAlert(requestId: String) {
        controller.dismissScriptPrompt(requestId)
    }

    fun onConfirmScriptDialog(requestId: String, accepted: Boolean) {
        controller.confirmScriptDialog(requestId, accepted)
    }

    fun onSubmitScriptPrompt(requestId: String, value: String?) {
        controller.submitScriptPrompt(requestId, value)
    }

    fun onResolveFileUpload(requestId: String, uriStrings: List<String>) {
        controller.resolveFileUpload(requestId, uriStrings)
    }

    fun onResolveOsPermission(requestId: String, grants: Map<String, Boolean>) {
        controller.resolveOsPermission(requestId, grants)
    }

    fun onResolveSitePermission(requestId: String, allow: Boolean) {
        controller.resolveSitePermission(requestId, allow)
    }

    fun onResolveDownload(requestId: String, confirmed: Boolean) {
        controller.resolveDownload(requestId, confirmed)
    }

    fun dismissActiveInteraction() {
        val request = controller.interactionRequest.value ?: return
        when (request) {
            is BrowserInteractionRequest.ScriptAlert ->
                controller.dismissScriptPrompt(request.requestId)
            is BrowserInteractionRequest.ScriptConfirm ->
                controller.confirmScriptDialog(request.requestId, accepted = false)
            is BrowserInteractionRequest.ScriptPrompt ->
                controller.submitScriptPrompt(request.requestId, value = null)
            is BrowserInteractionRequest.FileUpload ->
                controller.resolveFileUpload(request.requestId, uriStrings = emptyList())
            is BrowserInteractionRequest.OsPermission ->
                controller.resolveOsPermission(request.requestId, grants = emptyMap())
            is BrowserInteractionRequest.SitePermission ->
                controller.resolveSitePermission(request.requestId, allow = false)
            is BrowserInteractionRequest.DownloadConfirmation ->
                controller.resolveDownload(request.requestId, confirmed = false)
        }
    }
}
