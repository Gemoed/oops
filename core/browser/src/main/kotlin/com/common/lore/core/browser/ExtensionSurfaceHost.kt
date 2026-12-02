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
package com.common.lore.core.browser

import android.content.Context
import android.view.View
import com.common.lore.core.model.browser.BrowserInteractionRequest
import kotlinx.coroutines.flow.StateFlow

/**
 * Surface/interaction bridge allowing `:feature:extensions:impl` to render extension popups and
 * embedded options pages without referencing GeckoView types.
 */
interface ExtensionSurfaceHost {
    val canGoBack: StateFlow<Boolean>
    val interactionRequest: StateFlow<BrowserInteractionRequest?>

    fun createView(context: Context): View
    fun attachPopupSession(view: View, extensionId: String)
    fun loadOptionsUrl(view: View, extensionId: String, url: String)
    fun releaseView(view: View)
    fun goBack()

    fun dismissScriptPrompt(requestId: String)
    fun confirmScriptDialog(requestId: String, accepted: Boolean)
    fun submitScriptPrompt(requestId: String, value: String?)
    fun resolveFileUpload(requestId: String, uriStrings: List<String>)
    fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>)
    fun resolveSitePermission(requestId: String, allow: Boolean)
    fun resolveDownload(requestId: String, confirmed: Boolean)
}
