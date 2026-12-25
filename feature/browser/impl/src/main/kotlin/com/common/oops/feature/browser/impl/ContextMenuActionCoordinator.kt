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
package com.common.oops.feature.browser.impl

import com.common.oops.core.browser.BrowserInteractionController
import com.common.oops.core.browser.BrowserTabController
import com.common.oops.core.data.repository.ClipboardRepository
import com.common.oops.core.domain.CleanLinkUrlUseCase
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.browser.ContextMenuTarget
import com.common.oops.core.model.telemetry.TelemetryMetric
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates long-press web context menu actions including Firefox-parity Copy Clean Link,
 * tab opening, clipboard writes (via [ClipboardRepository] on IO), and download dispatch.
 */
internal class ContextMenuActionCoordinator(
    private val tabController: BrowserTabController,
    private val interactionController: BrowserInteractionController,
    private val clipboardRepository: ClipboardRepository?,
    private val cleanLinkUrlUseCase: CleanLinkUrlUseCase,
    private val scope: CoroutineScope,
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) {
    val contextMenuRequest: StateFlow<ContextMenuTarget?> = interactionController.contextMenuRequest

    fun dismiss() = interactionController.dismissContextMenu()

    fun openInNewTab(url: String, isPrivate: Boolean) {
        val parentTabId = tabController.tabsState.value.selectedTabId
        interactionController.dismissContextMenu()
        tabController.openNewTab(
            url = url,
            parentTabId = parentTabId,
            select = false,
            isPrivate = isPrivate,
        )
        if (!isPrivate) {
            telemetryRecorder.recordUsage(TelemetryMetric.TabsOpened)
        }
    }

    fun copyRawUrl(url: String, label: String = "URL") {
        interactionController.dismissContextMenu()
        scope.launch {
            clipboardRepository?.copyText(label, url)
        }
    }

    fun copyCleanUrl(url: String) {
        val cleaned = cleanLinkUrlUseCase(url)
        interactionController.dismissContextMenu()
        scope.launch {
            clipboardRepository?.copyText("Clean URL", cleaned)
        }
    }

    fun downloadUrl(url: String, isPrivate: Boolean) {
        interactionController.dismissContextMenu()
        interactionController.startDownloadFromUrl(url = url, fileName = null, isPrivate = isPrivate)
    }
}
