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
package com.common.oops.core.browser.internal.delegates

import com.common.oops.core.model.browser.ContextElementType
import com.common.oops.core.model.browser.ContextMenuTarget
import org.json.JSONObject
import org.mozilla.geckoview.GeckoSession.ContentDelegate.ContextElement
import java.net.URI
import java.util.UUID

/**
 * Maps GeckoView [ContextElement] hit-test payloads and Web App Manifest icons into domain models.
 */
internal object ContextElementMapper {

    private const val MAX_CONTEXT_TEXT_LENGTH = 2500

    fun toContextMenuTargetOrNull(
        tabId: String,
        isPrivate: Boolean,
        currentUrl: String,
        element: ContextElement,
        screenX: Int = 0,
        screenY: Int = 0,
    ): ContextMenuTarget? {
        val rawLinkUrl = element.linkUri?.takeIf { it.isNotBlank() }
        val srcUrl = element.srcUri?.takeIf { it.isNotBlank() }
        if (rawLinkUrl == null && srcUrl == null) return null

        val candidateUri = rawLinkUrl ?: srcUrl
        val elementType = when {
            element.type == ContextElement.TYPE_VIDEO && srcUrl != null -> ContextElementType.VIDEO

            element.type == ContextElement.TYPE_AUDIO && srcUrl != null -> ContextElementType.AUDIO

            element.type == ContextElement.TYPE_IMAGE && rawLinkUrl != null && srcUrl != null -> ContextElementType.LINKED_IMAGE

            element.type == ContextElement.TYPE_IMAGE && srcUrl != null -> ContextElementType.IMAGE

            candidateUri != null && candidateUri.startsWith("mailto:", ignoreCase = true) -> ContextElementType.EMAIL

            candidateUri != null && (
                candidateUri.startsWith("tel:", ignoreCase = true) ||
                    candidateUri.startsWith("geo:", ignoreCase = true)
                ) -> return null

            candidateUri != null -> ContextElementType.LINK_ONLY

            else -> return null
        }

        val linkUrl = when (elementType) {
            ContextElementType.EMAIL,
            ContextElementType.LINK_ONLY,
            ContextElementType.LINKED_IMAGE,
            -> candidateUri

            ContextElementType.IMAGE,
            ContextElementType.VIDEO,
            ContextElementType.AUDIO,
            -> rawLinkUrl
        }
        val titleOrAlt = (element.title ?: element.altText)
            ?.take(MAX_CONTEXT_TEXT_LENGTH)
            ?.takeIf { it.isNotBlank() }
        val linkText = element.linkText
            ?.take(MAX_CONTEXT_TEXT_LENGTH)
            ?.takeIf { it.isNotBlank() }

        return ContextMenuTarget(
            requestId = UUID.randomUUID().toString(),
            tabId = tabId,
            isPrivate = isPrivate,
            elementType = elementType,
            pageUrl = element.baseUri ?: currentUrl,
            linkUrl = linkUrl,
            linkText = linkText,
            srcUrl = srcUrl,
            titleOrAlt = titleOrAlt,
            screenX = screenX,
            screenY = screenY,
        )
    }

    fun extractManifestIconUrl(manifest: JSONObject, baseUrl: String): String? {
        val icons = manifest.optJSONArray("icons") ?: return null
        var maskableFallback: String? = null
        for (i in 0 until icons.length()) {
            val iconObj = icons.optJSONObject(i) ?: continue
            val src = iconObj.optString("src").trim()
            if (src.isEmpty()) continue
            val resolved = runCatching {
                if (baseUrl.isNotBlank()) URI(baseUrl).resolve(src).toString() else src
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: continue

            val purposes = iconObj.optString("purpose")
                .lowercase()
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
            val isMaskableOnly = purposes.isNotEmpty() && purposes.all { it == "maskable" }
            if (!isMaskableOnly) return resolved
            if (maskableFallback == null) {
                maskableFallback = resolved
            }
        }
        return maskableFallback
    }
}
