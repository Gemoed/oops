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
package com.common.lore.ui.extensions

import androidx.lifecycle.ViewModel
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.model.data.ExtensionOptionsPageRequest
import com.common.lore.core.model.data.ExtensionPopupSession
import com.common.lore.core.model.data.ExtensionProcessState
import com.common.lore.core.model.data.ExtensionPromptRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class ExtensionHostViewModel @Inject constructor(
    private val extensionRepository: ExtensionRepository,
    private val browserController: BrowserController,
) : ViewModel() {

    val activePromptRequest: StateFlow<ExtensionPromptRequest?> =
        extensionRepository.activePromptRequest

    val activePopupSession: StateFlow<ExtensionPopupSession?> =
        extensionRepository.activePopupSession

    val activeOptionsPageRequest: StateFlow<ExtensionOptionsPageRequest?> =
        extensionRepository.activeOptionsPageRequest

    val processState: StateFlow<ExtensionProcessState> =
        extensionRepository.processState

    fun cancelActiveInstall() {
        extensionRepository.cancelActiveInstall()
    }

    fun resolveInstallPermissions(
        instanceId: String,
        granted: Boolean,
        allowInPrivateBrowsing: Boolean,
        allowTechnicalAndInteractionData: Boolean,
    ) {
        extensionRepository.resolveInstallPermissions(
            instanceId = instanceId,
            granted = granted,
            allowInPrivateBrowsing = allowInPrivateBrowsing,
            allowTechnicalAndInteractionData = allowTechnicalAndInteractionData,
        )
    }

    fun resolveOptionalPermissions(instanceId: String, granted: Boolean) {
        extensionRepository.resolveOptionalPermissions(instanceId, granted)
    }

    fun resolvePendingUpdate(instanceId: String, granted: Boolean) {
        extensionRepository.resolvePendingUpdate(instanceId, granted)
    }

    fun dismissPrompt(instanceId: String? = null) {
        extensionRepository.dismissPrompt(instanceId)
    }

    fun consumeOptionsPageRequest(instanceId: String) {
        extensionRepository.consumeOptionsPageRequest(instanceId)
    }

    fun setOptionsPageSuppression(suppressed: Boolean) {
        extensionRepository.setOptionsPageSuppression(suppressed)
    }

    fun retryExtensionProcessSpawning() {
        extensionRepository.retryExtensionProcessSpawning()
    }

    fun continueWithExtensionsDisabled() {
        extensionRepository.continueWithExtensionsDisabled()
    }

    fun openUrlInNewTab(url: String) {
        val tabsSnapshot = browserController.tabsState.value
        val isPrivate = tabsSnapshot.tabs.firstOrNull { it.id == tabsSnapshot.selectedTabId }?.isPrivate ?: false
        browserController.openNewTab(url = url, select = true, isPrivate = isPrivate)
    }
}
