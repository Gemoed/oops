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
package com.common.lore.core.browser.internal.extensions

import com.common.lore.core.model.data.ExtensionProcessState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mozilla.geckoview.WebExtensionController

internal class ExtensionProcessCoordinator(
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val getWebExtensionController: () -> WebExtensionController,
) {
    private val _processState = MutableStateFlow(ExtensionProcessState())
    val processState: StateFlow<ExtensionProcessState> = _processState.asStateFlow()

    val delegate: WebExtensionController.ExtensionProcessDelegate =
        object : WebExtensionController.ExtensionProcessDelegate {
            override fun onDisabledProcessSpawning() {
                _processState.value = ExtensionProcessState(
                    isProcessDisabled = true,
                    shouldShowCrashPrompt = true,
                )
            }
        }

    fun retryExtensionProcessSpawning() {
        runOnMainThread {
            getWebExtensionController().enableExtensionProcessSpawning()
            _processState.value = ExtensionProcessState(
                isProcessDisabled = false,
                shouldShowCrashPrompt = false,
            )
        }
    }

    fun continueWithExtensionsDisabled() {
        _processState.value = _processState.value.copy(
            isProcessDisabled = true,
            shouldShowCrashPrompt = false,
        )
    }
}
