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

import com.common.lore.core.browser.internal.GeckoBrowserController
import dagger.Lazy
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

internal class ExtensionTabBridge(
    private val browserController: Lazy<GeckoBrowserController>,
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val isOptionsPageSuppressed: () -> Boolean,
    private val onOptionsPageRequested: (
        instanceId: String,
        extensionId: String,
        title: String,
        url: String,
        openInTab: Boolean,
    ) -> Unit,
) {
    fun createTabDelegate(): WebExtension.TabDelegate = object : WebExtension.TabDelegate {
        override fun onNewTab(
            extension: WebExtension,
            createTabDetails: WebExtension.CreateTabDetails,
        ): GeckoResult<GeckoSession> {
            if (!GeckoExtensionMapper.isUserVisibleExtension(extension)) {
                return GeckoResult.fromValue(null)
            }
            val requestedPrivate = createTabDetails.cookieStoreId
                ?.contains("private", ignoreCase = true) == true
            if (requestedPrivate && !extension.metaData.allowedInPrivateBrowsing) {
                return GeckoResult.fromValue(null)
            }
            val result = GeckoResult<GeckoSession>()
            val select = createTabDetails.active ?: true
            val url = createTabDetails.url
            runOnMainThread {
                val session = browserController.get().openTabFromExtension(
                    url = url,
                    select = select,
                    isPrivate = requestedPrivate,
                )
                result.complete(session)
            }
            return result
        }

        override fun onOpenOptionsPage(extension: WebExtension) {
            if (!GeckoExtensionMapper.isUserVisibleExtension(extension)) return
            if (isOptionsPageSuppressed()) return
            val url = extension.metaData.optionsPageUrl?.takeIf { it.isNotBlank() } ?: return
            val title = extension.metaData.name?.takeIf { it.isNotBlank() } ?: extension.id
            onOptionsPageRequested(
                UUID.randomUUID().toString(),
                extension.id,
                title,
                url,
                extension.metaData.openOptionsPageInTab,
            )
        }
    }

    fun registerSessionTabDelegates(
        session: GeckoSession,
        extensions: Collection<WebExtension>,
    ) {
        runOnMainThread {
            val controller = session.webExtensionController
            val delegate = createSessionTabDelegate()
            for (ext in extensions) {
                if (GeckoExtensionMapper.isUserVisibleExtension(ext)) {
                    controller.setTabDelegate(ext, delegate)
                }
            }
        }
    }

    fun closeOrphanedExtensionTabs(activeBaseUrls: Set<String>) {
        runOnMainThread {
            browserController.get().closeOrphanedExtensionTabs(activeBaseUrls)
        }
    }

    private fun createSessionTabDelegate(): WebExtension.SessionTabDelegate = object : WebExtension.SessionTabDelegate {
        override fun onCloseTab(
            extension: WebExtension?,
            session: GeckoSession,
        ): GeckoResult<AllowOrDeny> {
            if (extension != null && session.settings.usePrivateMode && !extension.metaData.allowedInPrivateBrowsing) {
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }
            val result = GeckoResult<AllowOrDeny>()
            runOnMainThread {
                val closed = browserController.get().closeTabBySession(session)
                result.complete(if (closed) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
            }
            return result
        }

        override fun onUpdateTab(
            extension: WebExtension,
            session: GeckoSession,
            updateTabDetails: WebExtension.UpdateTabDetails,
        ): GeckoResult<AllowOrDeny> {
            if (session.settings.usePrivateMode && !extension.metaData.allowedInPrivateBrowsing) {
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }
            val result = GeckoResult<AllowOrDeny>()
            runOnMainThread {
                val updated = browserController.get().updateTabBySession(
                    session = session,
                    active = updateTabDetails.active,
                    url = updateTabDetails.url,
                )
                result.complete(if (updated) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
            }
            return result
        }
    }
}
