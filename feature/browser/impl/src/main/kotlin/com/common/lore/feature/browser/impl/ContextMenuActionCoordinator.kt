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

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.repository.ClipboardRepository
import com.common.lore.core.domain.CleanLinkUrlUseCase
import com.common.lore.core.model.browser.ContextMenuTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates long-press web context menu actions including Firefox-parity Copy Clean Link,
 * tab opening, clipboard writes (via [ClipboardRepository] on IO), and download dispatch.
 */
internal class ContextMenuActionCoordinator(
    private val controller: BrowserController,
    private val clipboardRepository: ClipboardRepository?,
    private val cleanLinkUrlUseCase: CleanLinkUrlUseCase,
    private val scope: CoroutineScope,
) {
    val contextMenuRequest: StateFlow<ContextMenuTarget?> = controller.contextMenuRequest

    fun dismiss() = controller.dismissContextMenu()

    fun openInNewTab(url: String, isPrivate: Boolean) {
        val parentTabId = controller.tabsState.value.selectedTabId
        controller.dismissContextMenu()
        controller.openNewTab(
            url = url,
            parentTabId = parentTabId,
            select = false,
            isPrivate = isPrivate,
        )
    }

    fun copyRawUrl(url: String, label: String = "URL") {
        controller.dismissContextMenu()
        scope.launch {
            clipboardRepository?.copyText(label, url)
        }
    }

    fun copyCleanUrl(url: String) {
        val cleaned = cleanLinkUrlUseCase(url)
        controller.dismissContextMenu()
        scope.launch {
            clipboardRepository?.copyText("Clean URL", cleaned)
        }
    }

    fun downloadUrl(url: String, isPrivate: Boolean) {
        controller.dismissContextMenu()
        controller.startDownloadFromUrl(url = url, fileName = null, isPrivate = isPrivate)
    }
}
