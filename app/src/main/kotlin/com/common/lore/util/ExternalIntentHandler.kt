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
package com.common.lore.util

import android.content.Intent
import android.net.Uri
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.browser.TabSessionSynchronizer
import java.util.Locale

/**
 * Sanitizes external `ACTION_VIEW` intents and opens valid `http`/`https` links in a new active
 * normal (non-Private) tab after persisted tab restoration completes.
 */
object ExternalIntentHandler {

    fun extractSanitizedWebUrl(intent: Intent?): String? {
        if (intent == null || intent.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null
        return sanitizeWebUri(uri)
    }

    fun sanitizeWebUri(uri: Uri?): String? {
        if (uri == null) return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.trim()
        if (host.isNullOrEmpty()) return null
        val rebuilt = uri.buildUpon().scheme(scheme).build().toString().trim()
        return rebuilt.takeIf { it.isNotEmpty() }
    }

    suspend fun handleViewIntent(
        intent: Intent?,
        tabSessionSynchronizer: TabSessionSynchronizer,
        browserController: BrowserController,
    ): Boolean {
        val url = extractSanitizedWebUrl(intent) ?: return false
        tabSessionSynchronizer.ensureRestored()
        browserController.openNewTab(
            url = url,
            parentTabId = null,
            select = true,
            isPrivate = false,
        )
        return true
    }
}
